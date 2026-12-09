/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementReceipt;
import jakarta.inject.Singleton;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/** Stores the reimbursements members ask for, each read together with its receipt invoice. */
@Singleton
public class FinanceReimbursementRepository {
    private static final String SELECT = """
            SELECT
                r.id, r.station_id, r.member_id, r.invoice_id, r.account_id, r.fund_id, r.assigned_at, r.description,
                r.amount_cents, r.outcome, r.reject_reason, r.created_at, r.updated_at,
                i.status AS invoice_status, i.amount_cents AS invoice_amount_cents, i.category_id,
                i.paid_on, i.counterparty_name, i.paid_cents,
                d.file_name, d.mime_type,
                b.year AS booking_year, b.number AS booking_number,
                %s
            FROM
                finance_reimbursement r
                LEFT JOIN %s i ON i.id = r.invoice_id
                LEFT JOIN member_document d ON d.id = i.document_id
                LEFT JOIN finance_booking b ON b.id = i.booking_id""".formatted(FinanceBookingSql.startMonthOf("r"), FinanceInvoiceSql.INVOICES);

    /**
     * Every reimbursement of a station, the newest first.
     *
     * @param stationId the station
     * @return the reimbursements
     */
    public List<FinanceReimbursement> findByStation(int stationId) {
        return query(SELECT + """

                WHERE r.station_id = :station_id
                ORDER BY r.created_at DESC, r.id DESC;""")
                .single(call().bind("station_id", stationId))
                .map(FinanceReimbursement.map())
                .all();
    }

    /**
     * The reimbursements a member asked for at a station, the newest first.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the reimbursements
     */
    public List<FinanceReimbursement> findByMember(int stationId, int memberId) {
        return query(SELECT + """

                WHERE r.station_id = :station_id
                  AND r.member_id = :member_id
                ORDER BY r.created_at DESC, r.id DESC;""")
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(FinanceReimbursement.map())
                .all();
    }

    /**
     * One reimbursement of a station.
     *
     * @param stationId the station
     * @param id        the reimbursement
     * @return the reimbursement, empty when the station has none of that id
     */
    public Optional<FinanceReimbursement> findById(int stationId, int id) {
        return query(SELECT + """

                WHERE r.station_id = :station_id
                  AND r.id = :id;""")
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceReimbursement.map())
                .first();
    }

    /**
     * The reimbursement an invoice is the receipt of.
     *
     * @param invoiceId the invoice
     * @return the reimbursement, empty when the invoice is the receipt of none
     */
    public Optional<FinanceReimbursement> findByInvoice(int invoiceId) {
        return query(SELECT + """

                WHERE r.invoice_id = :invoice_id;""")
                .single(call().bind("invoice_id", invoiceId))
                .map(FinanceReimbursement.map())
                .first();
    }

    /**
     * The reimbursements the invoices of a station are receipts of, with their member and assignment.
     *
     * @param stationId the station
     * @return the receipt by its invoice
     */
    public Map<Integer, ReimbursementReceipt> receipts(int stationId) {
        var receipts = new HashMap<Integer, ReimbursementReceipt>();
        query("""
                SELECT invoice_id, member_id, account_id, fund_id
                FROM finance_reimbursement
                WHERE station_id = :station_id
                  AND invoice_id IS NOT NULL;""")
                .single(call().bind("station_id", stationId))
                .map(row -> {
                    receipts.put(
                            row.getInt("invoice_id"),
                            new ReimbursementReceipt(
                                    row.getObject("member_id", Integer.class),
                                    row.getObject("account_id", Integer.class),
                                    row.getObject("fund_id", Integer.class)));
                    return 1;
                })
                .all();
        return receipts;
    }

    /**
     * Whether an invoice is the receipt of a member's reimbursement.
     *
     * @param invoiceId the invoice
     * @param memberId  the member
     * @return true when the member asked for the reimbursement the invoice is the receipt of
     */
    public boolean isReceiptOf(int invoiceId, int memberId) {
        return exists(
                "SELECT 1 FROM finance_reimbursement WHERE invoice_id = :invoice_id AND member_id = :member_id;",
                call().bind("invoice_id", invoiceId).bind("member_id", memberId));
    }

    /**
     * Records a reimbursement a member asks for, with the invoice holding its receipt.
     *
     * @param stationId   the station
     * @param memberId    the member paid back
     * @param invoiceId   the receipt invoice
     * @param description what the money was laid out for
     * @param amountCents the amount asked back
     * @return the new reimbursement's id
     */
    public int create(int stationId, int memberId, int invoiceId, String description, long amountCents) {
        return query("""
                INSERT
                INTO
                    finance_reimbursement(station_id, member_id, invoice_id, description, amount_cents)
                VALUES
                    (:station_id, :member_id, :invoice_id, :description, :amount_cents)
                RETURNING id;""")
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("invoice_id", invoiceId)
                        .bind("description", description)
                        .bind("amount_cents", amountCents))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /**
     * Changes what a running reimbursement asks for.
     *
     * @param id          the reimbursement
     * @param description what the money was laid out for
     * @param amountCents the amount asked back
     * @return whether a reimbursement was changed; false once it ended
     */
    public boolean update(int id, String description, long amountCents) {
        return query("""
                UPDATE finance_reimbursement
                SET description = :description, amount_cents = :amount_cents, updated_at = now()
                WHERE id = :id AND outcome IS NULL;""")
                .single(call().bind("id", id).bind("description", description).bind("amount_cents", amountCents))
                .update()
                .changed();
    }

    /**
     * Ends a running reimbursement without paying it.
     *
     * @param id      the reimbursement
     * @param outcome how it ended
     * @param reason  why it was rejected, empty for one withdrawn
     * @return whether a reimbursement was changed; false once it ended already
     */
    public boolean close(int id, ReimbursementOutcome outcome, String reason) {
        return query("""
                UPDATE finance_reimbursement
                SET outcome = :outcome, reject_reason = :reason, updated_at = now()
                WHERE id = :id AND outcome IS NULL;""")
                .single(call().bind("id", id).bind("outcome", outcome).bind("reason", reason))
                .update()
                .changed();
    }

    /**
     * Assigns a running reimbursement to an account and fund, or to a fund of the same account once more.
     *
     * @param id        the reimbursement
     * @param accountId the account
     * @param fundId    the fund of the account
     * @return whether a reimbursement was changed; false once it ended
     */
    public boolean assign(int id, int accountId, int fundId) {
        return query("""
                UPDATE finance_reimbursement
                SET account_id = :account_id, fund_id = :fund_id, assigned_at = now(), updated_at = now()
                WHERE id = :id AND outcome IS NULL;""")
                .single(call().bind("id", id).bind("account_id", accountId).bind("fund_id", fundId))
                .update()
                .changed();
    }

    /**
     * Puts an assigned reimbursement on another fund of its account, as its bookkeeper does when approving it.
     *
     * @param id     the reimbursement
     * @param fundId the fund
     * @return whether a reimbursement was changed; false once it ended or while it is not assigned
     */
    public boolean moveToFund(int id, int fundId) {
        return query("""
                UPDATE finance_reimbursement
                SET fund_id = :fund_id, updated_at = now()
                WHERE id = :id AND outcome IS NULL AND account_id IS NOT NULL;""")
                .single(call().bind("id", id).bind("fund_id", fundId))
                .update()
                .changed();
    }

    /**
     * Takes a running reimbursement back to sorting, clearing its assignment.
     *
     * @param id the reimbursement
     * @return whether a reimbursement was changed; false once it ended or while it is not assigned
     */
    public boolean unassign(int id) {
        return query("""
                UPDATE finance_reimbursement
                SET account_id = NULL, fund_id = NULL, assigned_at = NULL, updated_at = now()
                WHERE id = :id AND outcome IS NULL AND account_id IS NOT NULL;""").single(call().bind("id", id)).update().changed();
    }
}
