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
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.InvoicePaymentLine;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.i18n.Localizer;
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
    private final FinanceClaimService claims;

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
            DomainEventBus eventBus,
            FinanceClaimService claims) {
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
        this.claims = claims;
    }

    /**
     * Pays on an open invoice: books a payment on its account, in part or what is still owed.
     *
     * @param session     the caller, who keeps the books of the invoice's account
     * @param view        the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param paidOn      the day the money moved, the station's today when left out
     * @param amountCents what was paid, everything still owed when left out
     * @param purpose     what the statement shows, the invoice's purpose when left out
     * @return the booking that paid on it
     */
    public FinanceBooking pay(
            StationSession session,
            InvoiceView view,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.OPEN) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        Integer accountId = Objects.requireNonNull(invoice.accountId(), "an open invoice has an account");
        return payOn(
                access.requireBookkeeperOfFund(session, accountId, invoice.fundId()),
                view,
                paidOn,
                amountCents,
                purpose,
                ChangeActor.of(session));
    }

    /**
     * Pays on an open invoice on an account whose books the caller keeps, a member of the station or the people of a
     * partner station the account is shared with as manager. The payment goes on the claim the invoice owns or bills;
     * once that claim is paid in full the invoice is paid, its PDF gets a stamped copy and the payment is announced.
     *
     * @param account     the invoice's account, whose books the caller keeps
     * @param view        the invoice
     * @param paidOn      the day the money moved, the station's today when left out
     * @param amountCents what was paid, everything still owed when left out
     * @param purpose     what the statement shows, the invoice's purpose when left out
     * @param actor       who pays
     * @return the booking that paid on it
     */
    public FinanceBooking payOn(
            ReadableAccount account,
            InvoiceView view,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose,
            ChangeActor actor) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.OPEN) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        if (!Integer.valueOf(account.account().id()).equals(invoice.accountId())) {
            throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        }
        if (invoices.settledByDues(invoice.id())) throw FinanceRefusal.INVOICE_SETTLED_BY_DUES.raise();
        requireNotOwnReceipt(invoice, actor.memberId());
        boolean changed = invoices.findById(invoice.id())
                .filter(current -> Objects.equals(current.amountCents(), invoice.amountCents()))
                .isEmpty();
        if (changed) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        var booking = claims.payOn(actor, account, invoice.claimId(), amountCents, paidOn, purpose);
        var after = invoices.findById(invoice.id()).orElse(invoice);
        if (after.status() == InvoiceStatus.PAID) {
            try {
                stampCopy(after, view, account.account().name());
            } catch (RuntimeException e) {
                log.warn("Invoice {} is paid, but its stamped copy could not be kept", invoice.id(), e);
            }
            eventBus.publish(new FinanceInvoicePaid(invoice.stationId(), invoice.id()));
        }
        log.info("Paid {} on invoice {} with booking {}", booking.amountCents(), invoice.id(), booking.id());
        return booking;
    }

    /**
     * Undoes one payment of an invoice: removes its booking, and the stamped copy where the invoice was paid in full.
     *
     * @param session   the caller, who keeps the books of the invoice's account
     * @param view      the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param bookingId the booking that paid on it
     */
    public void undo(StationSession session, InvoiceView view, int bookingId) {
        var invoice = view.invoice();
        Integer accountId = invoice.accountId();
        if (accountId == null) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        undoOn(
                access.requireBookkeeperOfFund(session, accountId, invoice.fundId())
                        .account(),
                view,
                bookingId,
                ChangeActor.of(session));
    }

    /**
     * Undoes one payment of an invoice on an account whose books the caller keeps.
     *
     * @param account   the invoice's account, whose books the caller keeps
     * @param view      the invoice
     * @param bookingId the booking that paid on it
     * @param actor     who undoes it
     */
    public void undoOn(FinanceAccount account, InvoiceView view, int bookingId, ChangeActor actor) {
        var invoice = view.invoice();
        if (!Integer.valueOf(account.id()).equals(invoice.accountId())) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        if (invoices.settledByDues(invoice.id())) throw FinanceRefusal.INVOICE_SETTLED_BY_DUES.raise();
        if (invoice.paidCents() == 0) throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        requireNotOwnReceipt(invoice, actor.memberId());
        claims.undoOn(actor, claims.byId(invoice.claimId()), bookingId);
        boolean stillPaid = invoices.findById(invoice.id())
                .filter(after -> after.status() == InvoiceStatus.PAID)
                .isPresent();
        if (!stillPaid && invoices.markUnpaid(invoice.id())) documentService.deletePaidCopy(document(invoice));
        log.info("Undid payment {} of invoice {}", bookingId, invoice.id());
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

    private void stampCopy(FinanceInvoice invoice, InvoiceView view, String accountName) {
        if (!"application/pdf".equals(view.mimeType())) return;
        var document = document(invoice);
        if (document.sealed()) return;
        var original = documentService.read(document).orElse(null);
        if (original == null) return;
        var paying = invoices.paymentsOf(invoice.claimId());
        if (paying.isEmpty()) return;
        var lines = stampLines(invoice.stationId(), accountName, paying);
        Integer last = invoice.bookingId();
        stamp.stamp(original, lines).ifPresent(copy -> {
            documentService.storePaidCopy(document, copy);
            if (last == null || !invoices.markPaidCopy(invoice.id(), last)) documentService.deletePaidCopy(document);
        });
    }

    /** The stamp of an invoice paid in full: the day of its last payment, its account and every booking that paid it. */
    private List<String> stampLines(int stationId, String accountName, List<InvoicePaymentLine> paying) {
        var booking = paying.getLast();
        var station = stations.findById(stationId).orElse(null);
        String language = StationFormat.languageOf(station);
        var settings = categories.settings(stationId);
        var format = "en".equals(language) ? DateTimeFormatter.ISO_LOCAL_DATE : DAY;
        Map<String, String> texts = LOCALIZER.get("finance", language, "stamp");
        return List.of(
                texts.getOrDefault("paid", "{date}").replace("{date}", format.format(booking.bookedOn())),
                texts.getOrDefault("account", "{account}").replace("{account}", accountName),
                String.join(
                        ", ",
                        paying.stream()
                                .map(each -> texts.getOrDefault("booking", "{year}-{number}")
                                        .replace("{year}", yearLabel(settings.yearStartMonth(), each.year()))
                                        .replace("{number}", String.format(Locale.ROOT, "%04d", each.number())))
                                .toList()));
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
        return FinancialYear.label(startMonth, year, '/');
    }

    private Document document(FinanceInvoice invoice) {
        return documents.findById(invoice.documentId()).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }
}
