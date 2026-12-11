/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.DocumentBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentMail;
import dev.chojo.ember.feature.finance.entity.FinanceDonationTotal;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.FinanceOwnReceipt;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/**
 * Stores the invoices and donation receipts holders issue, their numbers, the donations a receipt confirms and
 * when each was mailed.
 */
@Singleton
public class FinanceDocumentRepository {
    private static final String SELECT = """
            SELECT
                f.id, f.station_id, f.holder_id, f.kind, f.year, f.number, f.reference, f.document_id, f.invoice_id,
                f.member_id, f.counterparty_id, f.recipient_name, f.recipient_address, f.recipient_email,
                f.amount_cents, f.issued_on, f.purpose, f.created_at,
                i.status AS invoice_status, i.account_id,
                d.file_name,
                m.sent_to AS last_sent_to, m.sent_at AS last_sent_at
            FROM
                finance_document f
                JOIN member_document d ON d.id = f.document_id
                LEFT JOIN """ + FinanceInvoiceSql.INVOICES + """
                    i ON i.id = f.invoice_id
                LEFT JOIN LATERAL (SELECT sent_to, sent_at
                                   FROM finance_document_mail
                                   WHERE document_id = f.id
                                   ORDER BY sent_at DESC, id DESC
                                   LIMIT 1) m ON TRUE""";

    /** The columns of a donation booking, as a booking row reads them. */
    private static final String BOOKING_COLUMNS = """
            b.id, b.station_id, b.account_id, b.fund_id, b.year, b.number, b.booked_on, b.amount_cents,
            b.category_id, b.counterparty_id, b.member_id, b.counterparty_name, b.purpose, b.transfer_id,
            b.created_by, b.created_at, b.updated_at""";

    /**
     * Income bookings in a category of donations, with the account and fund that show whose holder the money went to.
     */
    private static final String DONATIONS = """
            FROM finance_booking b
                 JOIN finance_account a ON a.id = b.account_id
                 LEFT JOIN finance_fund f ON f.id = b.fund_id
                 JOIN finance_category c ON c.id = b.category_id
            WHERE c.donation
              AND b.amount_cents > 0""";

    /** The holder a donation went to: its fund's, else its account's. */
    private static final String DONATION_HOLDER = "COALESCE(f.holder_id, a.holder_id)";

    /** A donation no receipt confirms yet. */
    private static final String UNCONFIRMED =
            "NOT EXISTS (SELECT 1 FROM finance_document_booking db WHERE db.booking_id = b.id)";

    /**
     * Hands out the next number of a holder's series in a year. A number handed out stays used, also when the
     * document it was meant for is never filed.
     *
     * @param holderId the holder
     * @param series   the series, {@link FinanceDocumentKind#series()}
     * @param year     the calendar year
     * @return one above the highest number handed out so far, 1 for the first document
     */
    public int nextNumber(int holderId, FinanceDocumentKind series, int year) {
        return query("""
                INSERT INTO finance_document_counter(holder_id, kind, year, last_number)
                VALUES (:holder_id, :kind, :year, 1)
                ON CONFLICT (holder_id, kind, year)
                    DO UPDATE SET last_number = finance_document_counter.last_number + 1
                RETURNING last_number;""")
                .single(call().bind("holder_id", holderId).bind("kind", series).bind("year", year))
                .map(row -> row.getInt("last_number"))
                .first()
                .orElseThrow();
    }

    /**
     * Records an issued document.
     *
     * @param draft what it is and states
     * @return the new document's id
     */
    public int create(Issued draft) {
        return query("""
                INSERT
                INTO
                    finance_document(station_id, holder_id, kind, year, number, reference, document_id, invoice_id,
                                     member_id, counterparty_id, recipient_name, recipient_address, recipient_email,
                                     amount_cents, issued_on, purpose, template_id, created_by)
                VALUES
                    (:station_id, :holder_id, :kind, :year, :number, :reference, :document_id, :invoice_id,
                     :member_id, :counterparty_id, :recipient_name, :recipient_address, :recipient_email,
                     :amount_cents, :issued_on, :purpose, :template_id, :created_by)
                RETURNING id;""")
                .single(call().bind("station_id", draft.stationId())
                        .bind("holder_id", draft.holderId())
                        .bind("kind", draft.kind())
                        .bind("year", draft.year())
                        .bind("number", draft.number())
                        .bind("reference", draft.reference())
                        .bind("document_id", draft.documentId())
                        .bind("invoice_id", draft.invoiceId())
                        .bind("member_id", draft.memberId())
                        .bind("counterparty_id", draft.counterpartyId())
                        .bind("recipient_name", draft.recipientName())
                        .bind("recipient_address", draft.recipientAddress())
                        .bind("recipient_email", draft.recipientEmail())
                        .bind("amount_cents", draft.amountCents())
                        .bind("issued_on", draft.issuedOn())
                        .bind("purpose", draft.purpose())
                        .bind("template_id", draft.templateId())
                        .bind("created_by", draft.createdBy()))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /**
     * Records the positions an issued invoice charges, numbered from one in their order.
     *
     * @param documentId the invoice
     * @param positions  what it charges, in the order of the invoice
     */
    public void addPositions(int documentId, List<FinanceInvoicePosition> positions) {
        for (int index = 0; index < positions.size(); index++) {
            var position = positions.get(index);
            query("""
                    INSERT
                    INTO
                        finance_document_position(document_id, position, text, quantity, unit, unit_price_cents,
                                                  vat_rate)
                    VALUES
                        (:document_id, :position, :text, :quantity, :unit, :unit_price_cents, :vat_rate);""")
                    .single(call().bind("document_id", documentId)
                            .bind("position", index + 1)
                            .bind("text", position.text())
                            .bind("quantity", position.quantity())
                            .bind("unit", position.unit())
                            .bind("unit_price_cents", position.unitPriceCents())
                            .bind("vat_rate", position.vatRate()))
                    .insert();
        }
    }

    /**
     * The positions an issued invoice charges, in its order; none for a receipt.
     *
     * @param documentId the document
     * @return the positions
     */
    public List<FinanceInvoicePosition> positionsOf(int documentId) {
        return query("""
                SELECT text, quantity, unit, unit_price_cents, vat_rate
                FROM finance_document_position
                WHERE document_id = :document_id
                ORDER BY position;""")
                .single(call().bind("document_id", documentId))
                .map(FinanceInvoicePosition.map())
                .all();
    }

    /**
     * Every document of a station, the newest first.
     *
     * @param stationId the station
     * @return the documents
     */
    public List<FinanceDocument> findByStation(int stationId) {
        return query(SELECT + """

                WHERE f.station_id = :station_id
                ORDER BY f.issued_on DESC, f.id DESC;""")
                .single(call().bind("station_id", stationId))
                .map(FinanceDocument.map())
                .all();
    }

    /**
     * The documents of a station addressed to a member or an address book entry, the newest first.
     *
     * @param stationId the station
     * @param party     the member or the address book entry
     * @return the documents
     */
    public List<FinanceDocument> findByParty(int stationId, FinanceParty party) {
        return query(SELECT + """

                WHERE f.station_id = :station_id
                  AND (f.member_id = :member_id OR f.counterparty_id = :counterparty_id)
                ORDER BY f.issued_on DESC, f.id DESC;""")
                .single(call().bind("station_id", stationId)
                        .bind("member_id", party.memberId())
                        .bind("counterparty_id", party.counterpartyId()))
                .map(FinanceDocument.map())
                .all();
    }

    /**
     * The documents of a station that concern one account and no other, by the bookings they confirm and the
     * invoice they issued.
     *
     * @param stationId the station
     * @param accountId the account
     * @return the documents, the newest first
     */
    public List<FinanceDocument> findOnlyOn(int stationId, int accountId) {
        return query(SELECT + """

                WHERE f.station_id = :station_id
                  AND f.id IN (SELECT concerned.document_id
                               FROM (SELECT db.document_id, b.account_id
                                     FROM finance_document_booking db
                                          JOIN finance_booking b ON b.id = db.booking_id
                                     WHERE b.station_id = :station_id
                                     UNION
                                     SELECT d.id, i.account_id
                                     FROM finance_document d JOIN """ + FinanceInvoiceSql.INVOICES + """
                    i ON i.id = d.invoice_id
                                     WHERE d.station_id = :station_id
                                       AND i.account_id IS NOT NULL) concerned
                               GROUP BY concerned.document_id
                               HAVING bool_and(concerned.account_id = :account_id))
                ORDER BY f.issued_on DESC, f.id DESC;""")
                .single(call().bind("station_id", stationId).bind("account_id", accountId))
                .map(FinanceDocument.map())
                .all();
    }

    /**
     * The bookings some donation receipts confirm, each with its account, year and printed number, the earliest
     * first.
     *
     * @param documentIds the receipts
     * @return the bookings per receipt; a receipt confirming none is missing
     */
    public Map<Integer, List<DocumentBooking>> bookingsOf(Collection<Integer> documentIds) {
        if (documentIds.isEmpty()) return Map.of();
        var confirmed = new HashMap<Integer, List<DocumentBooking>>();
        query("""
                        SELECT db.document_id, b.id, b.account_id, b.year, b.number, %s
                        FROM finance_document_booking db JOIN finance_booking b ON b.id = db.booking_id
                        WHERE db.document_id = ANY(:document_ids::INT[])
                        ORDER BY b.booked_on, b.id;""".formatted(FinanceBookingSql.startMonthOf("b")))
                .single(call().bind("document_ids", List.copyOf(documentIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(
                        row.getInt("document_id"),
                        new DocumentBooking(
                                row.getInt("id"),
                                row.getInt("account_id"),
                                row.getInt("year"),
                                FinanceBooking.referenceOf(
                                        row.getInt("year_start_month"), row.getInt("year"), row.getInt("number")))))
                .all()
                .forEach(entry -> confirmed
                        .computeIfAbsent(entry.getKey(), id -> new ArrayList<>())
                        .add(entry.getValue()));
        return confirmed;
    }

    /**
     * One document of a station.
     *
     * @param stationId the station
     * @param id        the document
     * @return the document, empty when the station has none of that id
     */
    public Optional<FinanceDocument> findById(int stationId, int id) {
        return query(SELECT + """

                WHERE f.station_id = :station_id
                  AND f.id = :id;""")
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceDocument.map())
                .first();
    }

    /**
     * Records a donation a receipt confirms, unless another receipt confirms it already.
     *
     * @param documentId the receipt
     * @param bookingId  the donation
     * @return whether it was recorded; false when another receipt confirms the donation
     */
    public boolean addBooking(int documentId, int bookingId) {
        return query("""
                INSERT INTO finance_document_booking(document_id, booking_id)
                VALUES (:document_id, :booking_id)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("document_id", documentId).bind("booking_id", bookingId))
                .insert()
                .changed();
    }

    /**
     * The donations a receipt confirms.
     *
     * @param documentId the receipt
     * @return the bookings' ids
     */
    public List<Integer> bookingsOf(int documentId) {
        return query("SELECT booking_id FROM finance_document_booking WHERE document_id = :document_id;")
                .single(call().bind("document_id", documentId))
                .map(row -> row.getInt("booking_id"))
                .all();
    }

    /**
     * Where a document's money lies: the account and fund of a donation a receipt confirms, or of the claim an issued
     * invoice owns or bills, as for dues.
     *
     * @param accountId the account
     * @param fundId    the fund, or null where none is known
     */
    public record Place(int accountId, @Nullable Integer fundId) {}

    /**
     * The places of one document.
     *
     * @param documentId the document
     * @return the places, empty where none is known
     */
    public Set<Place> placesOf(int documentId) {
        return Set.copyOf(query(PLACES + " WHERE p.document_id = :document_id;")
                .single(call().bind("document_id", documentId))
                .map(row -> new Place(row.getInt("account_id"), row.getObject("fund_id", Integer.class)))
                .all());
    }

    /**
     * The places of every document of a station, read at once.
     *
     * @param stationId the station
     * @return the places by document id
     */
    public Map<Integer, Set<Place>> placesByDocument(int stationId) {
        return placesWhere(" WHERE p.station_id = :station_id;", call().bind("station_id", stationId));
    }

    /**
     * The places of some documents, read at once.
     *
     * @param documentIds the documents
     * @return the places by document id
     */
    public Map<Integer, Set<Place>> placesByDocument(Collection<Integer> documentIds) {
        if (documentIds.isEmpty()) return Map.of();
        return placesWhere(
                " WHERE p.document_id = ANY(:ids::INT[]);",
                call().bind("ids", List.copyOf(documentIds), PostgreSqlTypes.INTEGER));
    }

    private static Map<Integer, Set<Place>> placesWhere(String where, Call call) {
        var places = new HashMap<Integer, Set<Place>>();
        query(PLACES + where)
                .single(call)
                .map(row -> Map.entry(
                        row.getInt("document_id"),
                        new Place(row.getInt("account_id"), row.getObject("fund_id", Integer.class))))
                .all()
                .forEach(entry -> places.computeIfAbsent(entry.getKey(), id -> new HashSet<>())
                        .add(entry.getValue()));
        return places;
    }

    private static final String PLACES = """
            SELECT p.document_id, p.account_id, p.fund_id FROM (
                SELECT d.id AS document_id, d.station_id, b.account_id, b.fund_id
                FROM finance_document d
                     JOIN finance_document_booking db ON db.document_id = d.id
                     JOIN finance_booking b ON b.id = db.booking_id
                UNION
                SELECT d.id, d.station_id, i.account_id, i.fund_id
                FROM finance_document d JOIN """ + FinanceInvoiceSql.INVOICES + """
                 i ON i.id = d.invoice_id
                WHERE i.account_id IS NOT NULL
            ) p""";

    /**
     * The accounts of the donations a receipt confirms.
     *
     * @param documentId the receipt
     * @return the accounts' ids
     */
    public List<Integer> accountsOf(int documentId) {
        return query("""
                SELECT DISTINCT b.account_id
                FROM finance_document_booking db JOIN finance_booking b ON b.id = db.booking_id
                WHERE db.document_id = :document_id;""")
                .single(call().bind("document_id", documentId))
                .map(row -> row.getInt("account_id"))
                .all();
    }

    /**
     * Whether a receipt confirms a booking.
     *
     * @param bookingId the booking
     * @return true when one does
     */
    public boolean confirms(int bookingId) {
        return exists(
                "SELECT 1 FROM finance_document_booking WHERE booking_id = :booking_id;",
                call().bind("booking_id", bookingId));
    }

    /**
     * The donations of one donor to a holder in a calendar year that no receipt confirms yet: income bookings in
     * a category of donations in a fund the holder holds, on whichever account, naming the member or the address book
     * entry.
     *
     * @param holderId       the holder
     * @param memberId       the donor as a member, or null
     * @param counterpartyId the donor as an address book entry, or null
     * @param year           the calendar year the money came in
     * @return the bookings, the earliest first
     */
    public List<FinanceBooking> unconfirmedDonations(
            int holderId, @Nullable Integer memberId, @Nullable Integer counterpartyId, int year) {
        return query("""
                SELECT %s
                %s
                  AND %s = :holder_id
                  AND b.member_id IS NOT DISTINCT FROM :member_id
                  AND b.counterparty_id IS NOT DISTINCT FROM :counterparty_id
                  AND extract(YEAR FROM b.booked_on) = :year
                  AND %s
                ORDER BY b.booked_on, b.id;""", BOOKING_COLUMNS, DONATIONS, DONATION_HOLDER, UNCONFIRMED)
                .single(call().bind("holder_id", holderId)
                        .bind("member_id", memberId)
                        .bind("counterparty_id", counterpartyId)
                        .bind("year", year))
                .map(FinanceBooking.map())
                .all();
    }

    /**
     * The donations of several members to a holder in a calendar year that no receipt confirms yet, as
     * {@link #unconfirmedDonations} reads them for one donor.
     *
     * @param holderId  the holder
     * @param memberIds the members the donations were given for
     * @param year      the calendar year the money came in
     * @return the bookings, the earliest first
     */
    public List<FinanceBooking> unconfirmedDonationsOf(int holderId, Collection<Integer> memberIds, int year) {
        if (memberIds.isEmpty()) return List.of();
        return query("""
                SELECT %s
                %s
                  AND %s = :holder_id
                  AND b.member_id = ANY(:member_ids)
                  AND extract(YEAR FROM b.booked_on) = :year
                  AND %s
                ORDER BY b.booked_on, b.id;""", BOOKING_COLUMNS, DONATIONS, DONATION_HOLDER, UNCONFIRMED)
                .single(call().bind("holder_id", holderId)
                        .bind("member_ids", List.copyOf(memberIds), PostgreSqlTypes.INTEGER)
                        .bind("year", year))
                .map(FinanceBooking.map())
                .all();
    }

    /**
     * What one member gave per holder and calendar year, in categories of donations, with the part no receipt
     * confirms yet, as {@link #unconfirmedDonations} reads it.
     *
     * @param stationId the station the bookings are kept at
     * @param memberId  the member who gave
     * @return a total per holder and year, the latest year first
     */
    public List<FinanceDonationTotal> donationTotals(int stationId, int memberId) {
        return query("""
                SELECT %s AS holder_id,
                       extract(YEAR FROM b.booked_on)::INTEGER AS year,
                       sum(b.amount_cents) AS total_cents,
                       COALESCE(sum(b.amount_cents) FILTER (WHERE %s), 0) AS unconfirmed_cents
                %s
                  AND b.station_id = :station_id
                  AND b.member_id = :member_id
                GROUP BY 1, 2
                ORDER BY 2 DESC, 1;""", DONATION_HOLDER, UNCONFIRMED, DONATIONS)
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(FinanceDonationTotal.map())
                .all();
    }

    /**
     * The donation receipts addressed to one of the given members, whoever the donations they confirm were given
     * for, each with the year of the donations it confirms.
     *
     * @param stationId   the station that issued them
     * @param addressedTo the members they are addressed to
     * @return the receipts, the earliest first
     */
    public List<FinanceOwnReceipt> receiptsAddressedTo(int stationId, Collection<Integer> addressedTo) {
        if (addressedTo.isEmpty()) return List.of();
        return query("""
                SELECT f.id, f.holder_id, f.kind, f.reference, f.issued_on, f.amount_cents,
                       min(extract(YEAR FROM b.booked_on))::INTEGER AS donation_year
                FROM finance_document f
                     JOIN finance_document_booking db ON db.document_id = f.id
                     JOIN finance_booking b ON b.id = db.booking_id
                WHERE f.station_id = :station_id
                  AND f.kind IN ('DONATION_RECEIPT', 'COLLECTIVE_RECEIPT')
                  AND f.member_id = ANY(:addressed_to)
                GROUP BY f.id
                ORDER BY f.issued_on, f.id;""")
                .single(call().bind("station_id", stationId)
                        .bind("addressed_to", List.copyOf(addressedTo), PostgreSqlTypes.INTEGER))
                .map(FinanceOwnReceipt.map())
                .all();
    }

    /**
     * The stored files of the finances that concern a member: every invoice naming them, which holds the
     * receipts of their reimbursements and the invoices issued to them, and every donation receipt issued to
     * them.
     *
     * @param memberId the member
     * @return the ids of the stored documents, in the order they were filed
     */
    public List<Integer> memberFiles(int memberId) {
        return query("""
                SELECT document_id FROM """ + FinanceInvoiceSql.INVOICES + """
                    i WHERE member_id = :member_id
                UNION
                SELECT document_id FROM finance_document WHERE member_id = :member_id AND invoice_id IS NULL
                ORDER BY document_id;""")
                .single(call().bind("member_id", memberId))
                .map(row -> row.getInt("document_id"))
                .all();
    }

    /**
     * When the documents issued to a member were mailed and to which address, for their personal data export.
     *
     * @param memberId the member the documents are addressed to
     * @return one entry per mailing, the oldest first
     */
    public List<MemberMail> mailsTo(int memberId) {
        return query("""
                SELECT d.reference, m.sent_to, m.sent_at
                FROM finance_document_mail m
                JOIN finance_document d ON d.id = m.document_id
                WHERE d.member_id = :member_id
                ORDER BY m.sent_at, m.id;""")
                .single(call().bind("member_id", memberId))
                .map(row -> new MemberMail(
                        row.getString("reference"), row.getString("sent_to"), row.get("sent_at", INSTANT_TIMESTAMP)))
                .all();
    }

    /**
     * Records that a document was mailed.
     *
     * @param documentId the document
     * @param sentTo     the address it went to
     * @param sentBy     the member who sent it
     */
    public void addMail(int documentId, String sentTo, int sentBy) {
        query("""
                INSERT INTO finance_document_mail(document_id, sent_to, sent_by)
                VALUES (:document_id, :sent_to, :sent_by);""")
                .single(call().bind("document_id", documentId)
                        .bind("sent_to", sentTo)
                        .bind("sent_by", sentBy))
                .insert();
    }

    /**
     * When a document was mailed, the latest first.
     *
     * @param documentId the document
     * @return the mails
     */
    public List<FinanceDocumentMail> mailsOf(int documentId) {
        return query("""
                SELECT sent_to, sent_by, sent_at
                FROM finance_document_mail
                WHERE document_id = :document_id
                ORDER BY sent_at DESC, id DESC;""")
                .single(call().bind("document_id", documentId))
                .map(FinanceDocumentMail.map())
                .all();
    }

    /**
     * The documents issued for bookings: the receipts that confirm them and the invoices they paid. A collective
     * receipt appears once for each booking it confirms.
     *
     * @param stationId  the station
     * @param bookingIds the bookings
     * @return the documents with the booking each belongs to, in the order they were issued
     */
    public List<IssuedFor> issuedFor(int stationId, Collection<Integer> bookingIds) {
        if (bookingIds.isEmpty()) return List.of();
        return query("SELECT issued.*, x.booking_id FROM (" + SELECT + """
                ) issued
                    JOIN (SELECT document_id, booking_id
                          FROM finance_document_booking
                          UNION ALL
                          SELECT paid.id, cp.booking_id
                          FROM finance_document paid
                               JOIN finance_invoice paying ON paying.id = paid.invoice_id
                               JOIN finance_claim pc ON pc.invoice_id = paying.id OR pc.id = paying.bills_claim_id
                               JOIN finance_claim_payment cp ON cp.claim_id = pc.id) x ON x.document_id = issued.id
                WHERE issued.station_id = :station_id
                  AND x.booking_id = ANY(:booking_ids::INT[])
                ORDER BY issued.issued_on, issued.id;""")
                .single(call().bind("station_id", stationId)
                        .bind("booking_ids", List.copyOf(bookingIds), PostgreSqlTypes.INTEGER))
                .map(row -> new IssuedFor(
                        row.getInt("booking_id"), FinanceDocument.map().map(row)))
                .all();
    }

    /**
     * A document issued for a booking.
     *
     * @param bookingId the booking it confirms or that paid it
     * @param document  the document
     */
    public record IssuedFor(int bookingId, FinanceDocument document) {}

    /**
     * A mailing of a document issued to a member.
     *
     * @param reference the number of the document that was mailed
     * @param sentTo    the address it went to
     * @param sentAt    when it was sent
     */
    public record MemberMail(String reference, String sentTo, Instant sentAt) {}

    /**
     * A document as it is recorded when issued.
     *
     * @param invoiceId      the outgoing invoice an invoice is, null for a receipt
     * @param memberId       the member it is addressed to, or null
     * @param counterpartyId the address book entry it is addressed to, or null
     * @param templateId     the template it was drawn from, null for a document drawn from no template
     * @param createdBy      the member who issued it
     */
    public record Issued(
            int stationId,
            int holderId,
            FinanceDocumentKind kind,
            int year,
            int number,
            String reference,
            int documentId,
            @Nullable Integer invoiceId,
            @Nullable Integer memberId,
            @Nullable Integer counterpartyId,
            String recipientName,
            String recipientAddress,
            String recipientEmail,
            long amountCents,
            LocalDate issuedOn,
            String purpose,
            @Nullable Integer templateId,
            int createdBy) {}
}
