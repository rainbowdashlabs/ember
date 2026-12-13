/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentRecipient;
import dev.chojo.ember.feature.finance.entity.InvoiceClaimState;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureLink;
import dev.chojo.ember.feature.finance.entity.InvoiceIssueExtras;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.service.FinanceClaimService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceInvoiceIssue;
import dev.chojo.ember.feature.finance.service.InvoicePaymentCodes;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import dev.chojo.ember.feature.generator.service.PlaceholderResolver;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.entity.LoanInvoice;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanInvoiceRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.i18n.Localizer;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The invoice of a loan to a guest or a member, issued through the finances from the loan's charges. The fund and the
 * income category come from where the station books its loan invoices, which a bookkeeper of that fund set, so
 * every lending manager issues, reads and mails the invoices of the station's loans without keeping its books.
 * Payments, cancelling and the rest of the finances stay with the bookkeepers. A guest's invoice goes to the billing
 * address the loan keeps, a member's to the member's record. A loan has one current invoice, the last one issued that
 * is not cancelled; a cancelled one is replaced by issuing again. A guest keeps reading their invoice by their link
 * after the station switched its finances off, since the invoice stays valid.
 */
@Singleton
public class LoanInvoiceService {
    /** The key the finances mark loan invoices with. */
    public static final String FEATURE = "lending";

    private static final Localizer LOCALIZER = new Localizer();
    private static final Set<LendingStatus> INVOICEABLE =
            EnumSet.of(LendingStatus.APPROVED, LendingStatus.LENT, LendingStatus.RETURNED);

    /** How many days after it is issued the invoice of a loan is due. */
    static final int PAYMENT_DAYS = 14;

    private final LendingRepository loans;
    private final LendingGuestRepository guests;
    private final StationRepository stations;
    private final LoanChargeRepository charges;
    private final LoanInvoiceRepository invoices;
    private final LendingInvoicingService invoicing;
    private final FinanceDocumentService documents;
    private final FinanceDocumentRepository documentRecords;
    private final FinanceClaimService claims;
    private final InvoicePaymentCodes paymentCodes;
    private final PlaceholderResolver resolver;
    private final LoanPaperwork paperwork;
    private final BorrowerLoans borrowerLoans;

    @Inject
    public LoanInvoiceService(
            LendingRepository loans,
            LendingGuestRepository guests,
            StationRepository stations,
            LoanChargeRepository charges,
            LoanInvoiceRepository invoices,
            LendingInvoicingService invoicing,
            FinanceDocumentService documents,
            FinanceDocumentRepository documentRecords,
            FinanceClaimService claims,
            InvoicePaymentCodes paymentCodes,
            PlaceholderResolver resolver,
            LoanPaperwork paperwork,
            BorrowerLoans borrowerLoans) {
        this.loans = loans;
        this.guests = guests;
        this.stations = stations;
        this.charges = charges;
        this.invoices = invoices;
        this.invoicing = invoicing;
        this.documents = documents;
        this.documentRecords = documentRecords;
        this.claims = claims;
        this.paymentCodes = paymentCodes;
        this.resolver = resolver;
        this.paperwork = paperwork;
        this.borrowerLoans = borrowerLoans;
    }

    /**
     * Where the invoice of a loan of the station stands, and what keeps it from being issued.
     *
     * @param session the caller, who manages lending
     * @param loan    the loan, of the caller's station
     * @return the invoice view
     */
    public LoanInvoiceView view(StationSession session, LendingRequest loan) {
        int stationId = session.stationId();
        var history = history(stationId, loan.id());
        var current = history.stream().filter(Issued::current).findFirst();
        var setting = invoicing.view(session).setting();
        var missing = new ArrayList<Missing>();
        if (setting == null) missing.add(Missing.INVOICING);
        if (!INVOICEABLE.contains(loan.status())) missing.add(Missing.APPROVAL);
        if (charges.find(loan.id()).isEmpty()) missing.add(Missing.CHARGES);
        if (loan.borrowerKind() == BorrowerKind.GUEST
                && loans.billingAddress(loan.id()).isEmpty()) {
            missing.add(Missing.BILLING_ADDRESS);
        }
        var shown = current.map(found -> new IssuedInvoice(found.invoice().reference(), found.state()));
        var earlier = history.stream()
                .filter(found -> !found.current())
                .map(found -> new EarlierInvoice(found.invoice().reference(), found.state() == null))
                .toList();
        boolean canSend = current.map(Issued::document).isPresent();
        return new LoanInvoiceView(
                shown.orElse(null), earlier, missing, current.isEmpty() && missing.isEmpty(), canSend);
    }

    /**
     * Issues the invoice of a loan of the station from its charges.
     *
     * @param session the caller, who manages lending
     * @param loan    the loan, of the caller's station
     * @return the invoice view after issuing
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not yet approved, already
     *                                                     invoiced, has no charges or, for a guest, no billing
     *                                                     address, or when the station does not invoice its loans
     */
    public LoanInvoiceView issue(StationSession session, LendingRequest loan) {
        int stationId = session.stationId();
        if (!INVOICEABLE.contains(loan.status())) throw FederationRefusal.LENDING_INVOICE_NOT_YET.raise();
        Transactions.run(() -> issueLocked(session, stationId, loan));
        return view(session, loan);
    }

    private void issueLocked(StationSession session, int stationId, LendingRequest loan) {
        loans.lockRequest(loan.id());
        if (invoiced(stationId, loan.id())) throw FederationRefusal.LENDING_INVOICE_ISSUED.raise();
        var setting = invoicing.invoicing(stationId).orElseThrow(FederationRefusal.LENDING_INVOICING_NOT_SET_UP::raise);
        var positions = charges.find(loan.id()).stream().map(LoanCharge::draft).toList();
        if (positions.isEmpty()) throw FederationRefusal.LENDING_INVOICE_WITHOUT_CHARGES.raise();
        var station = stations.findById(stationId).orElse(null);
        String language = StationFormat.languageOf(station);
        var texts = LOCALIZER.get("lending", language, "invoice");
        boolean guest = loan.borrowerKind() == BorrowerKind.GUEST;
        var facts = paperwork.factsOf(loan);
        LocalDate issuedOn = StationFormat.today(station);
        var issued = documents.issueVouchedInvoice(
                session,
                new FinanceInvoiceIssue(
                        setting.accountId(),
                        setting.categoryId(),
                        recipientOf(loan),
                        positions,
                        texts.getOrDefault(guest ? "purposeGuest" : "purposeMember", "{period}")
                                .replace("{period}", period(loan, language, texts)),
                        issuedOn,
                        issuedOn.plusDays(PAYMENT_DAYS),
                        setting.fundId()),
                new InvoiceIssueExtras(
                        loanValues(stationId, facts),
                        new InvoiceFeatureLink(
                                FEATURE, texts.getOrDefault(guest ? "labelGuest" : "labelMember", FEATURE))));
        invoices.add(loan.id(), issued.id(), requireInvoiceId(issued), issued.reference());
    }

    /**
     * Mails the current invoice of a loan of the station to the borrower through the finances.
     *
     * @param session the caller, who manages lending
     * @param loan    the loan, of the caller's station
     * @return the invoice view after sending
     */
    public LoanInvoiceView send(StationSession session, LendingRequest loan) {
        var current =
                current(session.stationId(), loan.id()).orElseThrow(FederationRefusal.LENDING_INVOICE_NONE::raise);
        documents.sendVouched(session, current.document(), null);
        return view(session, loan);
    }

    /**
     * The current invoice of a loan, read for its borrower: the guest on their link's page or the member on their loan.
     *
     * @param loan the loan, already found for the borrower
     * @return the invoice and where it stands, empty while none is issued
     */
    public Optional<BorrowerInvoice> forBorrower(LendingRequest loan) {
        int stationId = borrowerLoans.stationOf(loan);
        return current(stationId, loan.id())
                .map(found -> new BorrowerInvoice(
                        found.invoice().reference(),
                        found.state().amountCents(),
                        found.state().openCents(),
                        found.state().state(),
                        payable(found.state())));
    }

    /**
     * The PDF of a loan's current invoice, for its borrower.
     *
     * @param loan the loan, already found for the borrower
     * @return the file
     */
    public byte[] fileForBorrower(LendingRequest loan) {
        var found = current(borrowerLoans.stationOf(loan), loan.id())
                .orElseThrow(FederationRefusal.LENDING_INVOICE_NONE::raise);
        return documents.file(found.document());
    }

    /**
     * The PDF of one of a loan's invoices, the current or an earlier one, for the lending managers of its station.
     *
     * @param stationId the station lending the items
     * @param loan      the loan, of the station
     * @param reference the invoice number, or null for the current invoice
     * @return the file with its name
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan has no such invoice, or its file was deleted
     *                                                     after its retention
     */
    public InvoiceFile fileForLender(int stationId, LendingRequest loan, @Nullable String reference) {
        var document = history(stationId, loan.id()).stream()
                .filter(found -> reference == null
                        ? found.current()
                        : reference.equals(found.invoice().reference()))
                .map(Issued::document)
                .filter(Objects::nonNull)
                .findFirst()
                .orElseThrow(FederationRefusal.LENDING_INVOICE_NONE::raise);
        return new InvoiceFile(document.fileName(), documents.file(document));
    }

    /**
     * The PDF of an invoice with the name it is saved under.
     *
     * @param fileName the file name
     * @param content  the PDF
     */
    public record InvoiceFile(String fileName, byte[] content) {}

    /**
     * The file name of a loan's current invoice, for its borrower.
     *
     * @param loan the loan, already found for the borrower
     * @return the file name
     */
    public String fileNameForBorrower(LendingRequest loan) {
        var found = current(borrowerLoans.stationOf(loan), loan.id())
                .orElseThrow(FederationRefusal.LENDING_INVOICE_NONE::raise);
        return found.document().fileName();
    }

    /**
     * The payment code for what is still open on a loan's current invoice, for its borrower.
     *
     * @param loan the loan, already found for the borrower
     * @return the code as a picture
     */
    public byte[] paymentCodeForBorrower(LendingRequest loan) {
        int stationId = borrowerLoans.stationOf(loan);
        var found = current(stationId, loan.id()).orElseThrow(FederationRefusal.LENDING_INVOICE_NONE::raise);
        var claim = claims.ofOutgoingInvoice(stationId, found.state().invoiceId())
                .orElseThrow(FederationRefusal.LENDING_INVOICE_NONE::raise);
        return paymentCodes.codeForReceivable(claim);
    }

    /**
     * Whether a loan has a current invoice, which fixes its charges.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @return whether one is issued and not cancelled, including one the finances deleted after its retention
     */
    public boolean invoiced(int stationId, int requestId) {
        return history(stationId, requestId).stream().anyMatch(Issued::current);
    }

    private Optional<Current> current(int stationId, int requestId) {
        return history(stationId, requestId).stream()
                .filter(Issued::current)
                .filter(found -> found.state() != null && found.document() != null)
                .findFirst()
                .map(found -> new Current(
                        found.invoice(),
                        Objects.requireNonNull(found.state()),
                        Objects.requireNonNull(found.document())));
    }

    /**
     * Every invoice issued for a loan, the latest first, with where it stands. The current one is the latest that is
     * not cancelled; one the finances deleted after its retention still counts as current, since it was never
     * cancelled, and keeps the loan invoiced.
     */
    private List<Issued> history(int stationId, int requestId) {
        var found = new ArrayList<Issued>();
        boolean currentSeen = false;
        for (LoanInvoice invoice : invoices.findByRequest(requestId)) {
            Integer invoiceId = invoice.invoiceId();
            var state = invoiceId == null
                    ? null
                    : claims.stateOfInvoice(stationId, invoiceId).orElse(null);
            Integer documentId = invoice.financeDocumentId();
            var document = documentId == null
                    ? null
                    : documentRecords.findById(stationId, documentId).orElse(null);
            boolean cancelled = state != null && state.cancelled();
            boolean current = !currentSeen && !cancelled;
            if (current) currentSeen = true;
            found.add(new Issued(invoice, state, document, current));
        }
        return found;
    }

    private FinanceDocumentRecipient recipientOf(LendingRequest loan) {
        if (loan.borrowerKind() == BorrowerKind.MEMBER) {
            return new FinanceDocumentRecipient(loan.borrowerMemberId(), null, null, null, null);
        }
        String address =
                loans.billingAddress(loan.id()).orElseThrow(FederationRefusal.LENDING_INVOICE_WITHOUT_ADDRESS::raise);
        Integer guestId = loan.borrowerGuestId();
        String mail = guestId == null
                ? null
                : guests.findById(guestId).map(found -> found.mail()).orElse(null);
        return new FinanceDocumentRecipient(null, null, loan.borrowerName(), address, mail);
    }

    private PlaceholderContributor loanValues(int stationId, LoanFacts facts) {
        var context = GenerationContext.forLoan(null, DocumentIssuer.NONE, facts);
        var known = new HashMap<String, Optional<String>>();
        return (key, language) -> key.startsWith("loan.")
                ? known.computeIfAbsent(
                        language.name() + ":" + key,
                        ignored -> Optional.ofNullable(resolver.forLoan(stationId, Set.of(key), language, context)
                                .values()
                                .get(key)))
                : Optional.empty();
    }

    private static String period(LendingRequest loan, String language, Map<String, String> texts) {
        var format = DateTimeFormatter.ofPattern("en".equals(language) ? "yyyy-MM-dd" : "dd.MM.yyyy");
        LocalDate from = loan.requestedDateFrom();
        LocalDate to = loan.requestedDateTo();
        if (from.equals(to)) return format.format(from);
        return format.format(from) + texts.getOrDefault("periodJoin", " - ") + format.format(to);
    }

    private static boolean payable(InvoiceClaimState state) {
        return state.openCents() > 0 && state.state() == ClaimState.OPEN;
    }

    private static int requireInvoiceId(FinanceDocument document) {
        Integer id = document.invoiceId();
        if (id == null) throw new IllegalStateException("An issued invoice carries its outgoing invoice");
        return id;
    }

    /**
     * A loan to a guest or a member of the station.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @return the loan
     */
    public LendingRequest requireOwnedLoan(int stationId, int requestId) {
        return borrowerLoans.requireOwned(stationId, requestId);
    }

    private record Current(LoanInvoice invoice, InvoiceClaimState state, FinanceDocument document) {}

    private record Issued(
            LoanInvoice invoice,
            @Nullable InvoiceClaimState state,
            @Nullable FinanceDocument document,
            boolean current) {}

    /** What keeps the invoice of a loan from being issued. */
    public enum Missing {
        /** The station does not invoice its loans. */
        INVOICING,
        /** The loan is not approved yet. */
        APPROVAL,
        /** The loan charges nothing. */
        CHARGES,
        /** A guest's loan has no billing address. */
        BILLING_ADDRESS
    }

    /**
     * The current invoice of a loan and where it stands.
     *
     * @param reference the invoice number
     * @param state     amount, what is paid, what is open, and its state in the finances; {@code null} once the
     *                  finances deleted it after its retention
     */
    public record IssuedInvoice(String reference, @Nullable InvoiceClaimState state) {}

    /**
     * An earlier invoice of a loan, kept for its history.
     *
     * @param reference the invoice number
     * @param deleted   whether the finances deleted it after its retention, rather than it being cancelled
     */
    public record EarlierInvoice(String reference, boolean deleted) {}

    /**
     * The invoice of a loan as a lending manager sees it.
     *
     * @param invoice  the current invoice, or {@code null} while none is issued
     * @param earlier  the invoices issued before it, cancelled or deleted, the latest first
     * @param missing  what keeps it from being issued
     * @param canIssue whether the caller can issue it now
     * @param canSend  whether the current one can be mailed, which every lending manager may do
     */
    public record LoanInvoiceView(
            @Nullable IssuedInvoice invoice,
            List<EarlierInvoice> earlier,
            List<Missing> missing,
            boolean canIssue,
            boolean canSend) {}

    /**
     * The current invoice of a loan as its borrower sees it.
     *
     * @param reference   the invoice number
     * @param amountCents what it asks for
     * @param openCents   what is still open
     * @param state       its state in the finances
     * @param payable     whether something is open to pay, so a payment code is offered
     */
    public record BorrowerInvoice(
            String reference, long amountCents, long openCents, ClaimState state, boolean payable) {}
}
