/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.mapper.wrapper.Row;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores the invoices kept with a station's finances. */
@Singleton
public class FinanceInvoiceRepository {
    private static final String COLUMNS = """
            id, station_id, document_id, direction, status, account_id, fund_id, category_id, counterparty_id, member_id,
            counterparty_name, invoice_number, invoice_date, due_date, amount_cents, vat_rate_permille, vat_cents,
            note, booking_id, paid_on, paid_copy, created_by, created_at, updated_at, reading""";
    private static final String QUALIFIED = SqlSupport.alias("i", COLUMNS);
    /** The columns of an invoice in a list, its reading without the positions, which only one invoice shows. */
    private static final String LISTED = QUALIFIED.replace("i.reading", "i.reading - 'lines' AS reading");

    /**
     * Every invoice of a station with its file, the newest first, each read without its positions.
     *
     * @param stationId the station
     * @return the invoices
     */
    public List<InvoiceView> findByStation(int stationId) {
        return query("""
                SELECT
                    %s,
                    d.title, d.file_name, d.mime_type, d.size_bytes,
                    b.year AS booking_year, b.number AS booking_number
                FROM
                    finance_invoice i
                    JOIN member_document d ON d.id = i.document_id
                    LEFT JOIN finance_booking b ON b.id = i.booking_id
                WHERE i.station_id = :station_id
                ORDER BY i.created_at DESC, i.id DESC;""", LISTED)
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
                FROM finance_invoice
                WHERE station_id = :station_id
                  AND id IN (SELECT invoice_id FROM equipment_procurement
                             WHERE station_id = :station_id AND invoice_id IS NOT NULL);""", COLUMNS)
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
        return query("""
                SELECT
                    %s,
                    d.title, d.file_name, d.mime_type, d.size_bytes,
                    b.year AS booking_year, b.number AS booking_number
                FROM
                    finance_invoice i
                    JOIN member_document d ON d.id = i.document_id
                    LEFT JOIN finance_booking b ON b.id = i.booking_id
                WHERE i.station_id = :station_id
                  AND i.account_id = :account_id
                ORDER BY i.created_at DESC, i.id DESC;""", LISTED)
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
                FROM finance_invoice
                WHERE station_id = :station_id
                  AND account_id = :account_id
                  AND status = 'OPEN'
                ORDER BY due_date NULLS LAST, id;""", COLUMNS)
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
                FROM finance_invoice
                WHERE station_id = :station_id
                  AND status IN ('INBOX', 'OPEN')
                ORDER BY due_date NULLS LAST, id;""", COLUMNS)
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
        return query("""
                SELECT
                    %s,
                    d.title, d.file_name, d.mime_type, d.size_bytes,
                    b.year AS booking_year, b.number AS booking_number
                FROM
                    finance_invoice i
                    JOIN member_document d ON d.id = i.document_id
                    LEFT JOIN finance_booking b ON b.id = i.booking_id
                WHERE i.station_id = :station_id
                  AND i.id = :id;""", QUALIFIED)
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceInvoiceRepository::view)
                .first();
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
                readingOf(row.getString("reading")),
                false,
                false);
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
        return query("""
                UPDATE finance_invoice
                SET reading = CAST(:reading AS jsonb),
                    invoice_number = CASE WHEN invoice_number = '' THEN COALESCE(:invoice_number, '') ELSE invoice_number END,
                    invoice_date = COALESCE(invoice_date, :invoice_date),
                    due_date = COALESCE(due_date, :due_date),
                    vat_cents = CASE WHEN amount_cents IS NULL THEN COALESCE(vat_cents, :vat_cents) ELSE vat_cents END,
                    amount_cents = COALESCE(amount_cents, :amount_cents),
                    vat_rate_permille = COALESCE(vat_rate_permille, :vat_rate_permille),
                    counterparty_id = CASE
                        WHEN counterparty_id IS NULL AND member_id IS NULL AND counterparty_name = '' THEN :counterparty_id
                        ELSE counterparty_id END,
                    counterparty_name = CASE
                        WHEN counterparty_id IS NULL AND member_id IS NULL AND counterparty_name = ''
                            THEN COALESCE(:counterparty_name, '')
                        ELSE counterparty_name END,
                    updated_at = now()
                WHERE id = :id
                  AND status = 'INBOX';""")
                .single(call().bind("id", id)
                        .bind("reading", Json.MAPPER.writeValueAsString(reading))
                        .bind("invoice_number", reading.invoiceNumber())
                        .bind("invoice_date", reading.invoiceDate())
                        .bind("due_date", reading.dueDate())
                        .bind("amount_cents", reading.amountCents())
                        .bind("vat_cents", reading.vatCents())
                        .bind("vat_rate_permille", reading.vatRatePermille())
                        .bind("counterparty_id", counterpartyId)
                        .bind("counterparty_name", partyName))
                .update()
                .changed();
    }

    /**
     * One invoice.
     *
     * @param id the invoice
     * @return the invoice, empty when there is none of that id
     */
    public Optional<FinanceInvoice> findById(int id) {
        return SqlSupport.findById("finance_invoice", COLUMNS, id, FinanceInvoice.map());
    }

    /**
     * One invoice, locked until the transaction ends, so nothing changes it while the caller decides on it.
     *
     * @param id the invoice
     * @return the invoice, empty when there is none of that id
     */
    public Optional<FinanceInvoice> lock(int id) {
        return query("SELECT %s FROM finance_invoice WHERE id = :id FOR UPDATE;", COLUMNS)
                .single(call().bind("id", id))
                .map(FinanceInvoice.map())
                .first();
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
        return insertReturning(
                """
                INSERT
                INTO
                    finance_invoice(station_id, document_id, direction, status, created_by, account_id, category_id,
                                    fund_id)
                VALUES
                    (:station_id, :document_id, :direction, 'INBOX', :created_by, :account_id, :category_id,
                     (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = :account_id))
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("document_id", documentId)
                        .bind("direction", direction)
                        .bind("created_by", createdBy)
                        .bind("account_id", accountId)
                        .bind("category_id", categoryId),
                FinanceInvoice.map(),
                COLUMNS);
    }

    /**
     * Places an invoice on a fund of its account.
     *
     * @param id     the invoice
     * @param fundId the fund
     */
    public void setFund(int id, int fundId) {
        query("UPDATE finance_invoice SET fund_id = :fund_id WHERE id = :id;")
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
        return query("""
                UPDATE finance_invoice
                SET direction = :direction,
                    account_id = :account_id,
                    fund_id = COALESCE(CAST(:fund_id AS INTEGER),
                                       (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = :account_id)),
                    category_id = :category_id,
                    counterparty_id = :counterparty_id,
                    member_id = :member_id,
                    counterparty_name = :counterparty_name,
                    invoice_number = :invoice_number,
                    invoice_date = :invoice_date,
                    due_date = :due_date,
                    amount_cents = :amount_cents,
                    vat_rate_permille = :vat_rate_permille,
                    vat_cents = :vat_cents,
                    note = :note,
                    updated_at = now()
                WHERE id = :id
                  AND status = :expected
                RETURNING %s;""", COLUMNS)
                .single(call().bind("id", id)
                        .bind("expected", expected)
                        .bind("direction", draft.direction())
                        .bind("account_id", draft.accountId())
                        .bind("fund_id", draft.fundId())
                        .bind("category_id", draft.categoryId())
                        .bind("counterparty_id", draft.counterpartyId())
                        .bind("member_id", draft.memberId())
                        .bind("counterparty_name", name)
                        .bind("invoice_number", Objects.requireNonNullElse(draft.invoiceNumber(), ""))
                        .bind("invoice_date", draft.invoiceDate())
                        .bind("due_date", draft.dueDate())
                        .bind("amount_cents", draft.amountCents())
                        .bind("vat_rate_permille", draft.vatRatePermille())
                        .bind("vat_cents", draft.vatCents())
                        .bind("note", Objects.requireNonNullElse(draft.note(), "")))
                .map(FinanceInvoice.map())
                .first();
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
        return query("""
                UPDATE finance_invoice SET status = :status, updated_at = now()
                WHERE id = :id AND status = :expected;""")
                .single(call().bind("id", id).bind("expected", expected).bind("status", status))
                .update()
                .changed();
    }

    /**
     * Takes an invoice out of the inbox, if it is still there and its account, amount and category are set.
     *
     * @param id the invoice
     * @return whether an invoice was changed
     */
    public boolean approve(int id) {
        return query("""
                UPDATE finance_invoice SET status = 'OPEN', updated_at = now()
                WHERE id = :id
                  AND status = 'INBOX'
                  AND account_id IS NOT NULL
                  AND amount_cents IS NOT NULL
                  AND category_id IS NOT NULL;""").single(call().bind("id", id)).update().changed();
    }

    /**
     * Marks an open invoice paid by a booking, if it still stands as it was booked.
     *
     * @param booked    the invoice as it was read when the booking was made
     * @param bookingId the booking that paid it
     * @param paidOn    the day it was paid
     * @return whether an invoice was changed; false when it was no longer open or was changed in between
     */
    public boolean markPaid(FinanceInvoice booked, int bookingId, LocalDate paidOn) {
        return query("""
                UPDATE finance_invoice
                SET status = 'PAID', booking_id = :booking_id, paid_on = :paid_on, updated_at = now()
                WHERE id = :id
                  AND status = 'OPEN'
                  AND direction = :direction
                  AND account_id = :account_id
                  AND amount_cents = :amount_cents
                  AND category_id = :category_id;""")
                .single(call().bind("id", booked.id())
                        .bind("booking_id", bookingId)
                        .bind("paid_on", paidOn)
                        .bind("direction", booked.direction())
                        .bind("account_id", booked.accountId())
                        .bind("amount_cents", booked.amountCents())
                        .bind("category_id", booked.categoryId()))
                .update()
                .changed();
    }

    /**
     * Whether an invoice was issued for dues, which paying the dues settles.
     *
     * @param id the invoice
     * @return true when dues carry it
     */
    public boolean settledByDues(int id) {
        return exists("""
                SELECT 1
                FROM finance_document f JOIN finance_dues_entry e ON e.document_id = f.id
                WHERE f.invoice_id = :id;""", call().bind("id", id));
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
     * The invoices of a station issued for dues, which paying the dues settles.
     *
     * @param stationId the station
     * @return their ids
     */
    public Set<Integer> settledByDuesAt(int stationId) {
        return Set.copyOf(query("""
                SELECT f.invoice_id
                FROM finance_document f JOIN finance_dues_entry e ON e.document_id = f.id
                WHERE f.station_id = :station_id
                  AND f.invoice_id IS NOT NULL;""")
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
        return query("""
                UPDATE finance_invoice
                SET status = 'OPEN', booking_id = NULL, paid_on = NULL, paid_copy = FALSE, updated_at = now()
                WHERE id = :id AND status = 'PAID';""").single(call().bind("id", id)).update().changed();
    }

    /**
     * Records that a stamped copy of an invoice's file is kept, if the invoice is still paid by that booking.
     *
     * @param id        the invoice
     * @param bookingId the booking the copy was stamped for
     * @return whether the invoice was changed; false when its payment was undone in between
     */
    public boolean markPaidCopy(int id, int bookingId) {
        return query(
                        "UPDATE finance_invoice SET paid_copy = TRUE WHERE id = :id AND status = 'PAID' AND booking_id = :booking_id;")
                .single(call().bind("id", id).bind("booking_id", bookingId))
                .update()
                .changed();
    }

    /**
     * The invoice a booking paid.
     *
     * @param bookingId the booking
     * @return the invoice, empty when the booking paid none
     */
    public Optional<FinanceInvoice> paidBy(int bookingId) {
        return query("SELECT %s FROM finance_invoice WHERE booking_id = :booking_id;", COLUMNS)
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
        return exists("SELECT 1 FROM finance_invoice WHERE category_id = :id;", call().bind("id", categoryId));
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
