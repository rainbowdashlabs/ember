/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.mapper.wrapper.Row;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.ClaimPaymentLine;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceOrigin;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.IssuedDocument;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/** Stores the invoices kept with a station's finances. */
@Singleton
public class FinanceInvoiceRepository {
    private static final String COLUMNS = """
            id, station_id, document_id, direction, status, account_id, fund_id, category_id, counterparty_id, member_id,
            counterparty_name, invoice_number, invoice_date, due_date, amount_cents, vat_rate_permille, vat_cents,
            note, booking_id, paid_on, paid_copy, created_by, created_at, updated_at, reading, claim_id, paid_cents,
            bills_dues""";

    private static final String INVOICES = FinanceInvoiceSql.INVOICES;

    private static final String QUALIFIED = SqlSupport.alias("i", COLUMNS);
    private static final String START_MONTH = FinanceBookingSql.startMonthOf("i");
    /** The columns of an invoice in a list, its reading without the positions, which only one invoice shows. */
    private static final String LISTED = QUALIFIED.replace("i.reading", "i.reading - 'lines' AS reading");
    /** The invoices of a list with their files, read without their positions. */
    private static final String VIEWS_LISTED = viewsOf(LISTED);

    /**
     * Reads invoices with their file, the booking that paid them last, how they came to the station and, where they
     * were issued here, their document with when it was last mailed. The caller adds the conditions.
     *
     * @param columns the columns of the invoice
     * @return the query up to its WHERE clause
     */
    private static String viewsOf(String columns) {
        return """
                SELECT
                    %s,
                    d.title, d.file_name, d.mime_type, d.size_bytes,
                    b.year AS booking_year, b.number AS booking_number,
                    %s,
                    CASE WHEN i.bills_dues THEN 'DUES'
                         WHEN r.id IS NOT NULL THEN 'RECEIPT'
                         WHEN EXISTS (SELECT 1 FROM finance_partner_signup_billing pb WHERE pb.invoice_id = i.id)
                             THEN 'COLLECTIVE'
                         WHEN f.id IS NOT NULL THEN 'ISSUED'
                         ELSE 'UPLOADED' END AS origin,
                    f.id AS issued_id, f.reference AS issued_reference, sent.sent_at AS issued_last_sent_at
                FROM
                    %s i
                    JOIN member_document d ON d.id = i.document_id
                    LEFT JOIN finance_booking b ON b.id = i.booking_id
                    LEFT JOIN finance_reimbursement r ON r.invoice_id = i.id
                    LEFT JOIN finance_document f ON f.invoice_id = i.id
                    LEFT JOIN LATERAL (SELECT max(m.sent_at) AS sent_at
                                       FROM finance_document_mail m
                                       WHERE m.document_id = f.id) sent ON TRUE
                """.formatted(columns, START_MONTH, INVOICES);
    }

    /**
     * Every invoice of a station with its file, the newest first, each read without its positions.
     *
     * @param stationId the station
     * @return the invoices
     */
    public List<InvoiceView> findByStation(int stationId) {
        return query(VIEWS_LISTED + """
                WHERE i.station_id = :station_id
                ORDER BY i.created_at DESC, i.id DESC;""")
                .single(call().bind("station_id", stationId))
                .map(FinanceInvoiceRepository::view)
                .all();
    }

    /**
     * The invoices of a station that procurements name.
     *
     * @param stationId the station
     * @return the invoices
     */
    public List<FinanceInvoice> findNamedByProcurements(int stationId) {
        return query("""
                SELECT %s
                FROM %s i
                WHERE station_id = :station_id
                  AND id IN (SELECT invoice_id FROM equipment_procurement
                             WHERE station_id = :station_id AND invoice_id IS NOT NULL);""", COLUMNS, INVOICES)
                .single(call().bind("station_id", stationId))
                .map(FinanceInvoice.map())
                .all();
    }

    /**
     * The invoices of one account with their files, for the people of a partner station it is shared with, each read
     * without its positions.
     *
     * @param stationId the station keeping the account
     * @param accountId the account
     * @return the invoices, the newest first
     */
    public List<InvoiceView> findByAccount(int stationId, int accountId) {
        return query(VIEWS_LISTED + """
                WHERE i.station_id = :station_id
                  AND i.account_id = :account_id
                ORDER BY i.created_at DESC, i.id DESC;""")
                .single(call().bind("station_id", stationId).bind("account_id", accountId))
                .map(FinanceInvoiceRepository::view)
                .all();
    }

    /**
     * The open invoices of one account.
     *
     * @param stationId the station keeping the account
     * @param accountId the account
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> findOpenOn(int stationId, int accountId) {
        return query("""
                SELECT %s
                FROM %s i
                WHERE station_id = :station_id
                  AND account_id = :account_id
                  AND status = 'OPEN'
                ORDER BY due_date NULLS LAST, id;""", COLUMNS, INVOICES)
                .single(call().bind("station_id", stationId).bind("account_id", accountId))
                .map(FinanceInvoice.map())
                .all();
    }

    /**
     * The invoices of a station still waiting for somebody: those in the inbox and those open for payment.
     *
     * @param stationId the station
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> findWaiting(int stationId) {
        return query("""
                SELECT %s
                FROM %s i
                WHERE station_id = :station_id
                  AND status IN ('INBOX', 'OPEN')
                ORDER BY due_date NULLS LAST, id;""", COLUMNS, INVOICES)
                .single(call().bind("station_id", stationId))
                .map(FinanceInvoice.map())
                .all();
    }

    /**
     * One invoice of a station with its file.
     *
     * @param stationId the station
     * @param id        the invoice
     * @return the invoice, empty when the station has none of that id
     */
    public Optional<InvoiceView> findView(int stationId, int id) {
        return query(viewsOf(QUALIFIED) + """
                WHERE i.station_id = :station_id
                  AND i.id = :id;""")
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceInvoiceRepository::view)
                .first()
                .map(view -> view.withPayments(paymentsOf(view.invoice().claimId())));
    }

    /**
     * The bookings that paid on a claim, the earliest first.
     *
     * @param claimId the claim an invoice owns or bills
     * @return the payments
     */
    public List<ClaimPaymentLine> paymentsOf(int claimId) {
        return query(FinanceInvoiceSql.PAYMENT_LINES)
                .single(call().bind("claim_id", claimId))
                .map(ClaimPaymentLine.map())
                .all();
    }

    private static InvoiceView view(Row row) throws SQLException {
        return new InvoiceView(
                FinanceInvoice.map().map(row),
                row.getString("title"),
                row.getString("file_name"),
                row.getString("mime_type"),
                row.getLong("size_bytes"),
                row.getObject("booking_year", Integer.class),
                row.getObject("booking_number", Integer.class),
                FinanceBooking.referenceIn(row),
                readingOf(row.getString("reading")),
                false,
                false,
                row.getEnum("origin", InvoiceOrigin.class),
                issuedOf(row),
                List.of(),
                List.of(),
                null);
    }

    private static @Nullable IssuedDocument issuedOf(Row row) throws SQLException {
        Integer id = row.getObject("issued_id", Integer.class);
        if (id == null) return null;
        return new IssuedDocument(
                id, row.getString("issued_reference"), row.get("issued_last_sent_at", INSTANT_TIMESTAMP));
    }

    private static @Nullable InvoiceReading readingOf(@Nullable String json) {
        if (json == null) return null;
        try {
            return Json.MAPPER.readValue(json, InvoiceReading.class);
        } catch (JacksonException e) {
            return null;
        }
    }

    /**
     * Prefills an invoice in the inbox from what was read from its file, and keeps the reading beside it. Only
     * fields still empty are filled, so nothing a person entered is replaced.
     *
     * @param id             the invoice
     * @param reading        what was read
     * @param counterpartyId the address book entry the read IBAN belongs to, or null
     * @param partyName      the name to put in where no name is set yet, or null
     * @return whether the invoice was still in the inbox to prefill
     */
    public boolean prefill(
            int id, InvoiceReading reading, @Nullable Integer counterpartyId, @Nullable String partyName) {
        boolean draft = query("""
                        UPDATE finance_claim
                        SET due_on = COALESCE(due_on, :due_date),
                            amount_cents = COALESCE(amount_cents, :amount_cents),
                            counterparty_id = CASE
                                WHEN counterparty_id IS NULL AND member_id IS NULL AND party_name = '' THEN :counterparty_id
                                ELSE counterparty_id END,
                            party_name = CASE
                                WHEN counterparty_id IS NULL AND member_id IS NULL AND party_name = ''
                                    THEN COALESCE(:counterparty_name, '')
                                ELSE party_name END,
                            updated_at = now()
                        WHERE invoice_id = :id
                          AND draft;""")
                .single(call().bind("id", id)
                        .bind("due_date", reading.dueDate())
                        .bind("amount_cents", reading.amountCents())
                        .bind("counterparty_id", counterpartyId)
                        .bind("counterparty_name", partyName))
                .update()
                .changed();
        if (!draft) return false;
        query("""
                UPDATE finance_invoice i
                SET reading = CAST(:reading AS jsonb),
                    invoice_number = CASE WHEN invoice_number = '' THEN COALESCE(:invoice_number, '') ELSE invoice_number END,
                    invoice_date = COALESCE(invoice_date, :invoice_date),
                    vat_cents = COALESCE(vat_cents, :vat_cents),
                    vat_rate_permille = COALESCE(vat_rate_permille, :vat_rate_permille),
                    updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("reading", Json.MAPPER.writeValueAsString(reading))
                        .bind("invoice_number", reading.invoiceNumber())
                        .bind("invoice_date", reading.invoiceDate())
                        .bind("vat_cents", reading.vatCents())
                        .bind("vat_rate_permille", reading.vatRatePermille()))
                .update();
        return true;
    }

    /**
     * One invoice.
     *
     * @param id the invoice
     * @return the invoice, empty when there is none of that id
     */
    public Optional<FinanceInvoice> findById(int id) {
        return query("SELECT %s FROM %s i WHERE id = :id;", COLUMNS, INVOICES)
                .single(call().bind("id", id))
                .map(FinanceInvoice.map())
                .first();
    }

    /**
     * Some invoices of a station, read at once.
     *
     * @param stationId the station
     * @param ids       the invoices
     * @return those of them at that station
     */
    public List<FinanceInvoice> findByIds(int stationId, Collection<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        return query("SELECT %s FROM %s i WHERE station_id = :station_id AND id = ANY(:ids::INT[]);", COLUMNS, INVOICES)
                .single(call().bind("station_id", stationId).bind("ids", List.copyOf(ids), PostgreSqlTypes.INTEGER))
                .map(FinanceInvoice.map())
                .all();
    }

    /**
     * One invoice, locked until the transaction ends, so nothing changes it while the caller decides on it.
     *
     * @param id the invoice
     * @return the invoice, empty when there is none of that id
     */
    public Optional<FinanceInvoice> lock(int id) {
        query("""
                SELECT i.id
                FROM finance_invoice i JOIN finance_claim c ON c.invoice_id = i.id OR c.id = i.bills_claim_id
                WHERE i.id = :id
                FOR UPDATE;""").single(call().bind("id", id)).map(row -> 1).first();
        return findById(id);
    }

    /**
     * Records a document as an invoice in the inbox.
     *
     * @param stationId  the station
     * @param documentId the document holding its file
     * @param direction  which way its money goes
     * @param createdBy  the member putting it in, or null
     * @param accountId  the account it is put on, or null
     * @param categoryId what its money is for, or null
     * @return the stored invoice
     */
    public FinanceInvoice create(
            int stationId,
            int documentId,
            InvoiceDirection direction,
            @Nullable Integer createdBy,
            @Nullable Integer accountId,
            @Nullable Integer categoryId) {
        int id = query("""
                        INSERT INTO finance_invoice(station_id, document_id, direction, created_by)
                        VALUES (:station_id, :document_id, :direction, :created_by)
                        RETURNING id;""")
                .single(call().bind("station_id", stationId)
                        .bind("document_id", documentId)
                        .bind("direction", direction)
                        .bind("created_by", createdBy))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
        query("""
                INSERT INTO finance_claim(station_id, invoice_id, direction, draft, account_id, fund_id, category_id,
                                          created_by)
                VALUES (:station_id, :invoice_id, :direction, TRUE, :account_id,
                        (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = :account_id), :category_id,
                        :created_by);""")
                .single(call().bind("station_id", stationId)
                        .bind("invoice_id", id)
                        .bind("direction", claimDirection(direction))
                        .bind("account_id", accountId)
                        .bind("category_id", categoryId)
                        .bind("created_by", createdBy))
                .insert();
        return findById(id).orElseThrow();
    }

    /**
     * Records a document as an invoice issued for dues: it owns no claim, it bills the dues' claim.
     *
     * @param stationId  the station
     * @param documentId the document holding its file
     * @param claimId    the claim of the dues it bills
     * @param createdBy  the member issuing it
     * @return the stored invoice
     */
    public FinanceInvoice createBilling(int stationId, int documentId, int claimId, @Nullable Integer createdBy) {
        int id = query("""
                        INSERT INTO finance_invoice(station_id, document_id, direction, created_by, bills_claim_id)
                        VALUES (:station_id, :document_id, 'OUTGOING', :created_by, :claim_id)
                        RETURNING id;""")
                .single(call().bind("station_id", stationId)
                        .bind("document_id", documentId)
                        .bind("created_by", createdBy)
                        .bind("claim_id", claimId))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
        return findById(id).orElseThrow();
    }

    /**
     * Sets the invoice's own fields of an issued invoice for dues: its number, dates and VAT.
     *
     * @param id    the invoice
     * @param draft the values
     */
    public void describe(int id, InvoiceDraft draft) {
        query("""
                UPDATE finance_invoice
                SET invoice_number = :invoice_number, invoice_date = :invoice_date,
                    vat_rate_permille = :vat_rate_permille, vat_cents = :vat_cents, note = :note, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("invoice_number", Objects.requireNonNullElse(draft.invoiceNumber(), ""))
                        .bind("invoice_date", draft.invoiceDate())
                        .bind("vat_rate_permille", draft.vatRatePermille())
                        .bind("vat_cents", draft.vatCents())
                        .bind("note", Objects.requireNonNullElse(draft.note(), "")))
                .update();
    }

    private static String claimDirection(@Nullable InvoiceDirection direction) {
        return direction == InvoiceDirection.INCOMING ? "PAYABLE" : "RECEIVABLE";
    }

    /**
     * Places an invoice on a fund of its account.
     *
     * @param id     the invoice
     * @param fundId the fund
     */
    public void setFund(int id, int fundId) {
        query("UPDATE finance_claim SET fund_id = :fund_id WHERE invoice_id = :id;")
                .single(call().bind("id", id).bind("fund_id", fundId))
                .update();
    }

    /**
     * Replaces what is known about an invoice. Its status stays.
     *
     * @param id       the invoice
     * @param expected the status it was read in; a change made in between leaves it untouched
     * @param draft    its checked values
     * @param name     the name of whoever it is from or to
     * @return the stored invoice, empty when there is none of that id or its status moved
     */
    public Optional<FinanceInvoice> update(int id, InvoiceStatus expected, InvoiceDraft draft, String name) {
        var current = findById(id).filter(found -> found.status() == expected);
        if (current.isEmpty()) return Optional.empty();
        query("""
                UPDATE finance_invoice
                SET direction = :direction,
                    invoice_number = :invoice_number,
                    invoice_date = :invoice_date,
                    vat_rate_permille = :vat_rate_permille,
                    vat_cents = :vat_cents,
                    note = :note,
                    updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("direction", draft.direction())
                        .bind("invoice_number", Objects.requireNonNullElse(draft.invoiceNumber(), ""))
                        .bind("invoice_date", draft.invoiceDate())
                        .bind("vat_rate_permille", draft.vatRatePermille())
                        .bind("vat_cents", draft.vatCents())
                        .bind("note", Objects.requireNonNullElse(draft.note(), "")))
                .update();
        query("""
                UPDATE finance_claim
                SET direction = :claim_direction,
                    account_id = :account_id,
                    fund_id = CASE WHEN CAST(:account_id AS INTEGER) IS NULL THEN NULL
                                   ELSE COALESCE(CAST(:fund_id AS INTEGER),
                                                 (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = :account_id)) END,
                    category_id = :category_id,
                    counterparty_id = :counterparty_id,
                    member_id = :member_id,
                    party_name = :counterparty_name,
                    due_on = :due_date,
                    amount_cents = :amount_cents,
                    label = :invoice_number,
                    purpose = :invoice_number,
                    updated_at = now()
                WHERE invoice_id = :id;""")
                .single(call().bind("id", id)
                        .bind("claim_direction", claimDirection(draft.direction()))
                        .bind("account_id", draft.accountId())
                        .bind("fund_id", draft.fundId())
                        .bind("category_id", draft.categoryId())
                        .bind("counterparty_id", draft.counterpartyId())
                        .bind("member_id", draft.memberId())
                        .bind("counterparty_name", name)
                        .bind("due_date", draft.dueDate())
                        .bind("amount_cents", draft.amountCents())
                        .bind("invoice_number", Objects.requireNonNullElse(draft.invoiceNumber(), "")))
                .update();
        return findById(id);
    }

    /**
     * Moves an invoice to another status, if it still stands where it was read.
     *
     * @param id       the invoice
     * @param expected the status it was read in
     * @param status   the new status
     * @return whether an invoice was changed
     */
    public boolean setStatus(int id, InvoiceStatus expected, InvoiceStatus status) {
        var current = findById(id).filter(found -> found.status() == expected);
        if (current.isEmpty()) return false;
        boolean cancelled = status == InvoiceStatus.CANCELLED;
        query("UPDATE finance_invoice SET cancelled = :cancelled, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("cancelled", cancelled))
                .update();
        query("""
                UPDATE finance_claim
                SET release_kind = CASE WHEN :cancelled THEN 'CANCELLED' END, release_note = '', updated_at = now()
                WHERE invoice_id = :id;""").single(call().bind("id", id).bind("cancelled", cancelled)).update();
        return true;
    }

    /**
     * Takes an invoice out of the inbox, if it is still there and its account, amount and category are set.
     *
     * @param id the invoice
     * @return whether an invoice was changed
     */
    public boolean approve(int id) {
        return query("""
                UPDATE finance_claim SET draft = FALSE, updated_at = now()
                WHERE invoice_id = :id
                  AND draft
                  AND account_id IS NOT NULL
                  AND amount_cents IS NOT NULL
                  AND category_id IS NOT NULL;""").single(call().bind("id", id)).update().changed();
    }

    /**
     * Whether an invoice is one the station issued, drawn from a template and numbered.
     *
     * @param id the invoice
     * @return true when a finance document is that invoice
     */
    public boolean issued(int id) {
        return exists("SELECT 1 FROM finance_document WHERE invoice_id = :id;", call().bind("id", id));
    }

    /**
     * The invoices a station issued, drawn from a template and numbered.
     *
     * @param stationId the station
     * @return their ids
     */
    public Set<Integer> issuedAt(int stationId) {
        return Set.copyOf(query("""
                SELECT invoice_id
                FROM finance_document
                WHERE station_id = :station_id
                  AND invoice_id IS NOT NULL;""")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getInt("invoice_id"))
                .all());
    }

    /**
     * Takes a paid invoice back into the open ones, without its booking and its stamped copy.
     *
     * @param id the invoice
     * @return whether an invoice was changed; false when it was not paid
     */
    public boolean markUnpaid(int id) {
        return query("UPDATE finance_invoice SET paid_copy = FALSE, updated_at = now() WHERE id = :id AND paid_copy;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    /**
     * Records that a stamped copy of an invoice's file is kept, if the invoice is still paid by that booking.
     *
     * @param id        the invoice
     * @param bookingId the booking the copy was stamped for
     * @return whether the invoice was changed; false when its payment was undone in between
     */
    public boolean markPaidCopy(int id, int bookingId) {
        return query("""
                        UPDATE finance_invoice i SET paid_copy = TRUE
                        WHERE i.id = :id
                          AND EXISTS (SELECT 1 FROM %s v WHERE v.id = i.id AND v.status = 'PAID' AND v.booking_id = :booking_id);""".formatted(INVOICES))
                .single(call().bind("id", id).bind("booking_id", bookingId))
                .update()
                .changed();
    }

    /**
     * The day of the last payment on the claim an invoice owns or bills.
     *
     * @param id the invoice
     * @return the day, empty while nothing was paid on it
     */
    public Optional<LocalDate> lastPaymentOn(int id) {
        return query("""
                        SELECT max(b.booked_on) AS paid_on
                        FROM finance_invoice i
                             JOIN finance_claim c ON c.invoice_id = i.id OR c.id = i.bills_claim_id
                             JOIN finance_claim_payment cp ON cp.claim_id = c.id
                             JOIN finance_booking b ON b.id = cp.booking_id
                        WHERE i.id = :id;""")
                .single(call().bind("id", id))
                .map(row -> row.getObject("paid_on", LocalDate.class))
                .first();
    }

    /**
     * The invoice a booking paid.
     *
     * @param bookingId the booking
     * @return the invoice, empty when the booking paid none
     */
    public Optional<FinanceInvoice> paidBy(int bookingId) {
        return query("""
                        SELECT %s FROM %s i
                        WHERE claim_id = (SELECT claim_id FROM finance_claim_payment WHERE booking_id = :booking_id);""", COLUMNS, INVOICES)
                .single(call().bind("booking_id", bookingId))
                .map(FinanceInvoice.map())
                .first();
    }

    /**
     * Whether a category is used by an invoice.
     *
     * @param categoryId the category
     * @return true when at least one invoice names it
     */
    public boolean categoryUsed(int categoryId) {
        return exists(
                "SELECT 1 FROM finance_claim WHERE invoice_id IS NOT NULL AND category_id = :id;",
                call().bind("id", categoryId));
    }

    /**
     * The positions an invoice charges where it was issued here, in its order; none for an invoice that came in.
     *
     * @param invoiceId the invoice
     * @return the positions
     */
    public List<FinanceInvoicePosition> positionsOf(int invoiceId) {
        return query("""
                SELECT p.text, p.quantity, p.unit, p.unit_price_cents, p.vat_rate
                FROM finance_document_position p
                         JOIN finance_document d ON d.id = p.document_id
                WHERE d.invoice_id = :invoice_id
                ORDER BY p.position;""")
                .single(call().bind("invoice_id", invoiceId))
                .map(FinanceInvoicePosition.map())
                .all();
    }
}
