/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.i18n.Localizer;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Paying an invoice and undoing a payment.
 *
 * <p>Paying books the invoice's amount on its account, as spending for an invoice the station pays and as
 * income for one it is paid on, with the invoice's category and payee, and marks the invoice paid by that
 * booking, both at once. A copy of a PDF invoice then gets a paid stamp and is served in place of the
 * original, which stays downloadable. Undoing removes the booking and the stamped copy and opens the invoice
 * again, as long as the booking's financial year is open.
 *
 * <p>The booking of a paid invoice is changed and removed through the invoice only. A payment is announced, so a
 * member whose reimbursement it pays learns of it.
 */
@Singleton
public class FinanceInvoicePaymentService {
    private static final Logger log = LoggerFactory.getLogger(FinanceInvoicePaymentService.class);
    private static final Localizer LOCALIZER = new Localizer();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);

    private final FinanceInvoiceRepository invoices;
    private final FinanceBookingService bookingService;
    private final FinanceAccessService access;
    private final DocumentRepository documents;
    private final DocumentService documentService;
    private final PaidStamp stamp;
    private final FinanceCategoryRepository categories;
    private final StationRepository stations;
    private final FinanceReimbursementRepository reimbursements;
    private final DomainEventBus eventBus;

    @Inject
    public FinanceInvoicePaymentService(
            FinanceInvoiceRepository invoices,
            FinanceBookingService bookingService,
            FinanceAccessService access,
            DocumentRepository documents,
            DocumentService documentService,
            PaidStamp stamp,
            FinanceCategoryRepository categories,
            StationRepository stations,
            FinanceReimbursementRepository reimbursements,
            DomainEventBus eventBus) {
        this.invoices = invoices;
        this.bookingService = bookingService;
        this.access = access;
        this.documents = documents;
        this.documentService = documentService;
        this.stamp = stamp;
        this.categories = categories;
        this.stations = stations;
        this.reimbursements = reimbursements;
        this.eventBus = eventBus;
    }

    /**
     * Pays an open invoice: books its amount on its account and marks it paid by that booking.
     *
     * @param session the caller, who keeps the books of the invoice's account
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param paidOn  the day the money moved
     * @param purpose what the statement shows, the invoice number when left out
     * @return the booking that paid it
     */
    public FinanceBooking pay(
            StationSession session, InvoiceView view, @Nullable LocalDate paidOn, @Nullable String purpose) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.OPEN) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        Integer accountId = Objects.requireNonNull(invoice.accountId(), "an open invoice has an account");
        return payOn(
                access.requireBookkeeperOfFund(session, accountId, invoice.fundId()),
                view,
                paidOn,
                purpose,
                session.member().id());
    }

    /**
     * Pays an open invoice on an account whose books the caller keeps, a member of the station or the people of a
     * partner station the account is shared with as manager.
     *
     * @param account   the invoice's account, whose books the caller keeps
     * @param view      the invoice
     * @param paidOn    the day the money moved
     * @param purpose   what the statement shows, the invoice number when left out
     * @param createdBy the member who pays, or null for a partner station's person
     * @return the booking that paid it
     */
    public FinanceBooking payOn(
            ReadableAccount account,
            InvoiceView view,
            @Nullable LocalDate paidOn,
            @Nullable String purpose,
            @Nullable Integer createdBy) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.OPEN) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        if (!Integer.valueOf(account.account().id()).equals(invoice.accountId())) {
            throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        }
        long amount = Objects.requireNonNull(invoice.amountCents(), "an open invoice has an amount");
        requireNotOwnReceipt(invoice, createdBy);
        if (invoices.settledByDues(invoice.id())) throw FinanceRefusal.INVOICE_SETTLED_BY_DUES.raise();
        String text = purpose == null || purpose.isBlank() ? invoice.invoiceNumber() : purpose;
        var draft = new BookingDraft(
                paidOn,
                invoice.direction() == InvoiceDirection.INCOMING ? -amount : amount,
                invoice.categoryId(),
                invoice.counterpartyId(),
                invoice.memberId(),
                invoice.counterpartyName(),
                text,
                invoice.fundId());
        var booking = Transactions.call(() -> {
            var created = bookingService.createForInvoice(account, draft, createdBy);
            if (!invoices.markPaid(invoice, created.id(), created.bookedOn())) {
                throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
            }
            return created;
        });
        try {
            stampCopy(invoice, view, account.account().name(), booking);
        } catch (RuntimeException e) {
            log.warn("Invoice {} is paid, but its stamped copy could not be kept", invoice.id(), e);
        }
        eventBus.publish(new FinanceInvoicePaid(invoice.stationId(), invoice.id()));
        log.info("Paid invoice {} with booking {}", invoice.id(), booking.id());
        return booking;
    }

    /**
     * Undoes the payment of an invoice: removes its booking and its stamped copy and opens it again.
     *
     * @param session the caller, who keeps the books of the invoice's account
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     */
    public void undo(StationSession session, InvoiceView view) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.PAID) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        Integer accountId = Objects.requireNonNull(invoice.accountId(), "a paid invoice has an account");
        undoOn(
                access.requireBookkeeperOfFund(session, accountId, invoice.fundId())
                        .account(),
                view,
                session.member().id());
    }

    /**
     * Undoes the payment of an invoice on an account whose books the caller keeps.
     *
     * @param account  the invoice's account, whose books the caller keeps
     * @param view     the invoice
     * @param memberId the member of the station undoing it, or null for the people of a partner station
     */
    public void undoOn(FinanceAccount account, InvoiceView view, @Nullable Integer memberId) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.PAID) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        if (!Integer.valueOf(account.id()).equals(invoice.accountId())) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        requireNotOwnReceipt(invoice, memberId);
        if (invoices.settledByDues(invoice.id())) throw FinanceRefusal.INVOICE_SETTLED_BY_DUES.raise();
        Transactions.run(() -> {
            Integer bookingId = invoice.bookingId();
            if (bookingId != null) bookingService.removePayment(bookingId);
            if (!invoices.markUnpaid(invoice.id())) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        });
        documentService.deletePaidCopy(document(invoice));
        log.info("Undid the payment of invoice {}", invoice.id());
    }

    /**
     * The file of an invoice as it is served: the stamped copy of a paid invoice, otherwise the original.
     *
     * @param view     the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param original whether the original is asked for even where a stamped copy is kept
     * @return the bytes, empty when the store lost them
     */
    public Optional<byte[]> file(InvoiceView view, boolean original) {
        var document = document(view.invoice());
        if (!original && view.invoice().paidCopy()) {
            var copy = documentService.readPaidCopy(document);
            if (copy.isPresent()) return copy;
        }
        return documentService.read(document);
    }

    /**
     * Refuses a member who pays or takes back the payment of the receipt of their own reimbursement; another person
     * does that. The people of a partner station never filed one here.
     */
    private void requireNotOwnReceipt(FinanceInvoice invoice, @Nullable Integer memberId) {
        if (memberId != null && reimbursements.isReceiptOf(invoice.id(), memberId)) {
            throw FinanceRefusal.REIMBURSEMENT_OWN.raise();
        }
    }

    private void stampCopy(FinanceInvoice invoice, InvoiceView view, String accountName, FinanceBooking booking) {
        if (!"application/pdf".equals(view.mimeType())) return;
        var document = document(invoice);
        if (document.sealed()) return;
        var original = documentService.read(document).orElse(null);
        if (original == null) return;
        var lines = stampLines(invoice.stationId(), accountName, booking);
        stamp.stamp(original, lines).ifPresent(copy -> {
            documentService.storePaidCopy(document, copy);
            if (!invoices.markPaidCopy(invoice.id(), booking.id())) documentService.deletePaidCopy(document);
        });
    }

    private List<String> stampLines(int stationId, String accountName, FinanceBooking booking) {
        var station = stations.findById(stationId).orElse(null);
        String language = StationFormat.languageOf(station);
        var settings = categories.settings(stationId);
        String year = yearLabel(settings.yearStartMonth(), booking.year());
        var format = "en".equals(language) ? DateTimeFormatter.ISO_LOCAL_DATE : DAY;
        Map<String, String> texts = LOCALIZER.get("finance", language, "stamp");
        return List.of(
                texts.getOrDefault("paid", "{date}").replace("{date}", format.format(booking.bookedOn())),
                texts.getOrDefault("account", "{account}").replace("{account}", accountName),
                texts.getOrDefault("booking", "{year}-{number}")
                        .replace("{year}", year)
                        .replace("{number}", String.format(Locale.ROOT, "%04d", booking.number())));
    }

    /**
     * The name a financial year is shown by: the calendar year for a year starting in January, otherwise both
     * calendar years it spans, such as 2026/27.
     *
     * @param startMonth the month the financial year starts in
     * @param year       the calendar year it starts in
     * @return the label
     */
    static String yearLabel(int startMonth, int year) {
        if (startMonth == 1) return String.valueOf(year);
        return year + "/" + String.format(Locale.ROOT, "%02d", (year + 1) % 100);
    }

    private Document document(FinanceInvoice invoice) {
        return documents.findById(invoice.documentId()).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }
}
