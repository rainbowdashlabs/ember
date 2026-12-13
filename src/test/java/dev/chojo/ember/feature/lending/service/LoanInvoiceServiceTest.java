/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.InvoiceClaimState;
import dev.chojo.ember.feature.finance.entity.InvoiceIssueExtras;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.service.FinanceClaimService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceInvoiceIssue;
import dev.chojo.ember.feature.finance.service.InvoicePaymentCodes;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.ResolvedValues;
import dev.chojo.ember.feature.generator.service.PlaceholderResolver;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LendingGuest;
import dev.chojo.ember.feature.lending.entity.LendingInvoicing;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.entity.LoanInvoice;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanInvoiceRepository;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingSetting;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingView;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.EarlierInvoice;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The invoice of a loan: issued from its charges through the finances, to the guest's billing address or the member's
 * record, marked as a rental, one current invoice at a time, its paid state read from the finances.
 */
class LoanInvoiceServiceTest extends RepositoryTestBase {
    private static final int STATION = 3;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final LocalDate FROM = LocalDate.of(2030, 6, 12);
    private static final LocalDate TO = LocalDate.of(2030, 6, 14);

    private LendingRepository lendingLoans;
    private LoanChargeRepository charges;
    private LoanInvoiceRepository invoices;
    private LendingInvoicingService invoicing;
    private FinanceDocumentService documents;
    private FinanceDocumentRepository documentRecords;
    private FinanceClaimService claims;
    private PlaceholderResolver resolver;
    private LoanInvoiceService service;
    private StationSession keeper;

    @BeforeEach
    void setUp() {
        lendingLoans = mock(LendingRepository.class);
        charges = mock(LoanChargeRepository.class);
        invoices = mock(LoanInvoiceRepository.class);
        invoicing = mock(LendingInvoicingService.class);
        documents = mock(FinanceDocumentService.class);
        documentRecords = mock(FinanceDocumentRepository.class);
        claims = mock(FinanceClaimService.class);
        resolver = mock(PlaceholderResolver.class);
        var stations = mock(StationRepository.class);
        var station = mock(Station.class);
        when(station.id()).thenReturn(STATION);
        when(station.locale()).thenReturn("de-DE");
        when(stations.requireUid(STATION)).thenReturn(OWN);
        when(stations.findById(STATION)).thenReturn(Optional.of(station));
        when(stations.findHereByUid(OWN)).thenReturn(Optional.of(station));
        var guests = mock(LendingGuestRepository.class);
        when(guests.findById(5))
                .thenReturn(Optional.of(new LendingGuest(
                        5,
                        STATION,
                        "Erika Gast",
                        "erika@example.test",
                        null,
                        null,
                        "[]",
                        Instant.EPOCH,
                        Instant.EPOCH)));
        var paperwork = mock(LoanPaperwork.class);
        when(paperwork.factsOf(any()))
                .thenReturn(new LoanFacts("Erika Gast", "Weg 1", null, FROM, TO, "", List.of(), List.of()));
        service = new LoanInvoiceService(
                lendingLoans,
                guests,
                stations,
                charges,
                invoices,
                invoicing,
                documents,
                documentRecords,
                claims,
                mock(InvoicePaymentCodes.class),
                resolver,
                paperwork,
                new BorrowerLoans(lendingLoans, stations));
        keeper = mock(StationSession.class);
        when(keeper.stationId()).thenReturn(STATION);
        when(invoicing.invoicing(STATION)).thenReturn(Optional.of(new LendingInvoicing(STATION, 4, 6, 9)));
        when(invoicing.view(any()))
                .thenReturn(new InvoicingView(
                        new InvoicingSetting(4, "Giro", 6, "Giro", 9, "Vermietung", "Förderverein", false, true),
                        List.of(),
                        List.of()));
        when(charges.find(anyInt())).thenReturn(List.of(new LoanCharge("Zelt", BigDecimal.ONE, null, 5000, 0)));
        when(lendingLoans.billingAddress(anyInt())).thenReturn(Optional.of("Erika Gast\nWeg 1"));
        when(invoices.findByRequest(anyInt())).thenReturn(List.of());
    }

    /**
     * A guest's loan is invoiced to the billing address and mail, with the loan's period as purpose and a rental mark,
     * issued today and due two weeks later.
     */
    @Test
    void aGuestsLoanIsInvoicedToTheBillingAddress() {
        var loan = loan(BorrowerKind.GUEST, LendingStatus.APPROVED);
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan));
        var document = mock(FinanceDocument.class);
        when(document.id()).thenReturn(70);
        when(document.invoiceId()).thenReturn(80);
        when(document.reference()).thenReturn("RE-2030-0001");
        when(documents.issueVouchedInvoice(eq(keeper), any(FinanceInvoiceIssue.class), any(InvoiceIssueExtras.class)))
                .thenReturn(document);
        when(resolver.forLoan(eq(STATION), anySet(), any(), any()))
                .thenReturn(new ResolvedValues(Map.of("loan.borrowerName", "Erika Gast"), List.of(), List.of()));

        service.issue(keeper, service.requireOwnedLoan(STATION, 9));

        var issue = ArgumentCaptor.forClass(FinanceInvoiceIssue.class);
        var extras = ArgumentCaptor.forClass(InvoiceIssueExtras.class);
        verify(documents).issueVouchedInvoice(eq(keeper), issue.capture(), extras.capture());
        assertEquals(4, issue.getValue().accountId());
        assertEquals(6, issue.getValue().fundId());
        assertEquals(9, issue.getValue().categoryId());
        assertEquals("Erika Gast", issue.getValue().recipient().name());
        assertEquals("Erika Gast\nWeg 1", issue.getValue().recipient().address());
        assertEquals("erika@example.test", issue.getValue().recipient().email());
        assertEquals("Miete 12.06.2030 bis 14.06.2030", issue.getValue().purpose());
        assertEquals(1, issue.getValue().positions().size());
        var issuedOn = Objects.requireNonNull(issue.getValue().issuedOn());
        assertTrue(Math.abs(ChronoUnit.DAYS.between(LocalDate.now(ZoneOffset.UTC), issuedOn)) <= 1);
        assertEquals(
                issuedOn.plusDays(LoanInvoiceService.PAYMENT_DAYS),
                issue.getValue().dueDate());
        assertEquals(14, LoanInvoiceService.PAYMENT_DAYS);
        assertEquals(LoanInvoiceService.FEATURE, extras.getValue().link().feature());
        assertEquals("Vermietung", extras.getValue().link().label());
        assertEquals(
                Optional.of("Erika Gast"),
                extras.getValue().placeholders().value("loan.borrowerName", DocumentLanguage.DE));
        assertEquals(Optional.empty(), extras.getValue().placeholders().value("member.fullName", DocumentLanguage.DE));
        verify(invoices).add(9, 70, 80, "RE-2030-0001");
    }

    /** A member's loan goes to the member's record, without an address of its own. */
    @Test
    void aMembersLoanIsInvoicedToTheMember() {
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan(BorrowerKind.MEMBER, LendingStatus.LENT)));
        var document = mock(FinanceDocument.class);
        when(document.invoiceId()).thenReturn(80);
        when(document.reference()).thenReturn("RE-2030-0002");
        when(documents.issueVouchedInvoice(any(), any(FinanceInvoiceIssue.class), any(InvoiceIssueExtras.class)))
                .thenReturn(document);

        service.issue(keeper, service.requireOwnedLoan(STATION, 9));

        var issue = ArgumentCaptor.forClass(FinanceInvoiceIssue.class);
        verify(documents).issueVouchedInvoice(any(), issue.capture(), any(InvoiceIssueExtras.class));
        assertEquals(11, issue.getValue().recipient().memberId());
        assertNull(issue.getValue().recipient().address());
        assertEquals("Ausleihe 12.06.2030 bis 14.06.2030", issue.getValue().purpose());
    }

    /** What keeps an invoice back is refused: no approval, no setting, no charges, no address, one issued already. */
    @Test
    void whatIsMissingIsRefused() {
        when(lendingLoans.findRequestById(9))
                .thenReturn(Optional.of(loan(BorrowerKind.GUEST, LendingStatus.REQUESTED)));
        refused(
                FederationRefusal.LENDING_INVOICE_NOT_YET,
                () -> service.issue(keeper, service.requireOwnedLoan(STATION, 9)));

        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan(BorrowerKind.GUEST, LendingStatus.APPROVED)));
        when(invoicing.invoicing(STATION)).thenReturn(Optional.empty());
        refused(
                FederationRefusal.LENDING_INVOICING_NOT_SET_UP,
                () -> service.issue(keeper, service.requireOwnedLoan(STATION, 9)));

        when(invoicing.invoicing(STATION)).thenReturn(Optional.of(new LendingInvoicing(STATION, 4, 6, 9)));
        when(charges.find(9)).thenReturn(List.of());
        refused(
                FederationRefusal.LENDING_INVOICE_WITHOUT_CHARGES,
                () -> service.issue(keeper, service.requireOwnedLoan(STATION, 9)));

        when(charges.find(9)).thenReturn(List.of(new LoanCharge("Zelt", BigDecimal.ONE, null, 5000, 0)));
        when(lendingLoans.billingAddress(9)).thenReturn(Optional.empty());
        refused(
                FederationRefusal.LENDING_INVOICE_WITHOUT_ADDRESS,
                () -> service.issue(keeper, service.requireOwnedLoan(STATION, 9)));

        issued(false);
        refused(
                FederationRefusal.LENDING_INVOICE_ISSUED,
                () -> service.issue(keeper, service.requireOwnedLoan(STATION, 9)));
        verify(documents, never())
                .issueVouchedInvoice(any(), any(FinanceInvoiceIssue.class), any(InvoiceIssueExtras.class));
    }

    /** A cancelled invoice is no current one, so the loan can be invoiced again and its charges change again. */
    @Test
    void aCancelledInvoiceIsReplacedByIssuingAgain() {
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan(BorrowerKind.GUEST, LendingStatus.APPROVED)));
        issued(true);

        var view = service.view(keeper, service.requireOwnedLoan(STATION, 9));

        assertNull(view.invoice());
        assertEquals(List.of(new EarlierInvoice("RE-2030-0001", false)), view.earlier());
        assertTrue(view.canIssue());
        assertFalse(service.invoiced(STATION, 9));
    }

    /** The current invoice shows its state from the finances, and every lending manager may mail it. */
    @Test
    void theViewReadsThePaidStateFromTheFinances() {
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan(BorrowerKind.GUEST, LendingStatus.LENT)));
        issued(false);

        var view = service.view(keeper, service.requireOwnedLoan(STATION, 9));
        assertEquals("RE-2030-0001", view.invoice().reference());
        assertEquals(2000, view.invoice().state().openCents());
        assertTrue(view.canSend());
        assertFalse(view.canIssue());

        when(invoicing.view(any()))
                .thenReturn(new InvoicingView(
                        new InvoicingSetting(4, null, 6, null, 9, null, "Förderverein", false, false),
                        List.of(),
                        List.of()));
        var withoutBooks = service.view(keeper, service.requireOwnedLoan(STATION, 9));
        assertTrue(withoutBooks.canSend(), "every lending manager mails the invoice, whether they keep books or not");
        assertEquals(List.of(), withoutBooks.missing());
        var borrower = service.forBorrower(loan(BorrowerKind.GUEST, LendingStatus.LENT))
                .orElseThrow();
        assertEquals(2000, borrower.openCents());
        assertTrue(borrower.payable());
    }

    /** A lending manager mails the current invoice and opens its PDF, whether they keep the books or not. */
    @Test
    void aLendingManagerSendsAndOpensTheCurrentInvoice() {
        var loan = loan(BorrowerKind.GUEST, LendingStatus.LENT);
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan));
        issued(false);
        var document = documentRecords.findById(STATION, 70).orElseThrow();
        when(document.fileName()).thenReturn("Rechnung RE-2030-0001.pdf");
        when(documents.file(document)).thenReturn(new byte[] {1, 2});

        service.send(keeper, service.requireOwnedLoan(STATION, 9));
        var current = service.fileForLender(STATION, loan, null);
        var byNumber = service.fileForLender(STATION, loan, "RE-2030-0001");

        verify(documents).sendVouched(keeper, document, null);
        assertEquals("Rechnung RE-2030-0001.pdf", current.fileName());
        assertArrayEquals(new byte[] {1, 2}, byNumber.content());
        refused(FederationRefusal.LENDING_INVOICE_NONE, () -> service.fileForLender(STATION, loan, "RE-1999-0001"));
    }

    /** An invoice the finances deleted after its retention keeps the loan invoiced and is shown without a state. */
    @Test
    void anInvoiceDeletedAfterItsRetentionKeepsTheLoanInvoiced() {
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(loan(BorrowerKind.GUEST, LendingStatus.RETURNED)));
        when(invoices.findByRequest(9))
                .thenReturn(List.of(new LoanInvoice(1, 9, null, null, "RE-2030-0001", Instant.EPOCH)));

        var view = service.view(keeper, service.requireOwnedLoan(STATION, 9));

        assertTrue(service.invoiced(STATION, 9));
        assertEquals("RE-2030-0001", view.invoice().reference());
        assertNull(view.invoice().state());
        assertFalse(view.canIssue());
        assertFalse(view.canSend());
        refused(
                FederationRefusal.LENDING_INVOICE_ISSUED,
                () -> service.issue(keeper, service.requireOwnedLoan(STATION, 9)));
    }

    /** A loan of another station is not there, and a loan between stations is never invoiced. */
    @Test
    void onlyTheStationsOwnLoansToBorrowersAreInvoiced() {
        var foreign = new LendingRequest(
                9,
                null,
                UUID.randomUUID(),
                LendingStatus.APPROVED,
                FROM,
                TO,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.GUEST,
                null,
                5,
                "Erika Gast",
                null);
        when(lendingLoans.findRequestById(9)).thenReturn(Optional.of(foreign));
        refused(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS, () -> service.requireOwnedLoan(STATION, 9));

        when(lendingLoans.findRequestById(9))
                .thenReturn(Optional.of(loan(BorrowerKind.STATION, LendingStatus.APPROVED)));
        refused(FederationRefusal.LENDING_CHARGES_ONLY_FOR_BORROWERS, () -> service.requireOwnedLoan(STATION, 9));
    }

    private void issued(boolean cancelled) {
        when(invoices.findByRequest(9))
                .thenReturn(List.of(new LoanInvoice(1, 9, 70, 80, "RE-2030-0001", Instant.EPOCH)));
        when(claims.stateOfInvoice(STATION, 80))
                .thenReturn(Optional.of(new InvoiceClaimState(80, 5000, 3000, 2000, ClaimState.OPEN, cancelled)));
        when(documentRecords.findById(STATION, 70)).thenReturn(Optional.of(mock(FinanceDocument.class)));
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    private static LendingRequest loan(BorrowerKind kind, LendingStatus status) {
        return new LendingRequest(
                9,
                null,
                OWN,
                status,
                FROM,
                TO,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                kind,
                kind == BorrowerKind.MEMBER ? 11 : null,
                kind == BorrowerKind.GUEST ? 5 : null,
                "Erika Gast",
                null);
    }
}
