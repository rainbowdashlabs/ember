/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import jakarta.inject.Singleton;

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
