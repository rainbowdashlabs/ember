/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.ClaimReleaseKind;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Stores claims and the bookings that pay them. What a claim was paid and where it stands are always read off its
 * payments, so a booking removed on any path takes its payment back.
 */
@Singleton
public class FinanceClaimRepository {
    /** What a claim's payments come to: its own bookings and the payments a partner station reported. */
    public static final String PAID = """
            (COALESCE((SELECT sum(b.amount_cents)
                       FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
                       WHERE cp.claim_id = c.id), 0)
             + COALESCE((SELECT sum(rp.amount_cents)
                         FROM finance_claim_reported_payment rp
                         WHERE rp.claim_id = c.id), 0))""";

    private static final String SELECT = """
            SELECT c.id, c.station_id, c.dues_entry_id, c.invoice_id, c.direction, c.account_id, c.fund_id,
                   c.category_id, c.partner_account_id, c.amount_cents, c.member_id, c.counterparty_id, c.party_name,
                   c.label, c.reference, c.purpose, c.due_on, c.release_kind, c.release_note,
                   abs(paid.cents) AS paid_cents,
                   CASE WHEN c.draft THEN 'DRAFT'
                        WHEN c.release_kind IS NOT NULL THEN 'RELEASED'
                        WHEN abs(paid.cents) >= c.amount_cents THEN 'SETTLED'
                        ELSE 'OPEN' END AS state
            FROM finance_claim c, LATERAL (SELECT %s AS cents) paid""".formatted(PAID);

    /**
     * One claim.
     *
     * @param id the claim
     * @return the claim, empty when there is none of that id
     */
    public Optional<FinanceClaim> findById(int id) {
        return query(SELECT + " WHERE c.id = :id;")
                .single(call().bind("id", id))
                .map(FinanceClaim.map())
                .first();
    }

    /**
     * The claim a dues entry owns.
     *
     * @param entryId the entry
     * @return the claim, empty when the entry has none
     */
    public Optional<FinanceClaim> findByDuesEntry(int entryId) {
        return query(SELECT + " WHERE c.dues_entry_id = :id;")
                .single(call().bind("id", entryId))
                .map(FinanceClaim.map())
                .first();
    }

    /**
     * The open claims of an account, drafts left out, the one due first first.
     *
     * @param accountId the account
     * @return the claims
     */
    public List<FinanceClaim> openOn(int accountId) {
        return query("SELECT * FROM (" + SELECT + " " + """
                        WHERE c.account_id = :account_id AND NOT c.draft) o
                        WHERE state = 'OPEN'
                        ORDER BY due_on NULLS LAST, id;""")
                .single(call().bind("account_id", accountId))
                .map(FinanceClaim.map())
                .all();
    }

    /**
     * The claims some bookings paid.
     *
     * @param bookingIds the bookings
     * @return the claim per booking that paid one
     */
    public Map<Integer, FinanceClaim> paidBy(Collection<Integer> bookingIds) {
        if (bookingIds.isEmpty()) return Map.of();
        var claims = new HashMap<Integer, FinanceClaim>();
        query("SELECT cp.booking_id, claimed.* FROM finance_claim_payment cp JOIN (" + SELECT + """
                        ) claimed ON claimed.id = cp.claim_id
                        WHERE cp.booking_id = ANY(:booking_ids::INT[]);""")
                .single(call().bind("booking_ids", List.copyOf(bookingIds), PostgreSqlTypes.INTEGER))
                .map(row ->
                        Map.entry(row.getInt("booking_id"), FinanceClaim.map().map(row)))
                .all()
                .forEach(entry -> claims.put(entry.getKey(), entry.getValue()));
        return claims;
    }

    /**
     * Holds a claim until the end of the transaction, so two payments do not both take what is left.
     *
     * @param id the claim
     */
    public void lock(int id) {
        query("SELECT id FROM finance_claim WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", id))
                .map(row -> 1)
                .first();
    }

    /**
     * Records that a booking paid a claim.
     *
     * @param bookingId the booking
     * @param claimId   the claim
     */
    public void addPayment(int bookingId, int claimId) {
        query("INSERT INTO finance_claim_payment(booking_id, claim_id) VALUES (:booking_id, :claim_id);")
                .single(call().bind("booking_id", bookingId).bind("claim_id", claimId))
                .insert();
    }

    /**
     * Lets a claim go, or takes that back.
     *
     * @param id   the claim
     * @param kind why it is let go, null to owe it again
     * @param note the reason shown, ignored when owed again
     */
    public void release(int id, @Nullable ClaimReleaseKind kind, String note) {
        query("""
                UPDATE finance_claim
                SET release_kind = :kind, release_note = :note, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("kind", kind == null ? null : kind.name())
                        .bind("note", kind == null ? "" : note))
                .update();
    }

    /**
     * Sets what is owed on a claim.
     *
     * @param id          the claim
     * @param amountCents what is owed in full
     */
    public void setAmount(int id, long amountCents) {
        query("UPDATE finance_claim SET amount_cents = :amount_cents, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("amount_cents", amountCents))
                .update();
    }

    /**
     * Whether an issued invoice that is not cancelled bills a claim.
     *
     * @param id the claim
     * @return true while it is billed
     */
    public boolean billed(int id) {
        return SqlSupport.exists(
                "SELECT 1 FROM finance_invoice WHERE bills_claim_id = :id AND NOT cancelled;", call().bind("id", id));
    }

    /**
     * Cancels the issued invoice that bills a claim, so a new one can be issued for it.
     *
     * @param id the claim
     */
    public void cancelBilling(int id) {
        query(
                        "UPDATE finance_invoice SET cancelled = TRUE, updated_at = now() WHERE bills_claim_id = :id AND NOT cancelled;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * The bookings that paid a claim, the earliest first.
     *
     * @param claimId the claim
     * @return the bookings' ids
     */
    public List<Integer> paymentBookings(int claimId) {
        return query("""
                SELECT cp.booking_id
                FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
                WHERE cp.claim_id = :claim_id
                ORDER BY b.booked_on, b.id;""")
                .single(call().bind("claim_id", claimId))
                .map(row -> row.getInt("booking_id"))
                .all();
    }

    /**
     * The claim a booking paid.
     *
     * @param bookingId the booking
     * @return the claim's id, empty when the booking paid none
     */
    public Optional<Integer> claimPaidBy(int bookingId) {
        return query("SELECT claim_id FROM finance_claim_payment WHERE booking_id = :booking_id;")
                .single(call().bind("booking_id", bookingId))
                .map(row -> row.getInt("claim_id"))
                .first();
    }
}
