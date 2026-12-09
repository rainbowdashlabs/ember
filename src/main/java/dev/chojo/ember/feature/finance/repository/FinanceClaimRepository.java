/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.ClaimPaymentLine;
import dev.chojo.ember.feature.finance.entity.ClaimReleaseKind;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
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

    /** What was booked on the copy a statement on {@code finance_claim} touches, without an alias. */
    private static final String COPY_PAID = """
            (SELECT COALESCE(sum(b.amount_cents), 0)
             FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
             WHERE cp.claim_id = finance_claim.id)""";

    private static final String SELECT = """
            SELECT c.id, c.station_id, c.dues_entry_id, c.invoice_id, c.direction, c.account_id, c.fund_id,
                   c.category_id, c.partner_account_id, c.amount_cents, c.member_id, c.counterparty_id, c.party_name,
                   c.label, c.reference, c.purpose, c.due_on, c.release_kind, c.release_note, c.origin_partner_id,
                   c.origin_ref, (SELECT e.plan_id FROM finance_dues_entry e WHERE e.id = c.dues_entry_id) AS dues_plan_id,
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
     * The open claims a member of a station owes or is owed, drafts and the receipts of their reimbursements left out,
     * the one due first first.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the claims
     */
    public List<FinanceClaim> openOfMember(int stationId, int memberId) {
        return query("SELECT * FROM (" + SELECT + " " + """
                        WHERE c.station_id = :station_id AND c.member_id = :member_id AND NOT c.draft
                          AND NOT EXISTS (SELECT 1 FROM finance_reimbursement r WHERE r.invoice_id = c.invoice_id)) o
                        WHERE state = 'OPEN'
                        ORDER BY due_on NULLS LAST, id;""")
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(FinanceClaim.map())
                .all();
    }

    /**
     * The claims on accounts of a station a member or an address book entry owes or is owed, open and settled, on the
     * accounts and funds a reader reaches: an account they reach as a whole, or a fund they reach on its own. Drafts
     * and the receipts of reimbursements are left out; the open ones come first, then the latest due first.
     *
     * @param stationId  the station
     * @param party      the member or the address book entry
     * @param accountIds the accounts reached as a whole
     * @param fundIds    the funds reached on their own
     * @param limit      how many at most
     * @return the claims
     */
    public List<FinanceClaim> ofParty(
            int stationId, FinanceParty party, Collection<Integer> accountIds, Collection<Integer> fundIds, int limit) {
        if (accountIds.isEmpty() && fundIds.isEmpty()) return List.of();
        return query("SELECT * FROM (" + SELECT + " " + """
                        WHERE c.station_id = :station_id AND c.account_id IS NOT NULL AND NOT c.draft
                          AND (c.member_id = :member_id OR c.counterparty_id = :counterparty_id)
                          AND (c.account_id = ANY(:account_ids::INT[]) OR c.fund_id = ANY(:fund_ids::INT[]))
                          AND NOT EXISTS (SELECT 1 FROM finance_reimbursement r WHERE r.invoice_id = c.invoice_id)) o
                        ORDER BY state <> 'OPEN', due_on DESC NULLS LAST, id DESC
                        LIMIT :limit;""")
                .single(call().bind("station_id", stationId)
                        .bind("member_id", party.memberId())
                        .bind("counterparty_id", party.counterpartyId())
                        .bind("account_ids", List.copyOf(accountIds), PostgreSqlTypes.INTEGER)
                        .bind("fund_ids", List.copyOf(fundIds), PostgreSqlTypes.INTEGER)
                        .bind("limit", limit))
                .map(FinanceClaim.map())
                .all();
    }

    /**
     * The open claims of invoices on accounts, due between two days, whose bookkeepers were not yet notified of that
     * due day: drafts, cancelled invoices and the receipts of reimbursements left out, as are the claims of dues, which
     * an invoice only bills.
     *
     * @param from  the earliest due day
     * @param until the latest due day
     * @return the claims, the one due first first
     */
    public List<FinanceClaim> dueNoticeCandidates(LocalDate from, LocalDate until) {
        return query("SELECT * FROM (" + SELECT + " " + """
                        WHERE c.invoice_id IS NOT NULL AND NOT c.draft AND c.release_kind IS NULL
                          AND c.account_id IS NOT NULL
                          AND c.due_on BETWEEN :from AND :until
                          AND c.due_notice_sent_on IS DISTINCT FROM c.due_on
                          AND NOT EXISTS (SELECT 1 FROM finance_invoice i WHERE i.id = c.invoice_id AND i.cancelled)
                          AND NOT EXISTS (SELECT 1 FROM finance_reimbursement r WHERE r.invoice_id = c.invoice_id)) o
                        WHERE state = 'OPEN'
                        ORDER BY due_on, id;""")
                .single(call().bind("from", from).bind("until", until))
                .map(FinanceClaim.map())
                .all();
    }

    /**
     * Records that the bookkeepers of a claim were notified of its current due day.
     *
     * @param id the claim
     */
    public void markDueNoticeSent(int id) {
        query("UPDATE finance_claim SET due_notice_sent_on = due_on WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * How many invoices of a station wait for a reader: those in the inbox, for a reader who sorts it, and the open
     * incoming ones due by a day on the accounts and funds whose books the reader keeps. The receipts of
     * reimbursements are left out; they wait as reimbursements.
     *
     * @param stationId  the station
     * @param sorts      whether the reader sorts the inbox
     * @param accountIds the accounts whose books the reader keeps as a whole
     * @param fundIds    the funds whose books the reader keeps on their own
     * @param dueBy      the last due day that counts
     * @return the count
     */
    public int countWaitingInvoices(
            int stationId,
            boolean sorts,
            Collection<Integer> accountIds,
            Collection<Integer> fundIds,
            LocalDate dueBy) {
        return query("""
                        SELECT count(*) FILTER (WHERE c.draft AND :sorts)
                             + count(*) FILTER (
                                   WHERE NOT c.draft AND c.direction = 'PAYABLE' AND c.release_kind IS NULL
                                     AND NOT i.cancelled AND c.due_on <= :due_by AND abs(%s) < c.amount_cents
                                     AND (c.account_id = ANY(:account_ids::INT[]) OR c.fund_id = ANY(:fund_ids::INT[])))
                                   AS waiting
                        FROM finance_claim c JOIN finance_invoice i ON i.id = c.invoice_id
                        WHERE c.station_id = :station_id
                          AND NOT EXISTS (SELECT 1 FROM finance_reimbursement r WHERE r.invoice_id = c.invoice_id);""", PAID)
                .single(call().bind("station_id", stationId)
                        .bind("sorts", sorts)
                        .bind("account_ids", List.copyOf(accountIds), PostgreSqlTypes.INTEGER)
                        .bind("fund_ids", List.copyOf(fundIds), PostgreSqlTypes.INTEGER)
                        .bind("due_by", dueBy))
                .map(row -> row.getInt("waiting"))
                .first()
                .orElse(0);
    }

    /**
     * How many open dues some members of a station owe, the claims the own finances show them.
     *
     * @param stationId the station
     * @param memberIds the members
     * @return the count
     */
    public int countOwedBy(int stationId, Collection<Integer> memberIds) {
        if (memberIds.isEmpty()) return 0;
        return query("""
                        SELECT count(*) AS owed
                        FROM finance_claim c
                        WHERE c.station_id = :station_id AND c.member_id = ANY(:member_ids::INT[])
                          AND c.dues_entry_id IS NOT NULL
                          AND c.direction = 'RECEIVABLE' AND NOT c.draft AND c.release_kind IS NULL
                          AND abs(%s) < c.amount_cents
                          AND NOT EXISTS (SELECT 1 FROM finance_invoice i WHERE i.id = c.invoice_id AND i.cancelled)
                          AND NOT EXISTS (SELECT 1 FROM finance_reimbursement r WHERE r.invoice_id = c.invoice_id);""", PAID)
                .single(call().bind("station_id", stationId)
                        .bind("member_ids", List.copyOf(memberIds), PostgreSqlTypes.INTEGER))
                .map(row -> row.getInt("owed"))
                .first()
                .orElse(0);
    }

    /**
     * The bookings that paid on some claims, each claim's earliest first.
     *
     * @param claimIds the claims
     * @return the payments per claim; a claim without payments is missing
     */
    public Map<Integer, List<ClaimPaymentLine>> paymentLines(Collection<Integer> claimIds) {
        if (claimIds.isEmpty()) return Map.of();
        var lines = new HashMap<Integer, List<ClaimPaymentLine>>();
        query("""
                        SELECT cp.claim_id, b.id AS booking_id, b.booked_on, b.amount_cents, b.year, b.number, %s, %s
                        FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
                        WHERE cp.claim_id = ANY(:claim_ids::INT[])
                        ORDER BY b.booked_on, b.id;""", FinanceBookingSql.startMonthOf("b"), FinanceBookingSql.confirmedOf("b"))
                .single(call().bind("claim_ids", List.copyOf(claimIds), PostgreSqlTypes.INTEGER))
                .map(row ->
                        Map.entry(row.getInt("claim_id"), ClaimPaymentLine.map().map(row)))
                .all()
                .forEach(entry -> lines.computeIfAbsent(entry.getKey(), id -> new ArrayList<>())
                        .add(entry.getValue()));
        return lines;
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

    /**
     * Stores or updates the copy of a partner station's dues and owes it again. A copy with payments keeps its account,
     * fund and category, and its amount never goes below what was paid.
     *
     * @param copy the copy as the partner station sent it
     */
    public void upsertCopy(Copy copy) {
        query("""
                INSERT INTO finance_claim(station_id, origin_partner_id, origin_ref, origin_group, direction, account_id,
                                          fund_id, category_id, amount_cents, party_name, label, reference, purpose)
                VALUES (:station_id, :partner_id, :ref, :group, 'RECEIVABLE', :account_id, :fund_id, :category_id,
                        :amount_cents, :party_name, :label, :reference, :purpose)
                ON CONFLICT (origin_partner_id, origin_ref) DO UPDATE
                SET origin_group = excluded.origin_group,
                    account_id = CASE WHEN %1$s > 0 THEN finance_claim.account_id ELSE excluded.account_id END,
                    fund_id = CASE WHEN %1$s > 0 THEN finance_claim.fund_id ELSE excluded.fund_id END,
                    category_id = CASE WHEN %1$s > 0 THEN finance_claim.category_id ELSE excluded.category_id END,
                    amount_cents = GREATEST(excluded.amount_cents, %1$s),
                    party_name = excluded.party_name,
                    label = excluded.label,
                    reference = excluded.reference,
                    purpose = excluded.purpose,
                    release_kind = NULL,
                    release_note = '',
                    updated_at = now();""".formatted(COPY_PAID))
                .single(call().bind("station_id", copy.stationId())
                        .bind("partner_id", copy.partnerId())
                        .bind("ref", copy.ref())
                        .bind("group", copy.group())
                        .bind("account_id", copy.accountId())
                        .bind("fund_id", copy.fundId())
                        .bind("category_id", copy.categoryId())
                        .bind("amount_cents", copy.amountCents())
                        .bind("party_name", copy.partyName())
                        .bind("label", copy.label())
                        .bind("reference", copy.reference())
                        .bind("purpose", copy.purpose()))
                .update();
    }

    /**
     * Whether a reference is taken on an account by another claim than a partner station's copy.
     *
     * @param accountId the account
     * @param reference the reference
     * @param partnerId the partner station
     * @param ref       its dues entry
     * @return true when another claim carries it
     */
    public boolean referenceTaken(int accountId, String reference, int partnerId, int ref) {
        return SqlSupport.exists(
                """
                SELECT 1 FROM finance_claim
                WHERE account_id = :account_id AND reference = :reference
                  AND (origin_partner_id IS DISTINCT FROM :partner_id OR origin_ref IS DISTINCT FROM :ref);""",
                call().bind("account_id", accountId)
                        .bind("reference", reference)
                        .bind("partner_id", partnerId)
                        .bind("ref", ref));
    }

    /**
     * Ends the copies of a partner station's plan it no longer sends: one without payments goes, one paid in part
     * is let go and keeps its payments, and one paid in full stays settled.
     *
     * @param partnerId the partner station
     * @param group     its plan
     * @param kept      the dues entries it still sends
     */
    public void dropCopiesBut(int partnerId, int group, Collection<Integer> kept) {
        var refs = List.copyOf(kept);
        query("""
                DELETE FROM finance_claim c
                WHERE c.origin_partner_id = :partner_id AND c.origin_group = :group
                  AND NOT c.origin_ref = ANY(:kept::INT[])
                  AND NOT EXISTS (SELECT 1 FROM finance_claim_payment cp WHERE cp.claim_id = c.id);""")
                .single(call().bind("partner_id", partnerId)
                        .bind("group", group)
                        .bind("kept", refs, PostgreSqlTypes.INTEGER))
                .delete();
        query("""
                UPDATE finance_claim
                SET release_kind = 'CANCELLED', updated_at = now()
                WHERE origin_partner_id = :partner_id AND origin_group = :group
                  AND NOT origin_ref = ANY(:kept::INT[])
                  AND release_kind IS NULL
                  AND %s < amount_cents;""".formatted(COPY_PAID))
                .single(call().bind("partner_id", partnerId)
                        .bind("group", group)
                        .bind("kept", refs, PostgreSqlTypes.INTEGER))
                .update();
    }

    /**
     * Every copy of partner stations' dues on an account, open, settled or let go.
     *
     * @param accountId the account
     * @return the copies
     */
    public List<FinanceClaim> copiesOn(int accountId) {
        return query(SELECT + " WHERE c.account_id = :account_id AND c.origin_partner_id IS NOT NULL ORDER BY c.id;")
                .single(call().bind("account_id", accountId))
                .map(FinanceClaim.map())
                .all();
    }

    /**
     * The copy of a partner station's dues entry.
     *
     * @param partnerId the partner station
     * @param ref       its dues entry
     * @return the copy, empty when there is none
     */
    public Optional<FinanceClaim> findCopy(int partnerId, int ref) {
        return query(SELECT + " WHERE c.origin_partner_id = :partner_id AND c.origin_ref = :ref;")
                .single(call().bind("partner_id", partnerId).bind("ref", ref))
                .map(FinanceClaim.map())
                .first();
    }

    /**
     * What a booking paying a claim took, read before it is removed.
     *
     * @param bookingId the booking
     * @return its amount, never negative, and its day
     */
    public Optional<Paid> paymentOf(int bookingId) {
        return query("SELECT abs(amount_cents) AS amount_cents, booked_on FROM finance_booking WHERE id = :id;")
                .single(call().bind("id", bookingId))
                .map(row -> new Paid(row.getLong("amount_cents"), row.getObject("booked_on", LocalDate.class)))
                .first();
    }

    /**
     * Queues the report of a payment of a partner station's copy, or of its undo.
     *
     * @param claimId   the copy
     * @param bookingId the booking
     * @param paid      what it took and when
     * @param undone    whether it was taken back
     */
    public void addReport(int claimId, int bookingId, Paid paid, boolean undone) {
        query("""
                INSERT INTO finance_claim_report(claim_id, partner_id, origin_ref, booking_id, amount_cents, paid_on, undone)
                SELECT c.id, c.origin_partner_id, c.origin_ref, :booking_id, :amount_cents, :paid_on, :undone
                FROM finance_claim c
                WHERE c.id = :claim_id AND c.origin_partner_id IS NOT NULL;""")
                .single(call().bind("claim_id", claimId)
                        .bind("booking_id", bookingId)
                        .bind("amount_cents", paid.amountCents())
                        .bind("paid_on", paid.paidOn())
                        .bind("undone", undone))
                .insert();
    }

    /**
     * The reports still to send, the oldest first.
     *
     * @return the reports
     */
    public List<Report> pendingReports() {
        return query("""
                        SELECT r.id, r.partner_id AS origin_partner_id, r.origin_ref, r.booking_id, r.amount_cents,
                               r.paid_on, r.undone
                        FROM finance_claim_report r
                        ORDER BY r.id;""")
                .single()
                .map(row -> new Report(
                        row.getInt("id"),
                        row.getInt("origin_partner_id"),
                        row.getInt("origin_ref"),
                        row.getInt("booking_id"),
                        row.getLong("amount_cents"),
                        row.getObject("paid_on", LocalDate.class),
                        row.getBoolean("undone")))
                .all();
    }

    /**
     * Forgets a report once the partner station has it.
     *
     * @param id the report
     */
    public void forgetReport(int id) {
        query("DELETE FROM finance_claim_report WHERE id = :id;")
                .single(call().bind("id", id))
                .delete();
    }

    /**
     * A partner station's dues as copied to an account here.
     *
     * @param stationId   the station keeping the account
     * @param partnerId   the partner station collecting the dues
     * @param ref         its dues entry
     * @param group       its plan
     * @param accountId   the account paid into
     * @param fundId      the fund paid into
     * @param categoryId  the category booked on
     * @param amountCents what is owed
     * @param partyName   the partner station's name, as payments are booked
     * @param label       the plan's name
     * @param reference   the reference the member pays with
     * @param purpose     the purpose the member writes
     */
    public record Copy(
            int stationId,
            int partnerId,
            int ref,
            int group,
            int accountId,
            int fundId,
            int categoryId,
            long amountCents,
            String partyName,
            String label,
            String reference,
            String purpose) {}

    /**
     * What a payment took.
     *
     * @param amountCents the amount, never negative
     * @param paidOn      the day
     */
    public record Paid(long amountCents, LocalDate paidOn) {}

    /**
     * A report waiting for a partner station.
     *
     * @param id          the report
     * @param partnerId   the partner station
     * @param ref         its dues entry
     * @param bookingId   the booking
     * @param amountCents what was paid
     * @param paidOn      the day
     * @param undone      whether it was taken back
     */
    public record Report(
            int id, int partnerId, int ref, int bookingId, long amountCents, LocalDate paidOn, boolean undone) {}
}
