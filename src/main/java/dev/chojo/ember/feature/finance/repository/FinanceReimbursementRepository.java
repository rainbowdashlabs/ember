/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.PartnerPayee;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementReceipt;
import dev.chojo.ember.feature.finance.entity.ReimbursementReport;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementStep;
import dev.chojo.ember.feature.finance.entity.WaitingReimbursement;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
                r.amount_cents, r.outcome, r.reject_reason, r.created_at, r.updated_at, r.partner_account_id, r.partner_id,
                r.remote_state, r.origin_partner_id, r.origin_ref,
                i.status AS invoice_status, i.amount_cents AS invoice_amount_cents, i.category_id,
                i.paid_on, i.counterparty_name, i.paid_cents,
                d.file_name, d.mime_type,
                b.id AS booking_id, b.year AS booking_year, b.number AS booking_number,
                r.event_id, ev.name AS event_name, ev.start_time AS event_start, rs.timezone AS station_timezone,
                ob.id AS ob_id, COALESCE(NULLIF(ob.name, ''), obc.name) AS ob_name, ob.account_id AS ob_account_id,
                ob.fund_id AS ob_fund_id, ob.category_id AS ob_category_id,
                gb.id AS gb_id, COALESCE(NULLIF(gb.name, ''), gbc.name) AS gb_name, gb.account_id AS gb_account_id,
                gb.fund_id AS gb_fund_id, gb.category_id AS gb_category_id, gb.year AS gb_year,
                %s
            FROM
                finance_reimbursement r
                LEFT JOIN %s i ON i.id = r.invoice_id
                LEFT JOIN member_document d ON d.id = i.document_id
                LEFT JOIN finance_booking b ON b.id = i.booking_id
                LEFT JOIN station_event ev ON ev.id = r.event_id
                LEFT JOIN event_group_set evs ON evs.id = ev.event_group_set_id
                LEFT JOIN event_group evg ON evg.id = evs.event_group_id
                LEFT JOIN station rs ON rs.id = r.station_id
                LEFT JOIN finance_budget ob ON ob.id = ev.finance_budget_id
                LEFT JOIN finance_category obc ON obc.id = ob.category_id
                LEFT JOIN finance_budget gb ON gb.id = evg.finance_budget_id
                LEFT JOIN finance_category gbc ON gbc.id = gb.category_id""".formatted(FinanceBookingSql.startMonthOf("r"), FinanceInvoiceSql.INVOICES);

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
     * Some reimbursements of a station.
     *
     * @param stationId the station
     * @param ids       the reimbursements; ids of another station are left out
     * @return the reimbursements found
     */
    public List<FinanceReimbursement> findByIds(int stationId, Collection<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        return query(SELECT + """

                WHERE r.station_id = :station_id
                  AND r.id = ANY(:ids);""")
                .single(call().bind("station_id", stationId).bind("ids", List.copyOf(ids), PostgreSqlTypes.INTEGER))
                .map(FinanceReimbursement.map())
                .all();
    }

    /**
     * The reimbursements of a station that may still wait for somebody, read lean for counting: running ones whose
     * receipt is still there and not yet paid, and the ones forwarded to a partner station that did not report them
     * paid. Each carries the status the full read derives.
     *
     * @param stationId the station
     * @return the reimbursements
     */
    public List<WaitingReimbursement> findWaiting(int stationId) {
        return query("""
                        SELECT r.member_id, r.account_id, r.fund_id, r.remote_state, r.partner_id,
                               CASE WHEN c.draft THEN 'INBOX'
                                    WHEN i.cancelled OR c.release_kind IS NOT NULL THEN 'CANCELLED'
                                    WHEN abs(%1$s) >= c.amount_cents THEN 'PAID'
                                    ELSE 'OPEN' END AS invoice_status
                        FROM finance_reimbursement r
                            JOIN finance_invoice i ON i.id = r.invoice_id
                            JOIN finance_claim c ON c.invoice_id = i.id
                        WHERE r.station_id = :station_id
                          AND r.outcome IS NULL
                          AND (r.remote_state IS NOT NULL AND r.remote_state <> 'PAID'
                               OR r.remote_state IS NULL
                                  AND (c.draft OR NOT i.cancelled AND c.release_kind IS NULL AND abs(%1$s) < c.amount_cents));""".formatted(FinanceClaimRepository.PAID))
                .single(call().bind("station_id", stationId))
                .map(row -> {
                    Integer accountId = row.getObject("account_id", Integer.class);
                    var receipt = InvoiceStatus.valueOf(row.getString("invoice_status"));
                    String remote = row.getString("remote_state");
                    var status = remote == null
                            ? ReimbursementStatus.of(null, receipt, accountId != null)
                            : ReimbursementStatus.forwarded(
                                    null,
                                    receipt,
                                    ReimbursementStatus.valueOf(remote),
                                    row.getObject("partner_id", Integer.class) != null);
                    return new WaitingReimbursement(
                            row.getObject("member_id", Integer.class),
                            accountId,
                            row.getObject("fund_id", Integer.class),
                            status);
                })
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
     * @param eventId     the appointment the money was laid out for, or null
     * @return the new reimbursement's id
     */
    public int create(
            int stationId,
            int memberId,
            int invoiceId,
            String description,
            long amountCents,
            @Nullable Integer eventId) {
        return query("""
                INSERT
                INTO
                    finance_reimbursement(station_id, member_id, invoice_id, description, amount_cents, event_id)
                VALUES
                    (:station_id, :member_id, :invoice_id, :description, :amount_cents, :event_id)
                RETURNING id;""")
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("invoice_id", invoiceId)
                        .bind("description", description)
                        .bind("amount_cents", amountCents)
                        .bind("event_id", eventId))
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
     * @param eventId     the appointment the money was laid out for, or null
     * @return whether a reimbursement was changed; false once it ended
     */
    public boolean update(int id, String description, long amountCents, @Nullable Integer eventId) {
        return query("""
                UPDATE finance_reimbursement
                SET description = :description, amount_cents = :amount_cents, event_id = :event_id, updated_at = now()
                WHERE id = :id AND outcome IS NULL;""")
                .single(call().bind("id", id)
                        .bind("description", description)
                        .bind("amount_cents", amountCents)
                        .bind("event_id", eventId))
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
                SET account_id = :account_id, fund_id = :fund_id, assigned_at = now(), partner_account_id = NULL,
                    partner_id = NULL, remote_state = NULL, updated_at = now()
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
     * Takes a running reimbursement back to sorting, clearing its assignment here or its forwarding to a partner
     * station.
     *
     * @param id the reimbursement
     * @return whether a reimbursement was changed; false once it ended or while it is neither assigned nor forwarded
     */
    public boolean unassign(int id) {
        return query("""
                UPDATE finance_reimbursement
                SET account_id = NULL, fund_id = NULL, assigned_at = NULL, partner_account_id = NULL, partner_id = NULL,
                    remote_state = NULL, updated_at = now()
                WHERE id = :id AND outcome IS NULL AND (account_id IS NOT NULL OR remote_state IS NOT NULL);""").single(call().bind("id", id)).update().changed();
    }

    /**
     * Records a running reimbursement as forwarded to an account a partner station shares, which handles it there.
     *
     * @param id               the reimbursement
     * @param partnerAccountId the partner station's account as this station knows it
     * @param partnerId        this station's partner row of that station
     * @return whether a reimbursement was changed; false once it ended
     */
    public boolean forward(int id, int partnerAccountId, int partnerId) {
        return query("""
                UPDATE finance_reimbursement
                SET account_id = NULL, fund_id = NULL, assigned_at = now(), partner_account_id = :partner_account_id,
                    partner_id = :partner_id, remote_state = 'ASSIGNED', updated_at = now()
                WHERE id = :id AND outcome IS NULL;""")
                .single(call().bind("id", id)
                        .bind("partner_account_id", partnerAccountId)
                        .bind("partner_id", partnerId))
                .update()
                .changed();
    }

    /**
     * Records how far the partner station a running reimbursement is forwarded to has taken it.
     *
     * @param id    the reimbursement
     * @param state what the partner station reported, approved or paid
     * @return whether a reimbursement was changed; false once it ended or while it is not forwarded
     */
    public boolean setRemoteState(int id, ReimbursementStatus state) {
        return query("""
                UPDATE finance_reimbursement
                SET remote_state = :state, updated_at = now()
                WHERE id = :id AND outcome IS NULL AND remote_state IS NOT NULL;""")
                .single(call().bind("id", id).bind("state", state))
                .update()
                .changed();
    }

    /**
     * Records a reimbursement a partner station forwarded here, assigned to an account and fund shared with it, with
     * the receipt invoice kept here and where its member is paid to.
     *
     * @param stationId       the station
     * @param invoiceId       the receipt invoice here
     * @param description     what the money was laid out for
     * @param amountCents     the amount asked back
     * @param accountId       the account shared with the partner station
     * @param fundId          the fund it is paid from
     * @param originPartnerId this station's partner row of the station that forwarded it
     * @param originRef       the reimbursement at that station
     * @param iban            the member's IBAN, or null where they gave none
     * @param bic             the member's BIC, or null
     * @return the new reimbursement's id
     */
    public int createForwarded(
            int stationId,
            int invoiceId,
            String description,
            long amountCents,
            int accountId,
            int fundId,
            int originPartnerId,
            int originRef,
            @Nullable String iban,
            @Nullable String bic) {
        return query("""
                INSERT INTO finance_reimbursement(station_id, invoice_id, description, amount_cents, account_id, fund_id,
                                                  assigned_at, origin_partner_id, origin_ref, payee_iban, payee_bic)
                VALUES (:station_id, :invoice_id, :description, :amount_cents, :account_id, :fund_id, now(),
                        :origin_partner_id, :origin_ref, :iban, :bic)
                RETURNING id;""")
                .single(call().bind("station_id", stationId)
                        .bind("invoice_id", invoiceId)
                        .bind("description", description)
                        .bind("amount_cents", amountCents)
                        .bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("origin_partner_id", originPartnerId)
                        .bind("origin_ref", originRef)
                        .bind("iban", iban)
                        .bind("bic", bic))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /**
     * The reimbursement a partner station forwarded here: the one still running, else the latest that ended, since one
     * given back may be forwarded again.
     *
     * @param originPartnerId this station's partner row of the forwarding station
     * @param originRef       the reimbursement at that station
     * @return the reimbursement, empty when it never arrived or is gone
     */
    public Optional<FinanceReimbursement> findByOrigin(int originPartnerId, int originRef) {
        return query(SELECT + """

                WHERE r.origin_partner_id = :partner_id
                  AND r.origin_ref = :origin_ref
                ORDER BY (r.outcome IS NULL) DESC, r.id DESC
                LIMIT 1;""")
                .single(call().bind("partner_id", originPartnerId).bind("origin_ref", originRef))
                .map(FinanceReimbursement.map())
                .first();
    }

    /**
     * The running reimbursements a partner station forwarded to one account here.
     *
     * @param originPartnerId this station's partner row of the forwarding station
     * @param accountId       the account
     * @return the reimbursements
     */
    public List<FinanceReimbursement> forwardedTo(int originPartnerId, int accountId) {
        return query(SELECT + """

                WHERE r.origin_partner_id = :partner_id
                  AND r.account_id = :account_id
                  AND r.outcome IS NULL;""")
                .single(call().bind("partner_id", originPartnerId).bind("account_id", accountId))
                .map(FinanceReimbursement.map())
                .all();
    }

    /**
     * The reimbursements partner stations forwarded here that are not approved yet, as long as the partnership lasts.
     *
     * @return the reimbursements
     */
    public List<FinanceReimbursement> forwardedHere() {
        return query(SELECT + """

                WHERE r.origin_partner_id IS NOT NULL
                  AND r.outcome IS NULL
                  AND i.status = 'INBOX';""").single().map(FinanceReimbursement.map()).all();
    }

    /**
     * The reimbursements not approved yet that a partner station forwarded here before the partnership with it ended.
     *
     * @return the reimbursements
     */
    public List<FinanceReimbursement> orphaned() {
        return query(SELECT + """

                WHERE r.origin_ref IS NOT NULL
                  AND r.origin_partner_id IS NULL
                  AND r.outcome IS NULL
                  AND i.status = 'INBOX';""").single().map(FinanceReimbursement.map()).all();
    }

    /**
     * Who the member of a reimbursement forwarded here is and where they are paid to, by its receipt invoice.
     *
     * @param invoiceId the receipt invoice
     * @return the payee, with no IBAN where the partner station sent none or it was removed; empty for any other
     *     invoice
     */
    public Optional<PartnerPayee> partnerPayeeOf(int invoiceId) {
        return query("""
                SELECT r.id, r.payee_iban, r.payee_bic, i.counterparty_name
                FROM finance_reimbursement r
                    JOIN %s i ON i.id = r.invoice_id
                WHERE r.invoice_id = :invoice_id
                  AND r.origin_ref IS NOT NULL;""", FinanceInvoiceSql.INVOICES)
                .single(call().bind("invoice_id", invoiceId))
                .map(row -> new PartnerPayee(
                        row.getInt("id"),
                        Objects.requireNonNullElse(row.getString("counterparty_name"), ""),
                        row.getString("payee_iban"),
                        row.getString("payee_bic")))
                .first();
    }

    /**
     * The IBAN a partner station sent along with a reimbursement it forwarded here, as long as it is kept.
     *
     * @param id the reimbursement
     * @return the IBAN, empty where none was sent or it was removed
     */
    public Optional<String> payeeIbanOf(int id) {
        return query("SELECT payee_iban FROM finance_reimbursement WHERE id = :id AND payee_iban IS NOT NULL;")
                .single(call().bind("id", id))
                .map(row -> row.getString("payee_iban"))
                .first();
    }

    /**
     * Removes where the member of a reimbursement forwarded here is paid to, once it is paid or ends otherwise.
     *
     * @param id the reimbursement
     */
    public void clearPayee(int id) {
        query("UPDATE finance_reimbursement SET payee_iban = NULL, payee_bic = NULL WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * Keeps a mail address on a reimbursement of a member who left while it ran, for the plain mails about it.
     *
     * @param id      the reimbursement
     * @param address the address of the member's account as it was when they left
     */
    public void setFormerMail(int id, String address) {
        query("UPDATE finance_reimbursement SET former_mail = :address WHERE id = :id;")
                .single(call().bind("id", id).bind("address", address))
                .update();
    }

    /**
     * The mail address kept on a reimbursement of a member who left while it ran.
     *
     * @param id the reimbursement
     * @return the address, empty where none is kept
     */
    public Optional<String> formerMailOf(int id) {
        return query("SELECT former_mail FROM finance_reimbursement WHERE id = :id AND former_mail IS NOT NULL;")
                .single(call().bind("id", id))
                .map(row -> row.getString("former_mail"))
                .first();
    }

    /**
     * Removes the mail address kept on a reimbursement.
     *
     * @param id the reimbursement
     */
    public void clearFormerMail(int id) {
        query("UPDATE finance_reimbursement SET former_mail = NULL WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * The reimbursements that keep a mail address of a member who left, across all stations.
     *
     * @return the reimbursements
     */
    public List<FinanceReimbursement> withFormerMail() {
        return query(SELECT + """

                WHERE r.former_mail IS NOT NULL
                ORDER BY r.id;""").single().map(FinanceReimbursement.map()).all();
    }

    /**
     * Queues a step of a forwarded reimbursement for the other station.
     *
     * @param partnerId this station's partner row of the station to tell
     * @param ref       the reimbursement at the station it was filed with
     * @param step      the step
     * @param reason    why it was rejected, empty otherwise
     */
    public void addReport(int partnerId, int ref, ReimbursementStep step, String reason) {
        query("""
                INSERT INTO finance_reimbursement_report(partner_id, ref, state, reason)
                VALUES (:partner_id, :ref, :state, :reason);""")
                .single(call().bind("partner_id", partnerId)
                        .bind("ref", ref)
                        .bind("state", step)
                        .bind("reason", reason))
                .insert();
    }

    /**
     * The steps still to tell, the oldest first.
     *
     * @return the steps
     */
    public List<ReimbursementReport> pendingReports() {
        return query("""
                SELECT id, partner_id, ref, state, reason
                FROM finance_reimbursement_report
                ORDER BY id;""")
                .single()
                .map(row -> new ReimbursementReport(
                        row.getInt("id"),
                        row.getInt("partner_id"),
                        row.getInt("ref"),
                        row.getEnum("state", ReimbursementStep.class),
                        row.getString("reason")))
                .all();
    }

    /**
     * A recall of a reimbursement still waiting in the queue for a partner station.
     *
     * @param partnerId this station's partner row of the station
     * @param ref       the reimbursement here
     * @return the queued recall, empty where none waits
     */
    public Optional<ReimbursementReport> pendingRecall(int partnerId, int ref) {
        return query("""
                SELECT id, partner_id, ref, state, reason
                FROM finance_reimbursement_report
                WHERE partner_id = :partner_id AND ref = :ref AND state = 'RECALLED'
                ORDER BY id
                LIMIT 1;""")
                .single(call().bind("partner_id", partnerId).bind("ref", ref))
                .map(row -> new ReimbursementReport(
                        row.getInt("id"),
                        row.getInt("partner_id"),
                        row.getInt("ref"),
                        row.getEnum("state", ReimbursementStep.class),
                        row.getString("reason")))
                .first();
    }

    /**
     * Forgets a step once the other station has it.
     *
     * @param id the step
     */
    public void forgetReport(int id) {
        query("DELETE FROM finance_reimbursement_report WHERE id = :id;")
                .single(call().bind("id", id))
                .delete();
    }
}
