/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingAction;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.DocumentBooking;
import dev.chojo.ember.feature.finance.entity.DuesEntryAction;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentRecipient;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.FinanceOwnInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceAction;
import dev.chojo.ember.feature.finance.entity.InvoiceClaimState;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureLink;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureMark;
import dev.chojo.ember.feature.finance.entity.InvoiceIssueExtras;
import dev.chojo.ember.feature.finance.entity.InvoiceOrigin;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.IssuedDocument;
import dev.chojo.ember.feature.finance.entity.PartnerBilling;
import dev.chojo.ember.feature.finance.entity.PartnerSignUp;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpPayment;
import dev.chojo.ember.feature.finance.entity.PartnerSignUpState;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceFeatureLinkRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerBillingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceCollectiveReceiptIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceDuesInvoiceIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceInvoiceIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceReceiptDonor;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceReceiptIssue;
import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.GeneratorTestBase;
import dev.chojo.ember.feature.generator.service.TemplatePurpose;
import dev.chojo.ember.feature.generator.service.TemplateRequestBuilder;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.mail.service.MailTemplateRenderer;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.positions;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Invoices and donation receipts: numbered per holder, kind and year, drawn from finance templates, filed as
 * outgoing invoices or as receipts that keep their donations as they are, dues invoices settled by paying the
 * dues on their page or from a bank statement, mailed with a log, listed in the year report, and finance templates
 * kept away from members.
 */
class FinanceDocumentServiceTest extends GeneratorTestBase {
    private static final String DONOR_ADDRESS = "Musterweg 2\n12345 Musterstadt";
    private static final String YOUTH_VAT_NOTE = "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.";
    private static final LocalDate ISSUED = LocalDate.of(2026, 10, 1);
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Europe/Berlin"));
    private static final LocalDate DONATED = TODAY.minusDays(10);
    private static final String STATEMENT_COLUMNS =
            "{\"dateColumn\":\"Tag\",\"amountColumn\":\"Betrag\",\"purposeColumn\":\"Zweck\",\"nameColumn\":\"Name\","
                    + "\"ibanColumn\":\"IBAN\"}";
    private static final EmailService mail = mock(EmailService.class);
    private static Wiring wiring;
    private static FinanceDocumentService documents;
    private static FinanceDocumentGuards documentGuards;
    private static FinanceDuesService duesService;
    private static FinanceDuesGuards duesGuards;
    private static FinanceBookingService bookingService;
    private static FinanceInvoicePaymentService payments;
    private static FinanceSetupService setup;
    private static FinanceAccessService access;
    private static FinanceYearReportService reports;
    private static FinanceStatementService statements;
    private static FinanceInvoiceService invoiceService;
    private static FinanceCategoryService categoryService;
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();

    private static StationMember keeper;
    private static StationMember donor;
    private static StationMember other;
    private static FinanceAccount giro;
    private static FinanceAccount plain;
    private static FinanceCategory fees;
    private static FinanceCategory donations;
    private static int invoiceTemplate;
    private static int receiptTemplate;
    private static int collectiveTemplate;

    @BeforeAll
    static void setup() {
        wiring = wire(stationRepo.create("Finance Document Station"));
        int stationId = wiring.station().id();
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var duesRepo = new FinanceDuesRepository();
        var holders = new FinanceHolderRepository();
        var addressBook = new FinanceAddressBookRepository();
        access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        var bus = new DomainEventBus(Set.of());
        bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        duesService = new FinanceDuesService(
                duesRepo,
                invoiceRepo,
                access,
                accounts,
                holders,
                categoryRepo,
                bookingService,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                bus);
        duesGuards = new FinanceDuesGuards(duesService, new FinanceDuesRepository());
        payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                wiring.documents(),
                new PaidStamp(),
                stationRepo,
                new FinanceReimbursementRepository(),
                bus,
                claimService(bookingService));
        var texts = mock(MailTemplateRenderer.class);
        when(texts.body(anyString(), anyString())).thenReturn("Rechnung");
        when(mail.canStationSend(anyInt())).thenReturn(true);
        documents = new FinanceDocumentService(
                new FinanceDocumentRepository(),
                access,
                accounts,
                bookings,
                holders,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                addressBook,
                payees,
                stationMemberRepo,
                accountRepo,
                wiring.templates(),
                wiring.generator(),
                wiring.documents(),
                memberDocumentRepo,
                mail,
                texts,
                stationRepo,
                claimService(bookingService),
                new GuardianPolicy(stationMemberRepo),
                new FinanceInvoiceFeatureLinkRepository());
        documentGuards = new FinanceDocumentGuards(documents, new FinanceDocumentRepository(), stationMemberRepo);
        setup = new FinanceSetupService(
                holders, accounts, bookings, restrictionService, mock(FinanceReceiptTemplates.class), financeChanges());
        var statementRepo = new FinanceStatementRepository();
        var reimbursementRepo = new FinanceReimbursementRepository();
        invoiceService = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                wiring.documents(),
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(
                        invoiceRepo, accounts, categoryRepo, wiring.documents(), new InvoiceFileReader(), addressBook),
                reimbursementRepo,
                new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService),
                bus,
                financeChanges(),
                new FinanceBookingRepository());
        statements = new FinanceStatementService(
                statementRepo,
                bookings,
                bookingService,
                new StatementSuggestions(statementRepo, addressBook, payees, categoryRepo),
                partnerClaims(bookingService),
                financeChanges(),
                new FinanceClaimRepository(),
                claimPayments(invoiceService, payments, duesService, partnerClaims(bookingService)));
        reports = new FinanceYearReportService(
                bookingService,
                new FinanceYearService(
                        new FinanceYearRepository(),
                        bookings,
                        accounts,
                        bookingService,
                        categoryRepo,
                        access,
                        stationRepo,
                        memberNameResolver),
                bookings,
                categoryRepo,
                new FinanceBudgetRepository(),
                holders,
                invoiceRepo,
                payments,
                new FinanceReimbursementRepository(),
                new FinanceDocumentRepository(),
                documents,
                stationRepo,
                newStationLogoService(),
                new Api(),
                new FinanceChangeRepository());
        categoryService = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                invoiceRepo,
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        var categories = categoryService;
        keeper = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-keeper@test.com", "Karla", "Keeper").id());
        donor = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-donor@test.com", "Dora", "Donor").id());
        other = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-other@test.com", "Otto", "Other").id());
        var association = setup.createHolder(
                stationId,
                new HolderDraft(
                        "Förderverein",
                        "Wachstraße 1",
                        "12/345/67890",
                        "Finanzamt Musterstadt",
                        ExemptionKind.EXEMPTION_NOTICE,
                        TODAY.minusYears(1),
                        2018,
                        2020,
                        "Förderung des Feuerschutzes",
                        "Karla Keeper",
                        null,
                        true),
                SYSTEM_ACTOR);
        var youth = setup.createHolder(
                stationId,
                new HolderDraft(
                        "Jugend", "Wachstraße 1", null, null, null, null, null, null, null, null, YOUTH_VAT_NOTE),
                SYSTEM_ACTOR);
        giro = setup.createAccount(
                        stationId,
                        new AccountDraft(
                                association.id(),
                                "Girokonto",
                                AccountKind.BANK,
                                "DE89370400440532013000",
                                null,
                                null,
                                false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        plain = setup.createAccount(
                        stationId,
                        new AccountDraft(youth.id(), "Jugendkasse", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        fees = categories.create(stationId, new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        donations = categories.create(stationId, new CategoryDraft(null, "Spenden", CategoryDirection.INCOME, true));
        invoiceTemplate = template(
                "Rechnung",
                TemplateFinanceKind.INVOICE,
                "Rechnung {{finance.number}} über {{finance.amount}} an {{finance.recipientName}}");
        receiptTemplate = template(
                "Zuwendungsbestätigung",
                TemplateFinanceKind.DONATION_RECEIPT,
                "Bestätigung {{finance.number}}: {{finance.amountInWords}} am {{finance.donationDate}}");
        collectiveTemplate = template(
                "Sammelbestätigung",
                TemplateFinanceKind.COLLECTIVE_RECEIPT,
                "Sammelbestätigung {{finance.number}} {{finance.amount}}");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(wiring.station().id());
    }

    /**
     * A feature issuing an invoice through finance adds its own values to the template, which prints them where the
     * invoice leaves a key without one (here a member's name, which a finance document reads from nobody), and marks
     * the invoice: the list of outgoing invoices shows the mark to whoever
     * reads the invoice, with the link the feature gives, and without a link where no feature answers for it.
     */
    @Test
    void anotherFeatureAddsValuesAndItsMarkToAnInvoice() {
        int stationId = wiring.station().id();
        PlaceholderContributor guest =
                (key, language) -> key.equals("member.fullName") ? Optional.of("Gustav Gast") : Optional.empty();
        var rental = new InvoiceFeatureLink("lending", "Vermietung");
        var issued = drawnFrom(
                TemplateFinanceKind.INVOICE,
                "Mietrechnung",
                "Rechnung {{finance.number}} an {{member.fullName}}",
                () -> {
                    assertRefused(
                            FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE,
                            () -> documents.issueInvoice(session(keeper), invoice(2500)));
                    return documents.issueInvoice(
                            session(keeper), invoice(2500), new InvoiceIssueExtras(guest, rental));
                });
        assertTrue(wiring.textOf(issued.documentId()).contains("Gustav Gast"));
        var orphan = documents.issueInvoice(
                session(keeper),
                invoice(700),
                new InvoiceIssueExtras(PlaceholderContributor.NONE, new InvoiceFeatureLink("gone", "Alt")));
        var plainInvoice = documents.issueInvoice(session(keeper), invoice(800));
        var unlinked = documents.issueInvoice(
                session(keeper), invoice(900), new InvoiceIssueExtras(PlaceholderContributor.NONE, rental));

        var linkRepo = new FinanceInvoiceFeatureLinkRepository();
        assertEquals(rental, linkRepo.outgoingOf(stationId).get(issued.invoiceId()));
        assertFalse(linkRepo.outgoingOf(stationId).containsKey(plainInvoice.invoiceId()));
        InvoiceFeatureLinks lending = new InvoiceFeatureLinks() {
            @Override
            public String feature() {
                return "lending";
            }

            @Override
            public Map<Integer, String> links(StationSession session, Collection<Integer> invoiceIds) {
                return invoiceIds.stream()
                        .filter(id -> id != unlinked.invoiceId())
                        .collect(Collectors.toMap(id -> id, id -> "/lending/requests/" + id));
            }
        };
        var marks = new FinanceInvoiceFeatureMarks(linkRepo, invoiceService, Set.of(lending));

        var seen = marks.marks(session(keeper)).stream()
                .collect(Collectors.toMap(InvoiceFeatureMark::invoiceId, mark -> mark));
        assertEquals(
                new InvoiceFeatureMark(
                        issued.invoiceId(), "lending", "Vermietung", "/lending/requests/" + issued.invoiceId()),
                seen.get(issued.invoiceId()));
        assertEquals(new InvoiceFeatureMark(orphan.invoiceId(), "gone", "Alt", null), seen.get(orphan.invoiceId()));
        assertEquals(
                new InvoiceFeatureMark(unlinked.invoiceId(), "lending", "Vermietung", null),
                seen.get(unlinked.invoiceId()));
        assertFalse(seen.containsKey(plainInvoice.invoiceId()));
        assertTrue(marks.marks(session(other)).isEmpty());
    }

    /**
     * The feature that issued an invoice reads where it stands without keeping the books: open with its open rest,
     * partly paid, settled, and cancelled; an invoice of another station or an incoming one reads as nothing. The
     * payment code for what is open carries the holder and the account's IBAN, the open rest, and the invoice number
     * where the claim has no reference of its own; a settled or cancelled invoice draws none, and neither does an
     * account without an IBAN. A claim the station owes, or one whose account another station holds, draws no code
     * either.
     */
    @Test
    void theIssuingFeatureReadsWhereItsInvoiceStands() {
        int stationId = wiring.station().id();
        var claims = claimService(bookingService);
        var issued = documents.issueInvoice(session(keeper), invoice(5000));
        int invoiceId = issued.invoiceId();

        assertEquals(
                new InvoiceClaimState(invoiceId, 5000, 0, 5000, ClaimState.OPEN, false),
                claims.stateOfInvoice(stationId, invoiceId).orElseThrow());
        assertTrue(claims.stateOfInvoice(stationId + 1, invoiceId).isEmpty());
        assertTrue(claims.ofOutgoingInvoice(stationId + 1, invoiceId).isEmpty());

        payments.pay(session(keeper), invoiceView(invoiceId), ISSUED, 2000L, null);
        assertEquals(
                new InvoiceClaimState(invoiceId, 5000, 2000, 3000, ClaimState.OPEN, false),
                claims.stateOfInvoice(stationId, invoiceId).orElseThrow());

        var codes = mock(PaymentCodeService.class);
        when(codes.png(any())).thenReturn(new byte[] {1});
        var drawn = new InvoicePaymentCodes(
                access,
                new FinanceAddressBookRepository(),
                codes,
                financeBankReads(),
                new FinanceReimbursementRepository(),
                new FinanceAccountRepository(),
                new FinanceHolderRepository());
        var claim = claims.ofOutgoingInvoice(stationId, invoiceId).orElseThrow();
        assertEquals(1, drawn.codeForReceivable(claim).length);
        verify(codes)
                .png(new PaymentOrder("Förderverein", new Iban(giro.iban()), giro.bic(), 3000L, issued.reference()));
        assertTrue(invoicePaymentCodes().codeForReceivable(claim).length > 100);
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> drawn.codeForReceivable(copyOf(claim, ClaimDirection.PAYABLE, claim.stationId())));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> drawn.codeForReceivable(copyOf(claim, claim.direction(), claim.stationId() + 1)));

        var noIban = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(plain.id(), fees.id(), recipient(), charge(900), "x", ISSUED, null, null));
        assertRefused(
                FinanceRefusal.PAYEE_WITHOUT_IBAN,
                () -> drawn.codeForReceivable(
                        claims.ofOutgoingInvoice(stationId, noIban.invoiceId()).orElseThrow()));

        payments.pay(session(keeper), invoiceView(invoiceId), ISSUED, 3000L, null);
        var settled = claims.stateOfInvoice(stationId, invoiceId).orElseThrow();
        assertEquals(ClaimState.SETTLED, settled.state());
        assertEquals(0, settled.openCents());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> drawn.codeForReceivable(
                        claims.ofOutgoingInvoice(stationId, invoiceId).orElseThrow()));

        var dropped = documents.issueInvoice(session(keeper), invoice(1200));
        invoiceService.setCancelled(financeActor(session(keeper)), invoiceView(dropped.invoiceId()), true);
        assertTrue(claims.stateOfInvoice(stationId, dropped.invoiceId())
                .orElseThrow()
                .cancelled());
        assertTrue(claims.ofOutgoingInvoice(stationId, dropped.invoiceId()).isEmpty());
    }

    /** Invoices count up per holder and year and stay open on their account until paid. */
    @Test
    void invoicesAreNumberedAndStayOpen() {
        var first = documents.issueInvoice(session(keeper), invoice(4590));
        var second = documents.issueInvoice(session(keeper), invoice(1000));

        assertTrue(first.reference().startsWith("RE-2026-"));
        assertEquals(first.number() + 1, second.number());
        var invoice = invoiceRepo.findById(first.invoiceId()).orElseThrow();
        assertEquals(InvoiceStatus.OPEN, invoice.status());
        assertEquals(first.reference(), invoice.invoiceNumber());
        assertEquals(4590L, invoice.amountCents());
        assertTrue(wiring.textOf(first.documentId()).contains("45,90"));
        assertTrue(wiring.textOf(first.documentId()).contains("Dora Donor"));
        assertEquals("doc-donor@test.com", first.recipientEmail());
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> documentGuards.requireDocument(session(other), first.id()));
        assertTrue(documents.documentsOn(giro).stream().anyMatch(found -> found.id() == first.id()));
        assertEquals(first.id(), documents.requireOn(giro, first.id()).id());
        assertRefused(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, () -> documents.requireOn(plain, first.id()));
    }

    /**
     * An invoice charges its positions: they are kept with the issued document in their order, its amount and its open
     * invoice's amount are the gross of the positions with the VAT of each rate, the outgoing invoice records the VAT,
     * and paying it books the gross.
     */
    @Test
    void anInvoiceChargesItsPositions() {
        var positions = List.of(
                new InvoicePositionDraft("Saalmiete", new BigDecimal("2.5"), "Tag", 4000, 19),
                new InvoicePositionDraft("Getränke", BigDecimal.ONE, null, 1070, 7),
                new InvoicePositionDraft("Spende Kaffeekasse", BigDecimal.ONE, null, 500, 0));
        var issued = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(giro.id(), fees.id(), recipient(), positions, "Feier", ISSUED, null, null));

        long gross = 10000 + 1900 + 1070 + 75 + 500;
        assertEquals(gross, issued.amountCents());
        var kept = new FinanceDocumentRepository().positionsOf(issued.id());
        assertEquals(
                List.of("Saalmiete", "Getränke", "Spende Kaffeekasse"),
                kept.stream().map(FinanceInvoicePosition::text).toList());
        assertEquals(0, new BigDecimal("2.5").compareTo(kept.getFirst().quantity()));
        assertEquals("Tag", kept.getFirst().unit());
        assertEquals(kept, invoiceService.positions(invoiceView(issued.invoiceId())));
        var invoice = invoiceRepo.findById(issued.invoiceId()).orElseThrow();
        assertEquals(gross, invoice.amountCents());
        assertEquals(1975L, invoice.vatCents());
        assertNull(invoice.vatRatePermille());
        assertTrue(wiring.textOf(issued.documentId()).contains("135,45"));

        var booking = payments.pay(session(keeper), invoiceView(issued.invoiceId()), ISSUED, null, null);
        assertEquals(gross, booking.amountCents());
    }

    /** Positions the invoice rules refuse leave no invoice and no number behind. */
    @Test
    void refusedPositionsIssueNothing() {
        int before = documents.documentsOn(giro).size();
        assertRefused(
                FinanceRefusal.INVOICE_POSITIONS_MISSING,
                () -> documents.issueInvoice(
                        session(keeper),
                        new FinanceInvoiceIssue(
                                giro.id(), fees.id(), recipient(), List.of(), "x", ISSUED, null, null)));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_VAT_RATE,
                () -> documents.issueInvoice(
                        session(keeper),
                        new FinanceInvoiceIssue(
                                giro.id(),
                                fees.id(),
                                recipient(),
                                List.of(new InvoicePositionDraft("Saal", BigDecimal.ONE, null, 100, 16)),
                                "x",
                                ISSUED,
                                null,
                                null)));
        assertEquals(before, documents.documentsOn(giro).size());
    }

    /**
     * Every document is drawn from the station's one template in use of its kind, picked by nobody: with it archived,
     * issuing that kind is refused with the kind's own refusal, and a replacement takes over once in use.
     */
    @Test
    void eachKindIsDrawnFromTheStationsTemplate() {
        var owner = wiring.owner();
        var gift = book(giro, 700, donations);
        try {
            wiring.templates().setArchived(owner, invoiceTemplate, true, 1, true);
            wiring.templates().setArchived(owner, receiptTemplate, true, 1, true);
            wiring.templates().setArchived(owner, collectiveTemplate, true, 1, true);

            assertRefused(
                    FinanceRefusal.INVOICE_TEMPLATE_MISSING,
                    () -> documents.issueInvoice(session(keeper), invoice(100)));
            assertRefused(
                    FinanceRefusal.DONATION_RECEIPT_TEMPLATE_MISSING,
                    () -> documents.issueDonationReceipt(session(keeper), gift, receipt()));
            assertRefused(
                    FinanceRefusal.COLLECTIVE_RECEIPT_TEMPLATE_MISSING,
                    () -> documents.issueCollectiveReceipt(
                            session(keeper),
                            new FinanceCollectiveReceiptIssue(
                                    giro.holderId(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null)));

            int replacement = template("Rechnung neu", TemplateFinanceKind.INVOICE, "Neue Rechnung {{finance.number}}");
            var issued = documents.issueInvoice(session(keeper), invoice(300));
            assertTrue(wiring.textOf(issued.documentId()).contains("Neue Rechnung"));
            assertRefused(FinanceRefusal.FINANCE_TEMPLATE_KIND_TAKEN, () -> wiring.templates()
                    .setArchived(owner, invoiceTemplate, false, 1, true));
            wiring.templates().setArchived(owner, replacement, true, 1, true);
        } finally {
            wiring.templates().setArchived(owner, invoiceTemplate, false, 1, true);
            wiring.templates().setArchived(owner, receiptTemplate, false, 1, true);
            wiring.templates().setArchived(owner, collectiveTemplate, false, 1, true);
        }
        assertTrue(wiring.textOf(
                        documents.issueInvoice(session(keeper), invoice(400)).documentId())
                .contains("Rechnung"));
        assertEquals(
                700,
                documents.issueDonationReceipt(session(keeper), gift, receipt()).amountCents());
    }

    /**
     * An issued invoice still open after its due day notifies its bookkeepers once, as money to ask after. An invoice
     * for dues only bills the dues, which have their own reminder: it is never notified, and the dues count once among
     * the member's open amounts.
     */
    @Test
    void anOverdueIssuedInvoiceIsNotifiedAndADuesInvoiceIsNot() {
        var claims = new FinanceClaimRepository();
        var dueOn = LocalDate.now(ZoneOffset.UTC).minusDays(2);
        var issuedOn = dueOn.minusDays(5);
        var issued = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(
                        giro.id(), fees.id(), recipient(), charge(1200), "Saalmiete", issuedOn, dueOn, null));
        int owedBefore = claims.countOwedBy(wiring.station().id(), List.of(donor.id()));
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(fees.id(), "Beitrag überfällig", dueOn.getYear(), 2400L, dueOn, List.of()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var billed = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(issuedOn, null, null, null));
        assertEquals(owedBefore + 1, claims.countOwedBy(wiring.station().id(), List.of(donor.id())));

        var notifier = mock(Notifier.class);
        new FinanceDueNotices(
                        claims,
                        new ReimbursementHandlers(
                                new FinanceAccountRepository(), new FinanceFundRepository(), restrictionService),
                        stationRepo,
                        notifier,
                        new ModuleAvailability(stationRepo, clusterRepo))
                .sweep(Instant.now());

        verify(notifier)
                .notify(
                        any(),
                        eq(NotificationType.FINANCE_INVOICE_DUE),
                        argThat(data -> linksTo(data, issued.invoiceId())
                                && data.params() instanceof NotificationParams.InvoiceDue due
                                && !due.incoming()),
                        eq(Delivery.EVERY_TIME));
        verify(notifier, never()).notify(any(), any(), argThat(data -> linksTo(data, billed.invoiceId())), any());
    }

    private static boolean linksTo(NotificationData data, int invoiceId) {
        return data.link() != null
                && Integer.valueOf(invoiceId).equals(data.link().routeParams().get("id"));
    }

    /** An invoice for dues is settled by paying the dues, and opened again when that payment is undone. */
    @Test
    void aDuesInvoiceFollowsItsDues() {
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2026", 2026, 6000L, ISSUED, List.of()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();

        var issued = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));

        assertTrue(documents.documents(session(keeper)).stream().noneMatch(found -> found.id() == issued.id()));
        assertEquals(
                issued.id(),
                documentGuards.requireDocument(session(keeper), issued.id()).id());
        var position = new FinanceDocumentRepository().positionsOf(issued.id());
        assertEquals(1, position.size());
        assertEquals("Beitrag 2026", position.getFirst().text());
        assertEquals(0, BigDecimal.ONE.compareTo(position.getFirst().quantity()));
        assertEquals(6000L, position.getFirst().unitPriceCents());
        assertEquals(0, position.getFirst().vatRate());
        assertEquals(6000L, issued.amountCents());
        assertRefused(
                FinanceRefusal.DUES_INVOICE_EXISTS,
                () -> documents.issueDuesInvoice(
                        session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null)));
        var view = invoiceView(issued.invoiceId());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE, () -> payments.pay(session(keeper), view, ISSUED, null, null));
        var booking = duesService.pay(
                session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), ISSUED, null, null);
        assertEquals(
                InvoiceStatus.PAID,
                invoiceRepo.findById(issued.invoiceId()).orElseThrow().status());

        duesService.undoPayment(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), booking.id());
        assertEquals(
                InvoiceStatus.OPEN,
                invoiceRepo.findById(issued.invoiceId()).orElseThrow().status());
    }

    /**
     * Billed dues offer neither a new amount, a second invoice nor removal; once the invoice is cancelled they take a
     * new amount and invoice again, but stay, since an invoice was issued for them.
     */
    @Test
    void billedDuesOfferWhatTheirInvoiceAllows() {
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2028", 2028, 6000L, ISSUED, List.of()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var issued = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));

        assertEquals(
                List.of(DuesEntryAction.PAY, DuesEntryAction.RELEASE),
                duesService.entries(session(keeper), plan).getFirst().actions());

        invoiceService.setCancelled(financeActor(session(keeper)), invoiceView(issued.invoiceId()), true);
        var onceBilled = duesService.entries(session(keeper), plan).getFirst();
        assertEquals(
                List.of(
                        DuesEntryAction.PAY,
                        DuesEntryAction.ISSUE_INVOICE,
                        DuesEntryAction.CHANGE_AMOUNT,
                        DuesEntryAction.RELEASE),
                onceBilled.actions());
        assertRefused(FinanceRefusal.DUES_INVOICE_EXISTS, () -> duesService.removeEntry(session(keeper), onceBilled));
    }

    /**
     * Invoiced dues keep their amount while the invoice stands, and paying them in full settles the invoice that bills
     * them. Once the invoice is cancelled, the amount changes and a new invoice is issued for the same dues.
     */
    @Test
    void invoicedDuesKeepTheirAmountUntilTheInvoiceIsCancelled() {
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(fees.id(), "Beitrag 2027", 2027, 6000L, ISSUED, List.of()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var issued = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));

        duesService.pay(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), ISSUED, 2000L, null);
        var partly = invoiceRepo.findById(issued.invoiceId()).orElseThrow();
        assertEquals(InvoiceStatus.OPEN, partly.status());
        assertEquals(2000L, partly.paidCents());
        assertRefused(
                FinanceRefusal.DUES_INVOICE_EXISTS,
                () -> duesService.changeAmount(
                        session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), 3000L));

        invoiceService.setCancelled(
                financeActor(session(keeper)),
                invoiceRepo.findView(partly.stationId(), partly.id()).orElseThrow(),
                true);
        duesService.changeAmount(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), 3000L);
        var reissued = documents.issueDuesInvoice(
                session(keeper),
                duesGuards.requireEntry(session(keeper), entry.id()),
                new FinanceDuesInvoiceIssue(ISSUED, null, null, null));
        assertEquals(
                InvoiceStatus.CANCELLED,
                invoiceRepo.findById(issued.invoiceId()).orElseThrow().status());

        duesService.pay(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), ISSUED, null, null);
        assertEquals(
                InvoiceStatus.PAID,
                invoiceRepo.findById(reissued.invoiceId()).orElseThrow().status());
    }

    /**
     * Waiving invoiced dues cancels their invoice, and owing them again does not bring it back. Dues that were ever
     * invoiced are not removed, since the invoice keeps its number.
     */
    @Test
    void waivingInvoicedDuesCancelsTheInvoice() {
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(fees.id(), "Beitrag erlassen", 2028, 6000L, ISSUED, List.of()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var issued = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));

        duesService.waive(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), "Ehrenamt");
        assertEquals(
                InvoiceStatus.CANCELLED,
                invoiceRepo.findById(issued.invoiceId()).orElseThrow().status());
        duesService.unwaive(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()));
        assertEquals(
                InvoiceStatus.CANCELLED,
                invoiceRepo.findById(issued.invoiceId()).orElseThrow().status());

        assertRefused(
                FinanceRefusal.DUES_INVOICE_EXISTS,
                () -> duesService.removeEntry(session(keeper), duesGuards.requireEntry(session(keeper), entry.id())));
        assertRefused(FinanceRefusal.DUES_INVOICE_EXISTS, () -> duesService.delete(session(keeper), plan));
    }

    /** Invoiced dues keep the amount of their invoice: the member no longer sets them, even where the plan allows. */
    @Test
    void invoicedDuesAreNotSetByTheMember() {
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(fees.id(), "Beitrag frei", 2029, 6000L, ISSUED, List.of(), true),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var issued = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));
        var invoiced = duesGuards.requireEntry(session(keeper), entry.id());

        var own = duesService.own(session(donor)).stream()
                .filter(item -> item.entry().id() == entry.id())
                .findFirst()
                .orElseThrow();
        assertFalse(own.mayRaise());
        assertEquals(new FinanceOwnInvoice(issued.id(), issued.reference()), own.invoice());
        assertRefused(FinanceRefusal.DUES_INVOICED, () -> duesService.setOwnAmount(session(donor), invoiced, 9000L));
        var party = FinanceParty.member(donor.id());
        assertTrue(
                documents
                        .documentsOf(
                                financeAccess().reachOf(session(keeper)),
                                wiring.station().id(),
                                party)
                        .stream()
                        .anyMatch(document -> document.id() == issued.id()));
        assertTrue(documents
                .documentsOf(
                        financeAccess().reachOf(session(donor)),
                        wiring.station().id(),
                        party)
                .isEmpty());
    }

    /**
     * A statement line paying dues settles their invoice as a payment on the dues page does. The line is matched
     * with the dues, never with their invoice, which is paid at the dues only.
     */
    @Test
    void aStatementLinePayingDuesSettlesTheirInvoice() {
        var plan = duesService.create(
                session(keeper),
                plain.id(),
                new DuesPlanDraft(fees.id(), "Beitrag Auszug", 2026, 4500L, ISSUED, List.of()),
                only(donor));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var issued = documents.issueDuesInvoice(
                session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));
        String csv = "Tag;Betrag;Zweck;Name;IBAN\n02.10.2026;45,00;" + issued.reference() + ";Dora Donor;\n";

        var statement = statements.upload(
                financeActor(session(keeper)),
                access.requireReadable(session(keeper), plain.id()),
                FinanceStatementService.requestFile(
                        TestUploads.of("auszug.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))),
                null,
                STATEMENT_COLUMNS,
                false);
        var line = statement.lines().getFirst();
        assertEquals(StatementAction.SETTLE, line.suggestion().action());
        assertEquals(duesClaim(entry.id()), line.suggestion().claimId());

        var confirmed = statements.confirm(
                financeActor(session(keeper)),
                statement.statement(),
                List.of(new FinanceStatementDecision(
                        line.line().id(),
                        StatementAction.SETTLE,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        duesClaim(entry.id()))));
        assertEquals(
                StatementOutcome.SETTLED, confirmed.lines().getFirst().line().outcome());
        assertEquals(
                InvoiceStatus.PAID,
                invoiceRepo.findById(issued.invoiceId()).orElseThrow().status());
    }

    /** A donation is confirmed once, stays as it is, and the rest of a donor's year goes into a collective receipt. */
    @Test
    void donationsAreConfirmedOnce() {
        var gift = book(giro, 12050, donations);
        var fee = book(giro, 3000, fees);
        var cash = book(plain, 2000, donations);

        assertRefused(
                FinanceRefusal.BOOKING_NOT_A_DONATION,
                () -> documents.issueDonationReceipt(session(keeper), fee, receipt()));
        assertRefused(
                FinanceRefusal.DONATION_RECEIPTS_NOT_ALLOWED,
                () -> documents.issueDonationReceipt(session(keeper), cash, receipt()));
        var issued = documents.issueDonationReceipt(session(keeper), gift, receipt());

        assertTrue(issued.reference().startsWith("SP-" + TODAY.getYear() + "-"));
        assertEquals(null, issued.invoiceId());
        assertTrue(wiring.textOf(issued.documentId()).contains("einhundertzwanzig Euro und fünfzig Cent"));
        assertRefused(
                FinanceRefusal.DONATION_ALREADY_CONFIRMED,
                () -> documents.issueDonationReceipt(session(keeper), gift, receipt()));
        assertRefused(FinanceRefusal.BOOKING_CONFIRMED_BY_RECEIPT, () -> bookingService.delete(session(keeper), gift));

        book(giro, 1000, donations);
        book(giro, 2500, donations);
        var collective = documents.issueCollectiveReceipt(
                session(keeper),
                new FinanceCollectiveReceiptIssue(
                        giro.holderId(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null));

        assertEquals(FinanceDocumentKind.COLLECTIVE_RECEIPT, collective.kind());
        assertEquals(3500L, collective.amountCents());
        assertEquals(issued.number() + 1, collective.number());
        assertRefused(
                FinanceRefusal.NO_DONATIONS_TO_CONFIRM,
                () -> documents.issueCollectiveReceipt(
                        session(keeper),
                        new FinanceCollectiveReceiptIssue(
                                giro.holderId(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null)));
    }

    /**
     * The year report lists the invoices and receipts issued for the year's bookings for everybody who reads the
     * account, and their files go into the archive for a bookkeeper only, as they carry the recipient's address.
     */
    @Test
    void theYearReportListsIssuedDocuments() throws IOException {
        int stationId = wiring.station().id();
        var holder = setup.createHolder(
                stationId,
                new HolderDraft(
                        "Kameradschaft",
                        "Wachstraße 1",
                        "12/345/67891",
                        "Finanzamt Musterstadt",
                        ExemptionKind.EXEMPTION_NOTICE,
                        TODAY.minusYears(1),
                        2018,
                        2020,
                        "Förderung des Feuerschutzes",
                        "Karla Keeper",
                        YOUTH_VAT_NOTE),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        stationId,
                        new AccountDraft(holder.id(), "Spendenkonto", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(other),
                        SYSTEM_ACTOR)
                .account();
        var gift = book(account, 5000, donations);
        var receipt = documents.issueDonationReceipt(session(keeper), gift, receipt());
        var invoice = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(
                        account.id(), fees.id(), recipient(), charge(2000), "Saalmiete", ISSUED, null, null));
        payments.pay(session(keeper), invoiceView(invoice.invoiceId()), ISSUED, null, null);
        String receiptFile =
                "Belege/" + FinanceYearReportService.voucherName(gift.fileReference(1), receipt.fileName());

        var kept = entriesOf(reports.archive(
                        session(keeper),
                        access.requireReadable(session(keeper), account.id()),
                        gift.year(),
                        "Karla Keeper")
                .bytes());
        var audited = entriesOf(reports.archive(
                        session(other), access.requireReadable(session(other), account.id()), gift.year(), "Otto Other")
                .bytes());

        assertTrue(kept.containsKey(receiptFile), () -> "archive holds " + kept.keySet());
        assertEquals(2, vouchersIn(kept));
        assertEquals(0, vouchersIn(audited), () -> "archive holds " + audited.keySet());
        String csv = csvIn(audited);
        assertTrue(csv.contains(receipt.reference()), csv);
        assertTrue(csv.contains(invoice.reference()), csv);
    }

    /**
     * Issued documents are for bookkeepers: a viewer of the account and a member of an account open to every member
     * neither list, read, nor mail them. On the invoices, both see an issued invoice as its row, without its file.
     */
    @Test
    void issuedDocumentsAreForBookkeepersOnly() {
        int stationId = wiring.station().id();
        var holder = setup.createHolder(
                stationId,
                new HolderDraft(
                        "Offener Verein",
                        "Wachstraße 1",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        YOUTH_VAT_NOTE),
                SYSTEM_ACTOR);
        var open = setup.createAccount(
                        stationId,
                        new AccountDraft(holder.id(), "Offene Kasse", AccountKind.CASH, null, null, null, true),
                        only(keeper),
                        only(other),
                        SYSTEM_ACTOR)
                .account();
        var issued = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(open.id(), fees.id(), recipient(), charge(1500), "Miete", ISSUED, null, null));
        var invoiceGuards = new FinanceInvoiceGuards(invoiceService, financeAccess());

        for (var reader : List.of(other, donor)) {
            assertRefused(
                    FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                    () -> documentGuards.requireDocument(session(reader), issued.id()));
            assertRefused(
                    FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, () -> documents.send(session(reader), issued, null));
            var row = invoiceGuards.requireInvoice(session(reader), issued.invoiceId());
            assertTrue(row.fileWithheld());
            assertEquals("", row.fileName());
            assertEquals(issued.reference(), row.invoice().invoiceNumber());
            assertRefused(
                    FinanceRefusal.INVOICE_NOT_HERE,
                    () -> invoiceGuards.requireInvoiceFile(session(reader), issued.invoiceId()));
        }
        var asViewer = invoiceService
                .findReadable(financeActor(session(other)), issued.invoiceId())
                .orElseThrow();
        assertEquals(InvoiceOrigin.ISSUED, asViewer.origin());
        assertNull(asViewer.issued());
        assertFalse(asViewer.actions().contains(InvoiceAction.SEND));
        var listed = invoiceService.invoices(session(other)).stream()
                .filter(view -> view.invoice().id() == issued.invoiceId())
                .findFirst()
                .orElseThrow();
        assertNull(listed.issued());
        assertEquals(
                issued.id(),
                documentGuards.requireDocument(session(keeper), issued.id()).id());
        assertFalse(invoiceGuards
                .requireInvoice(session(keeper), issued.invoiceId())
                .fileWithheld());
    }

    /**
     * A collective receipt over two accounts is read, issued and put into the year archive only by whoever keeps
     * the books of both. Anybody else gets the same refusal as when there is nothing to confirm, the archive of the
     * account they keep lists only the receipt's number, and the account's activity leaves the receipt out.
     */
    @Test
    void aReceiptOverTwoAccountsNeedsBothBooks() throws IOException {
        int stationId = wiring.station().id();
        var half = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-half@test.com", "Hanna", "Half").id());
        var holder = setup.createHolder(
                stationId,
                new HolderDraft(
                        "Zwei Kassen",
                        "Wachstraße 1",
                        "12/345/67892",
                        "Finanzamt Musterstadt",
                        ExemptionKind.EXEMPTION_NOTICE,
                        TODAY.minusYears(1),
                        2018,
                        2020,
                        "Förderung des Feuerschutzes",
                        "Karla Keeper",
                        YOUTH_VAT_NOTE),
                SYSTEM_ACTOR);
        var first = setup.createAccount(
                        stationId,
                        new AccountDraft(holder.id(), "Erste Kasse", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var second = setup.createAccount(
                        stationId,
                        new AccountDraft(holder.id(), "Zweite Kasse", AccountKind.CASH, null, null, null, false),
                        new RestrictionAudience(
                                List.of(), List.of(), List.of(), List.of(keeper.id(), half.id()), RestrictionMode.OR),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        book(first, 1000, donations);
        var onSecond = book(second, 2000, donations);
        var request = new FinanceCollectiveReceiptIssue(
                holder.id(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null);

        assertRefused(
                FinanceRefusal.NO_DONATIONS_TO_CONFIRM, () -> documents.issueCollectiveReceipt(session(half), request));
        assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> documents.issueCollectiveReceipt(session(donor), request));
        var collective = documents.issueCollectiveReceipt(session(keeper), request);
        assertEquals(3000L, collective.amountCents());
        assertRefused(
                FinanceRefusal.NO_DONATIONS_TO_CONFIRM,
                () -> documents.issueCollectiveReceipt(session(keeper), request));
        assertFalse(new FinanceDocumentRepository().addBooking(collective.id(), onSecond.id()));

        assertTrue(documents.documents(session(half)).stream().noneMatch(found -> found.id() == collective.id()));
        assertTrue(documents.documentsOn(first).stream().noneMatch(found -> found.id() == collective.id()));
        assertTrue(documents.documentsOn(second).stream().noneMatch(found -> found.id() == collective.id()));
        assertRefused(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, () -> documents.requireOn(second, collective.id()));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> documentGuards.requireDocument(session(half), collective.id()));
        assertEquals(
                collective.id(),
                documentGuards.requireDocument(session(keeper), collective.id()).id());

        var audited = entriesOf(reports.archive(
                        session(half),
                        access.requireReadable(session(half), second.id()),
                        onSecond.year(),
                        "Hanna Half")
                .bytes());
        assertEquals(0, vouchersIn(audited), () -> "archive holds " + audited.keySet());
        assertTrue(csvIn(audited).contains(collective.reference()));
        var kept = entriesOf(reports.archive(
                        session(keeper),
                        access.requireReadable(session(keeper), second.id()),
                        onSecond.year(),
                        "Karla Keeper")
                .bytes());
        assertEquals(1, vouchersIn(kept), () -> "archive holds " + kept.keySet());
        var changes = new FinanceChangeService(
                new FinanceChangeRepository(),
                access,
                mock(FinanceInvoiceService.class),
                new FinanceInvoiceRepository(),
                new FinanceClaimRepository(),
                new FinanceReimbursementRepository(),
                mock(FinanceReimbursementService.class),
                memberNameResolver);
        assertTrue(changes.activityOf(session(half), access.requireReadable(session(half), second.id())).stream()
                .noneMatch(change -> change.subject() == ChangeSubject.DOCUMENT));
        assertTrue(changes.activityOf(session(keeper), access.requireReadable(session(keeper), second.id())).stream()
                .anyMatch(change -> change.subject() == ChangeSubject.DOCUMENT
                        && change.subjectId() == collective.id()
                        && change.action() == ChangeAction.ISSUED));
    }

    /**
     * A donation a receipt confirms stays as it is: a second receipt over it is refused, also for a booking read
     * before the first receipt was issued, and neither changing it nor undoing the dues payment it is removes it.
     */
    @Test
    void aConfirmedDonationStaysAsItIs() {
        var plan = duesService.create(
                session(keeper),
                giro.id(),
                new DuesPlanDraft(donations.id(), "Förderbeitrag", 2026, 3000L, ISSUED, List.of()),
                only(other));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var paid = duesService.pay(
                session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), ISSUED, null, null);
        var issued = documents.issueDonationReceipt(session(keeper), paid, receipt());

        var listed = documents.documents(session(keeper)).stream()
                .filter(found -> found.id() == issued.id())
                .findFirst()
                .orElseThrow();
        assertEquals(
                List.of(paid.id()),
                listed.bookings().stream().map(DocumentBooking::id).toList());
        assertEquals(giro.id(), listed.bookings().getFirst().accountId());
        assertEquals(paid.year(), listed.bookings().getFirst().year());
        var onPartner = documents.documentsOn(giro).stream()
                .filter(found -> found.id() == issued.id())
                .findFirst()
                .orElseThrow();
        assertTrue(onPartner.bookings().isEmpty());
        assertRefused(
                FinanceRefusal.DONATION_ALREADY_CONFIRMED,
                () -> documents.issueDonationReceipt(session(keeper), paid, receipt()));
        assertRefused(
                FinanceRefusal.BOOKING_CONFIRMED_BY_RECEIPT,
                () -> duesService.undoPayment(
                        session(keeper), duesGuards.requireEntry(session(keeper), entry.id()), paid.id()));
        var confirmed = duesService
                .payments(session(keeper), duesGuards.requireEntry(session(keeper), entry.id()))
                .getFirst();
        assertTrue(confirmed.confirmed());
        assertTrue(confirmed.actions().isEmpty());
    }

    /** An issued invoice keeps its number and file: it is neither changed nor removed, only cancelled for good. */
    @Test
    void issuedInvoicesStayAsIssued() {
        var issued = documents.issueInvoice(session(keeper), invoice(3300));
        var view = invoiceView(issued.invoiceId());
        var draft = new InvoiceDraft(
                InvoiceDirection.OUTGOING,
                giro.id(),
                fees.id(),
                null,
                donor.id(),
                null,
                issued.reference(),
                ISSUED,
                null,
                9999L,
                null,
                null,
                "Saalmiete");

        assertRefused(
                FinanceRefusal.INVOICE_ISSUED, () -> invoiceService.update(financeActor(session(keeper)), view, draft));
        assertRefused(FinanceRefusal.INVOICE_ISSUED, () -> invoiceService.delete(financeActor(session(keeper)), view));
        var cancelled = invoiceService.setCancelled(financeActor(session(keeper)), view, true);
        assertEquals(InvoiceStatus.CANCELLED, cancelled.invoice().status());
        assertRefused(
                FinanceRefusal.INVOICE_ISSUED,
                () -> invoiceService.setCancelled(financeActor(session(keeper)), cancelled, false));
    }

    /**
     * Dues and their invoice stay together: the invoice bills what is owed when it is issued, letting the dues go
     * cancels it, dues owed again take a new one, and a change of the plan leaves invoiced dues alone.
     */
    @Test
    void duesAndTheirInvoiceStayTogether() {
        var plan = duesService.create(
                session(keeper),
                plain.id(),
                new DuesPlanDraft(fees.id(), "Beitrag Jugend", 2026, 4000L, ISSUED, List.of()),
                new RestrictionAudience(
                        List.of(), List.of(), List.of(), List.of(donor.id(), other.id()), RestrictionMode.OR));
        var entries = duesService.entries(session(keeper), plan);
        var billed = entries.stream()
                .filter(found -> found.memberId() == donor.id())
                .findFirst()
                .orElseThrow();
        var left = entries.stream()
                .filter(found -> found.memberId() == other.id())
                .findFirst()
                .orElseThrow();

        duesService.changeAmount(session(keeper), billed, 2500L);
        var first = documents.issueDuesInvoice(
                session(keeper), billed, new FinanceDuesInvoiceIssue(ISSUED, null, null, null));
        assertEquals(2500L, first.amountCents());
        assertEquals(InvoiceOrigin.DUES, invoiceView(first.invoiceId()).origin());

        duesService.update(
                session(keeper),
                duesGuards.requirePlan(session(keeper), plan.id()),
                new DuesPlanDraft(fees.id(), "Beitrag Jugend", 2026, 4500L, ISSUED, List.of()));
        assertEquals(
                2500L, duesGuards.requireEntry(session(keeper), billed.id()).amountCents());
        assertEquals(4500L, duesGuards.requireEntry(session(keeper), left.id()).amountCents());

        duesService.waive(session(keeper), duesGuards.requireEntry(session(keeper), billed.id()), "Härtefall");
        assertEquals(
                InvoiceStatus.CANCELLED,
                invoiceRepo.findById(first.invoiceId()).orElseThrow().status());
        duesService.unwaive(session(keeper), duesGuards.requireEntry(session(keeper), billed.id()));
        assertEquals(
                InvoiceStatus.CANCELLED,
                invoiceRepo.findById(first.invoiceId()).orElseThrow().status());
        var second = documents.issueDuesInvoice(
                session(keeper),
                duesGuards.requireEntry(session(keeper), billed.id()),
                new FinanceDuesInvoiceIssue(ISSUED, null, null, null));
        assertNotEquals(first.invoiceId(), second.invoiceId());
    }

    /**
     * What an invoice needs: a recipient, every value its template uses, an address and a station that sends mail
     * to be mailed. A holder that issued documents stays, and a category of spending takes no donations.
     */
    @Test
    void documentsAreRefusedWhatTheyLack() {
        int stationId = wiring.station().id();
        drawnFrom(
                TemplateFinanceKind.INVOICE,
                "IBAN-Rechnung",
                "Zahlbar auf {{finance.iban}}",
                () -> assertRefused(
                        FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE,
                        () -> documents.issueInvoice(
                                session(keeper),
                                new FinanceInvoiceIssue(
                                        plain.id(), fees.id(), recipient(), charge(100), "x", ISSUED, null, null))));
        assertRefused(
                FinanceRefusal.FINANCE_RECIPIENT_MISSING,
                () -> documents.issueInvoice(
                        session(keeper),
                        new FinanceInvoiceIssue(giro.id(), fees.id(), null, charge(100), "x", ISSUED, null, null)));

        var nameOnly = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(
                        giro.id(),
                        fees.id(),
                        new FinanceDocumentRecipient(null, null, "Kegelclub", "", ""),
                        charge(100),
                        "Saal",
                        ISSUED,
                        null,
                        null));
        assertRefused(
                FinanceRefusal.FINANCE_MAIL_ADDRESS_MISSING, () -> documents.send(session(keeper), nameOnly, null));
        assertRefused(
                FinanceRefusal.FINANCE_MAIL_ADDRESS_MISSING,
                () -> documents.send(session(keeper), nameOnly, "kein gültiger@ Empfänger"));
        when(mail.canStationSend(anyInt())).thenReturn(false);
        try {
            assertRefused(
                    FinanceRefusal.STATION_SENDS_NO_MAIL,
                    () -> documents.send(session(keeper), nameOnly, "kegel@example.org"));
        } finally {
            when(mail.canStationSend(anyInt())).thenReturn(true);
        }

        var moving = setup.createHolder(
                stationId,
                new HolderDraft(
                        "Umzug", "Wachstraße 1", null, null, null, null, null, null, null, null, YOUTH_VAT_NOTE),
                SYSTEM_ACTOR);
        var movingAccount = setup.createAccount(
                        stationId,
                        new AccountDraft(moving.id(), "Umzugskasse", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(
                        movingAccount.id(), fees.id(), recipient(), charge(100), "x", ISSUED, null, null));
        setup.updateAccount(
                stationId,
                movingAccount.id(),
                new AccountDraft(plain.holderId(), "Umzugskasse", AccountKind.CASH, null, null, null, false),
                only(keeper),
                RestrictionAudience.empty(),
                SYSTEM_ACTOR);
        assertRefused(FinanceRefusal.HOLDER_HAS_DOCUMENTS, () -> setup.deleteHolder(moving.id(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.CATEGORY_DONATION_EXPENSE,
                () -> categoryService.create(
                        stationId, new CategoryDraft(null, "Spendenausgaben", CategoryDirection.EXPENSE, true)));
    }

    /**
     * A category of dues marked for receipts confirms membership fees, and its receipt states the kind.
     */
    @Test
    void aReceiptForDuesConfirmsAMembershipFee() {
        int stationId = wiring.station().id();
        var dues = categoryService.create(
                stationId,
                new CategoryDraft(
                        null, "Beiträge Förderung", CategoryDirection.INCOME, true, ReceiptKind.MEMBERSHIP_FEE));
        var plainIncome = categoryService.create(
                stationId,
                new CategoryDraft(null, "Verkauf Kuchen", CategoryDirection.INCOME, false, ReceiptKind.MEMBERSHIP_FEE));
        var gift = book(giro, 3000, dues);

        var issued = drawnFrom(
                TemplateFinanceKind.DONATION_RECEIPT,
                "Art",
                "Art: {{finance.receiptKind}}",
                () -> documents.issueDonationReceipt(
                        session(keeper), gift, new FinanceReceiptIssue(DONOR_ADDRESS, null)));

        assertEquals(ReceiptKind.MEMBERSHIP_FEE, dues.receiptKind());
        assertTrue(wiring.textOf(issued.documentId()).contains("Art: Mitgliedsbeitrag"));
    }

    /**
     * A receipt for a member's donation can name one of their guardians as donor, who usually paid; somebody who
     * does not look after the member is refused, and the booking stays open for a receipt.
     */
    @Test
    void aReceiptNamesAGuardianOfTheMemberAsDonor() {
        int stationId = wiring.station().id();
        var guardian = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-guardian@test.com", "Gerda", "Guardian").id());
        stationMemberRepo.addManager(guardian.id(), donor.id());
        try {
            var gift = book(giro, 4000, donations);

            assertEquals(
                    List.of(guardian.id()),
                    documents.receiptGuardians(session(keeper), donor.id()).stream()
                            .map(FinanceReceiptDonor::memberId)
                            .toList());
            assertRefused(
                    FinanceRefusal.RECEIPT_DONOR_NOT_GUARDIAN,
                    () -> documents.issueDonationReceipt(
                            session(keeper), gift, new FinanceReceiptIssue(DONOR_ADDRESS, null, other.id())));
            var issued = documents.issueDonationReceipt(
                    session(keeper), gift, new FinanceReceiptIssue(DONOR_ADDRESS, null, guardian.id()));

            assertTrue(issued.recipientName().contains("Guardian"), issued.recipientName());
        } finally {
            stationMemberRepo.removeManager(guardian.id(), donor.id());
        }
    }

    /**
     * A collective receipt for a child's donations of a year names their guardian as donor and confirms the
     * child's donations only; the guardians of a member of another station are not listed.
     */
    @Test
    void aCollectiveReceiptNamesTheGuardianOfAChild() {
        int stationId = wiring.station().id();
        var child = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-child@test.com", "Kim", "Child").id());
        var parent = stationMemberRepo.create(
                stationId,
                accountRepo.create("doc-parent@test.com", "Pia", "Parent").id());
        stationMemberRepo.addManager(parent.id(), child.id());
        var readable = new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository())
                .requireReadable(session(keeper), giro.id());
        int year = ISSUED.getYear() - 1;
        bookingService.create(
                session(keeper),
                readable,
                new BookingDraft(LocalDate.of(year, 3, 1), 3000, donations.id(), null, child.id(), null, "Beitrag"));

        var collective = documents.issueCollectiveReceipt(
                session(keeper),
                new FinanceCollectiveReceiptIssue(
                        giro.holderId(), child.id(), null, year, DONOR_ADDRESS, null, parent.id()));

        assertEquals(3000L, collective.amountCents());
        assertTrue(collective.recipientName().contains("Parent"), collective.recipientName());
        var stranger = stationMemberRepo.create(
                stationRepo.create("Finance Document Elsewhere").id(),
                accountRepo.create("doc-stranger@test.com", "Sam", "Stranger").id());
        assertRefused(
                FinanceRefusal.FINANCE_RECIPIENT_MISSING,
                () -> documents.receiptGuardians(session(keeper), stranger.id()));
    }

    /** Turning donations off on a category of membership fees sets its kind back to a gift of money. */
    @Test
    void aCategoryWithoutDonationsFallsBackToGiftsOfMoney() {
        int stationId = wiring.station().id();
        var fees = categoryService.create(
                stationId,
                new CategoryDraft(
                        null, "Beiträge Wechsel", CategoryDirection.INCOME, true, ReceiptKind.MEMBERSHIP_FEE));

        var plain = categoryService.update(
                fees,
                new CategoryDraft(
                        null, "Beiträge Wechsel", CategoryDirection.INCOME, false, ReceiptKind.MEMBERSHIP_FEE),
                SYSTEM_ACTOR);

        assertEquals(ReceiptKind.MEMBERSHIP_FEE, fees.receiptKind());
        assertEquals(ReceiptKind.DONATION, plain.receiptKind());
    }

    /** A recipient's address written with Windows line ends is printed on lines of its own. */
    @Test
    void addressLinesBreakOnEveryLineEnd() {
        var issued = drawnFrom(
                TemplateFinanceKind.INVOICE,
                "Anschrift",
                "{{finance.recipientAddress}}",
                () -> documents.issueInvoice(
                        session(keeper),
                        new FinanceInvoiceIssue(
                                giro.id(),
                                fees.id(),
                                new FinanceDocumentRecipient(
                                        donor.id(), null, null, "Musterweg 2\r\n12345 Musterstadt", null),
                                charge(100),
                                "Saal",
                                ISSUED,
                                null,
                                null)));

        String text = wiring.textOf(issued.documentId());
        assertFalse(text.contains("\r"), text);
        assertTrue(text.contains("Musterweg 2\n12345 Musterstadt"), text);
    }

    /**
     * A feature that vouches for the account lets somebody who keeps none of its books issue and mail its invoices,
     * recorded as theirs; issuing on their own they are refused, and a document of another station is not theirs to
     * mail.
     */
    @Test
    void aVouchingFeatureIssuesAndMailsWithoutTheBooks() {
        assertThrows(RefusalResponse.class, () -> documents.issueInvoice(session(other), invoice(700)));

        var issued = documents.issueVouchedInvoice(session(other), invoice(700), InvoiceIssueExtras.NONE);
        var sent = documents.sendVouched(session(other), issued, null);

        assertNotNull(issued.invoiceId());
        assertEquals(issued.id(), sent.id());
        var elsewhere = stationRepo.create("Fremdwache Rechnungsversand");
        var stranger = stationMemberRepo.create(
                elsewhere.id(),
                accountRepo
                        .create("vouched-stranger@test.com", "Fremd", "Wache")
                        .id());
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, () -> documents.sendVouched(session(stranger), issued, null));
    }

    /** Mailing takes the recipient's address, goes through the station's mail and is logged. */
    @Test
    void mailingIsLogged() {
        var issued = documents.issueInvoice(session(keeper), invoice(2000));

        var sent = documents.send(session(keeper), issued, null);

        verify(mail)
                .sendFinanceDocument(
                        eq(wiring.station().id()),
                        eq("doc-donor@test.com"),
                        anyString(),
                        eq("Förderverein"),
                        anyString(),
                        eq(issued.reference()),
                        any(),
                        anyString());
        assertEquals("doc-donor@test.com", sent.lastSentTo());
        assertEquals(1, documents.mails(sent).size());
    }

    /**
     * An issued invoice shows its keepers where it came from, its document with when it was last mailed, and offers
     * mailing it until it is cancelled; mailing a cancelled one is refused. A partner station sees the mark, never the
     * document, also in what it gets back after acting on the invoice.
     */
    @Test
    void anIssuedInvoiceOffersMailingUntilCancelled() {
        var issued = documents.issueInvoice(session(keeper), invoice(2100));
        var keeperActor = financeActor(session(keeper));

        var fresh = invoiceService.findReadable(keeperActor, issued.invoiceId()).orElseThrow();
        assertEquals(InvoiceOrigin.ISSUED, fresh.origin());
        assertEquals(new IssuedDocument(issued.id(), issued.reference(), null), fresh.issued());
        assertTrue(fresh.actions().contains(InvoiceAction.SEND));

        var sent = documents.send(session(keeper), issued, null);
        var mailed =
                invoiceService.findReadable(keeperActor, issued.invoiceId()).orElseThrow();
        assertEquals(sent.lastSentAt(), Objects.requireNonNull(mailed.issued()).lastSentAt());
        assertTrue(invoiceService.invoices(session(keeper)).stream()
                .anyMatch(view -> view.invoice().id() == issued.invoiceId()
                        && view.origin() == InvoiceOrigin.ISSUED
                        && view.issued() != null));

        var partnerView = invoiceService.invoicesOn(wiring.station().id(), giro.id(), true).stream()
                .filter(view -> view.invoice().id() == issued.invoiceId())
                .findFirst()
                .orElseThrow();
        assertEquals(InvoiceOrigin.ISSUED, partnerView.origin());
        assertNull(partnerView.issued());
        var partner = FinanceActor.ofPartner(
                wiring.station().id(),
                List.of(new ReadableAccount(giro, AccountAccess.BOOKKEEPER)),
                List.of(),
                List.of(),
                new ChangeActor.Partner(UUID.randomUUID(), "Partner", "Erika Partner"));
        var onPartner = invoiceService.requireOn(partner, giro.id(), issued.invoiceId(), true);
        assertNull(onPartner.issued());
        assertFalse(onPartner.actions().contains(InvoiceAction.SEND));
        var partnerIssued = documents.issueInvoice(session(keeper), invoice(2200));
        var cancelledByPartner = invoiceService.setCancelled(
                partner, invoiceService.requireOn(partner, giro.id(), partnerIssued.invoiceId(), true), true);
        assertEquals(InvoiceStatus.CANCELLED, cancelledByPartner.invoice().status());
        assertNull(cancelledByPartner.issued());

        var cancelled = invoiceService.setCancelled(keeperActor, mailed, true);
        assertFalse(cancelled.actions().contains(InvoiceAction.SEND));
        var gone = new FinanceDocumentRepository()
                .findById(wiring.station().id(), issued.id())
                .orElseThrow();
        assertRefused(FinanceRefusal.INVOICE_CANCELLED_NOT_SENT, () -> documents.send(session(keeper), gone, null));
    }

    /**
     * The accepted sign-ups of a partner station's members to an appointment date with a fee are billed to the partner
     * station with one collective invoice, one position each, naming the participant as the partner sent the name or
     * the partner station where it sent none. Organisers see where each sign-up stands without amounts; a sign-up
     * signed off after billing shows as such, a later sign-up goes on a second invoice, and cancelling an invoice frees
     * its sign-ups for another one.
     */
    @Test
    void partnerSignUpsAreBilledWithOneCollectiveInvoice() {
        int stationId = wiring.station().id();
        int partnerId = partnerOf(stationId, "Feuerwehr Nachbarort");
        var date = LocalDate.of(2047, 9, 20);
        var camp = appointmentOn(stationId, date);
        var federation = new EventFederationRepository();
        var unnamed = federation.createRegistration(
                camp.id(), partnerId, UUID.randomUUID(), date, RegistrationStatus.ACCEPTED);
        var named = federation.createRegistration(
                camp.id(), partnerId, UUID.randomUUID(), date, RegistrationStatus.ACCEPTED);
        federation.cacheName(partnerId, named.remoteMemberId(), "Lena Nachbar");
        var pending = federation.createRegistration(
                camp.id(), partnerId, UUID.randomUUID(), date, RegistrationStatus.PENDING);
        var plan = feeOn(camp, date, "Zeltlager 2047", null);
        var billing = partnerBilling();
        var organiser = stationSession(other, StationPermission.EVENT_REGISTRATION);

        var before = billing.billingsOf(organiser, camp.id(), date);
        assertEquals(1, before.size());
        assertEquals("Feuerwehr Nachbarort", before.getFirst().partnerName());
        assertFalse(before.getFirst().mayBill());
        assertEquals(
                Set.of("Lena Nachbar", "Teilnehmer der Feuerwehr Nachbarort"),
                before.getFirst().signUps().stream().map(PartnerSignUp::name).collect(Collectors.toSet()));
        assertTrue(
                before.getFirst().signUps().stream().allMatch(signUp -> signUp.state() == PartnerSignUpState.UNBILLED));
        assertTrue(
                billing.billingsOf(session(keeper), camp.id(), date).getFirst().mayBill());
        assertEquals(List.of(), billing.billingsOf(session(donor), camp.id(), date));
        assertRefused(
                FinanceRefusal.COLLECTIVE_SIGNUP_NOT_OPEN,
                () -> billing.bill(session(keeper), camp.id(), date, collective(plan.id(), partnerId, pending.id())));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> billing.bill(session(other), camp.id(), date, collective(plan.id(), partnerId, unnamed.id())));

        var issued = billing.bill(
                session(keeper), camp.id(), date, collective(plan.id(), partnerId, unnamed.id(), named.id()));

        assertEquals(8000L, issued.amountCents());
        assertEquals("Feuerwehr Nachbarort", issued.recipientName());
        assertEquals(InvoiceOrigin.COLLECTIVE, invoiceView(issued.invoiceId()).origin());
        var seen = billing.billingsOf(organiser, camp.id(), date).getFirst();
        assertTrue(seen.signUps().stream()
                .allMatch(signUp -> signUp.state() == PartnerSignUpState.OPEN && signUp.invoiceId() == null));
        var kept = billing.billingsOf(session(keeper), camp.id(), date).getFirst();
        assertFalse(kept.mayBill());
        assertTrue(kept.signUps().stream().allMatch(signUp -> Objects.equals(signUp.invoiceId(), issued.invoiceId())));
        assertRefused(
                FinanceRefusal.COLLECTIVE_SIGNUP_NOT_OPEN,
                () -> billing.bill(session(keeper), camp.id(), date, collective(plan.id(), partnerId, named.id())));
        assertEquals(
                List.of(
                        new PartnerSignUpPayment(unnamed.id(), PartnerSignUpState.OPEN),
                        new PartnerSignUpPayment(named.id(), PartnerSignUpState.OPEN)),
                billing.paymentsOf(stationId, camp.id(), date));

        var later = federation.createRegistration(
                camp.id(), partnerId, UUID.randomUUID(), date, RegistrationStatus.ACCEPTED);
        assertTrue(
                billing.billingsOf(session(keeper), camp.id(), date).getFirst().mayBill());
        var second = billing.bill(session(keeper), camp.id(), date, collective(plan.id(), partnerId, later.id()));
        assertNotEquals(issued.invoiceId(), second.invoiceId());
        assertEquals(4000L, second.amountCents());

        federation.updateRegistrationStatus(named.id(), RegistrationStatus.WITHDRAWN);
        assertTrue(billing.billingsOf(organiser, camp.id(), date).getFirst().signUps().stream()
                .anyMatch(signUp -> signUp.state() == PartnerSignUpState.WITHDRAWN));
        assertFalse(billing.paymentsOf(stationId, camp.id(), date).stream()
                .anyMatch(payment -> payment.registrationId() == named.id()));

        invoiceService.setCancelled(financeActor(session(keeper)), invoiceView(issued.invoiceId()), true);
        assertTrue(billing.paymentsOf(stationId, camp.id(), date)
                .contains(new PartnerSignUpPayment(unnamed.id(), PartnerSignUpState.UNBILLED)));
        var again = billing.bill(session(keeper), camp.id(), date, collective(plan.id(), partnerId, unnamed.id()));
        assertEquals(4000L, again.amountCents());
        assertEquals(
                1,
                new FinanceAddressBookRepository()
                        .findByStation(stationId).stream()
                                .filter(entry -> entry.name().equals("Feuerwehr Nachbarort"))
                                .count());
    }

    /**
     * A collective invoice stays within the station: an appointment and a partnership of another station are not
     * there, and only the partner's own accepted sign-ups, each once, go on its invoice. The bookkeeper of one fund
     * bills the fees of their fund and, without handling registrations, sees only those.
     */
    @Test
    void collectiveInvoicesStayWithTheStationItsPartnerAndTheFund() {
        int stationId = wiring.station().id();
        int partnerId = partnerOf(stationId, "Feuerwehr Oberdorf");
        int otherPartnerId = partnerOf(stationId, "Feuerwehr Unterdorf");
        var elsewhere = stationRepo.create("Sammelrechnung Fremdwache");
        int foreignPartner = partnerOf(elsewhere.id(), "Feuerwehr Oberdorf");
        var date = LocalDate.of(2047, 10, 4);
        var course = appointmentOn(stationId, date);
        var foreign = appointmentOn(elsewhere.id(), date);
        var federation = new EventFederationRepository();
        var own = federation.createRegistration(
                course.id(), partnerId, UUID.randomUUID(), date, RegistrationStatus.ACCEPTED);
        var theirs = federation.createRegistration(
                course.id(), otherPartnerId, UUID.randomUUID(), date, RegistrationStatus.ACCEPTED);
        var fundKeeper = stationMemberRepo.create(
                stationId,
                accountRepo
                        .create("doc-collective-fund@test.com", "Fiona", "Fonds")
                        .id());
        var youth = new FinanceFundRepository().create(giro.id(), giro.holderId(), "Jugend Sammelrechnung", 0);
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, youth.id(), only(fundKeeper));
        var wholePlan = feeOn(course, date, "Lehrgang ganz", null);
        var youthPlan = feeOn(course, date, "Lehrgang Jugend", youth.id());
        var billing = partnerBilling();

        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_HERE, () -> billing.billingsOf(session(keeper), foreign.id(), date));
        assertRefused(
                FinanceRefusal.DUES_EVENT_NOT_HERE,
                () -> billing.bill(
                        session(keeper), foreign.id(), date, collective(wholePlan.id(), partnerId, own.id())));
        assertRefused(
                FinanceRefusal.SHARE_PARTNER_NOT_HERE,
                () -> billing.bill(
                        session(keeper), course.id(), date, collective(wholePlan.id(), foreignPartner, own.id())));
        assertRefused(
                FinanceRefusal.COLLECTIVE_SIGNUP_NOT_OPEN,
                () -> billing.bill(
                        session(keeper), course.id(), date, collective(wholePlan.id(), partnerId, theirs.id())));
        assertRefused(
                FinanceRefusal.COLLECTIVE_SIGNUP_NOT_OPEN,
                () -> billing.bill(
                        session(keeper), course.id(), date, collective(wholePlan.id(), partnerId, own.id(), own.id())));

        var fundView = billing.billingsOf(session(fundKeeper), course.id(), date);
        assertEquals(
                Set.of(youthPlan.id()),
                fundView.stream().map(PartnerBilling::planId).collect(Collectors.toSet()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> billing.bill(
                        session(fundKeeper), course.id(), date, collective(wholePlan.id(), partnerId, own.id())));
        var issued =
                billing.bill(session(fundKeeper), course.id(), date, collective(youthPlan.id(), partnerId, own.id()));
        assertEquals(InvoiceOrigin.COLLECTIVE, invoiceView(issued.invoiceId()).origin());
        assertEquals(youth.id(), invoiceView(issued.invoiceId()).invoice().fundId());
        stationRepo.delete(elsewhere.id());
    }

    private static int partnerOf(int stationId, String name) {
        var partnerStation = stationRepo.create("Partner " + name + " " + UUID.randomUUID());
        return query("""
                        INSERT INTO federation_partner (station_id, partner_station_id, status, remote_host,
                                                        cluster_managed, partner_station_name)
                        VALUES (:station, :partner::UUID, 'ACTIVE', NULL, FALSE, :name)
                        RETURNING id;""")
                .single(call().bind("station", stationId)
                        .bind("partner", partnerStation.uid(), StandardValueConverter.UUID_STRING)
                        .bind("name", name))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    private static StationEvent appointmentOn(int stationId, LocalDate date) {
        var start = date.atTime(10, 0).atZone(ZoneId.of("Europe/Berlin")).toInstant();
        return eventRepo.create(
                stationId,
                "Termin mit Partnern",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plusSeconds(3600),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private static FinanceDuesPlan feeOn(StationEvent event, LocalDate date, String name, @Nullable Integer fundId) {
        return new EventDuesService(
                        duesService,
                        new FinanceDuesRepository(),
                        eventRepo,
                        eventRegistrationRepo,
                        stationMemberRepo,
                        occurrenceCalendar,
                        new dev.chojo.ember.feature.events.repository.EventGroupRepository(),
                        new dev.chojo.ember.feature.events.repository.EventGroupRegistrationRepository())
                .createFor(
                        stationSession(keeper, StationPermission.EVENT_EDIT),
                        FinanceDuesService.DuesTarget.own(giro.id()),
                        new DuesPlanDraft(fees.id(), name, 2047, 4000L, ISSUED, List.of(), false, fundId),
                        event.id(),
                        date);
    }

    private static PartnerSignUpBillingService partnerBilling() {
        return new PartnerSignUpBillingService(
                new FinanceDuesRepository(),
                new FinanceBookingRepository(),
                new FinancePartnerBillingRepository(),
                eventRepo,
                new EventFederationRepository(),
                new FederationRepository(),
                access,
                () -> documents,
                new FinanceAddressBookRepository(),
                new FinanceAddressBookService(
                        new FinanceAddressBookRepository(),
                        access,
                        new PaymentCodeService(),
                        financeChanges(),
                        new DomainEventBus(Set.of())),
                stationRepo);
    }

    private static PartnerSignUpBillingService.CollectiveInvoiceRequest collective(
            int planId, int partnerId, int... registrationIds) {
        return new PartnerSignUpBillingService.CollectiveInvoiceRequest(
                planId,
                partnerId,
                Arrays.stream(registrationIds)
                        .mapToObj(id -> new PartnerSignUpBillingService.CollectivePosition(id, null, 4000L, 0))
                        .toList(),
                "Wehrstraße 3\n12346 Nachbarort",
                "kasse@nachbarort.example",
                null);
    }

    /** A finance template is set up by whoever manages the finances, names finance values, and is meant for no member. */
    @Test
    void financeTemplatesStayAwayFromMembers() {
        var owner = wiring.owner();
        var named =
                TemplateRequestBuilder.letter("Ohne Art", "{{finance.amount}}").build();
        assertRefused(
                FinanceRefusal.FINANCE_VALUES_OUTSIDE, () -> wiring.templates().create(owner, named, 1, true));
        var kind = TemplateRequestBuilder.letter("Ohne Recht", "x")
                .financeKind(TemplateFinanceKind.INVOICE)
                .build();
        assertRefused(FinanceRefusal.FINANCE_TEMPLATE_KIND_NOT_YOURS, () -> wiring.templates()
                .create(owner, kind, 1, false));
        var forAppointments = TemplateRequestBuilder.letter("Termin", "x")
                .financeKind(TemplateFinanceKind.INVOICE)
                .forAppointments(true)
                .build();
        assertRefused(FinanceRefusal.FINANCE_TEMPLATE_FOR_MEMBERS, () -> wiring.templates()
                .create(owner, forAppointments, 1, true));
        var template = wiring.templates().requireUsable(wiring.station().id(), invoiceTemplate);
        assertTrue(!wiring.templates().fitFor(wiring.station().id(), donor.id()).meantFor(template, donor.id()));
    }

    /**
     * Runs an action with another template in use for a kind: the station's own is archived for the time, as a
     * station uses one template per kind, and taken back into use afterwards.
     */
    private static <T> T drawnFrom(TemplateFinanceKind kind, String name, String body, Supplier<T> action) {
        var owner = wiring.owner();
        int current =
                switch (kind) {
                    case INVOICE -> invoiceTemplate;
                    case DONATION_RECEIPT -> receiptTemplate;
                    case COLLECTIVE_RECEIPT -> collectiveTemplate;
                    case NONE, RENTAL_AGREEMENT -> throw new IllegalArgumentException("a finance kind is needed");
                };
        wiring.templates().setArchived(owner, current, true, 1, true);
        int replacement = template(name, kind, body);
        try {
            return action.get();
        } finally {
            wiring.templates().setArchived(owner, replacement, true, 1, true);
            wiring.templates().setArchived(owner, current, false, 1, true);
        }
    }

    private static void drawnFrom(TemplateFinanceKind kind, String name, String body, Runnable action) {
        drawnFrom(kind, name, body, () -> {
            action.run();
            return null;
        });
    }

    /**
     * A finance template printing the body given and, below it, whatever else its purpose asks for that the body
     * leaves out, so it issues documents.
     */
    private static int template(String name, TemplateFinanceKind kind, String body) {
        var rows = new ArrayList<BlockRowRequest>();
        rows.add(row(text(body)));
        var rest = new StringBuilder();
        for (var piece : TemplatePurpose.required(kind)) {
            if (piece.placeholders().stream().anyMatch(key -> body.contains("{{" + key + "}}"))) continue;
            if (!piece.blocks().isEmpty()) {
                rows.add(row(TemplateRequestBuilder.positions()));
            } else {
                rest.append(" {{").append(piece.placeholders().getFirst()).append("}}");
            }
        }
        if (!rest.isEmpty()) rows.add(row(text(rest.toString().strip())));
        var request =
                TemplateRequestBuilder.letter(name).body(rows).financeKind(kind).build();
        return wiring.templates().create(wiring.owner(), request, 1, true).id();
    }

    /**
     * A member finds the invoices issued to them and to a child in their care under their own finances, with what is
     * open and a payment code for it; nobody else finds or pays them that way.
     */
    @Test
    void membersFindTheInvoicesIssuedToThemAndTheirWards() {
        int stationId = wiring.station().id();
        var guardians = new GuardianPolicy(stationMemberRepo);
        var stored = new FinanceDocumentRepository();
        var own = new FinanceOwnInvoiceService(stored, claimService(bookingService), invoicePaymentCodes(), guardians);
        var ownGuards = new FinanceOwnDonationGuards(stored, guardians);
        var guardian = stationMemberRepo.create(
                stationId,
                accountRepo
                        .create("own-invoice-guardian@test.com", "Gisela", "Guardian")
                        .id());
        var ward = stationMemberRepo.create(
                stationId,
                accountRepo.create("own-invoice-ward@test.com", "Wanda", "Ward").id());
        stationMemberRepo.addManager(guardian.id(), ward.id());

        var toDonor = documents.issueInvoice(session(keeper), invoice(4200));
        var toWard = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(
                        giro.id(),
                        fees.id(),
                        new FinanceDocumentRecipient(ward.id(), null, null, "Weg 3\n12345 Musterstadt", null),
                        charge(1500),
                        "Zeltlager",
                        ISSUED,
                        ISSUED.plusDays(14),
                        null));

        var mine = own.own(session(donor)).stream()
                .filter(invoice -> invoice.documentId() == toDonor.id())
                .findFirst()
                .orElseThrow();
        assertEquals(toDonor.reference(), mine.reference());
        assertEquals(4200, mine.amountCents());
        assertEquals(4200, mine.openCents());
        assertEquals(ClaimState.OPEN, mine.state());
        assertTrue(mine.payable());
        assertFalse(mine.ward());
        assertEquals(ISSUED.plusDays(14), mine.dueOn());
        assertTrue(own.paymentCode(session(donor), ownGuards.requireOwnDocument(session(donor), toDonor.id())).length
                > 100);

        var guardianSees = own.own(session(guardian));
        assertTrue(guardianSees.stream().anyMatch(invoice -> invoice.documentId() == toWard.id() && invoice.ward()));
        assertTrue(guardianSees.stream().noneMatch(invoice -> invoice.documentId() == toDonor.id()));
        assertTrue(
                own.paymentCode(session(guardian), ownGuards.requireOwnDocument(session(guardian), toWard.id())).length
                        > 100);

        assertTrue(own.own(session(other)).stream()
                .noneMatch(invoice -> invoice.documentId() == toDonor.id() || invoice.documentId() == toWard.id()));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> own.paymentCode(session(other), ownGuards.requireOwnDocument(session(other), toDonor.id())));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> own.paymentCode(session(donor), ownGuards.requireOwnDocument(session(donor), toWard.id())));

        payments.pay(session(keeper), invoiceView(toDonor.invoiceId()), ISSUED, 4200L, null);
        var paid = own.own(session(donor)).stream()
                .filter(invoice -> invoice.documentId() == toDonor.id())
                .findFirst()
                .orElseThrow();
        assertEquals(ClaimState.SETTLED, paid.state());
        assertFalse(paid.payable());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> own.paymentCode(session(donor), ownGuards.requireOwnDocument(session(donor), toDonor.id())));
    }

    private static FinanceInvoiceIssue invoice(long cents) {
        return new FinanceInvoiceIssue(
                giro.id(), fees.id(), recipient(), charge(cents), "Saalmiete", ISSUED, ISSUED.plusDays(14), null);
    }

    /**
     * A holder not liable to VAT charges no VAT and prints its VAT note instead: a position above 0 % is refused, and
     * so is an invoice of such a holder while its note is not entered, an invoice for dues included.
     */
    @Test
    void aHolderNotLiableToVatChargesNone() {
        var taxed = List.of(new InvoicePositionDraft("Saalmiete", BigDecimal.ONE, null, 1000, 19));
        assertRefused(
                FinanceRefusal.INVOICE_VAT_NOT_LIABLE,
                () -> documents.issueInvoice(
                        session(keeper),
                        new FinanceInvoiceIssue(plain.id(), fees.id(), recipient(), taxed, "x", ISSUED, null, null)));

        var noteless = setup.createHolder(
                wiring.station().id(),
                new HolderDraft("Ohne Hinweis", "", null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        wiring.station().id(),
                        new AccountDraft(
                                noteless.id(), "Kasse ohne Hinweis", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        assertRefused(
                FinanceRefusal.INVOICE_VAT_NOTE_MISSING,
                () -> documents.issueInvoice(
                        session(keeper),
                        new FinanceInvoiceIssue(
                                account.id(), fees.id(), recipient(), charge(1000), "x", ISSUED, null, null)));
        var plan = duesService.create(
                session(keeper),
                account.id(),
                new DuesPlanDraft(fees.id(), "Beitrag ohne Hinweis", 2026, 6000L, ISSUED, List.of()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        assertRefused(
                FinanceRefusal.INVOICE_VAT_NOTE_MISSING,
                () -> documents.issueDuesInvoice(
                        session(keeper), entry, new FinanceDuesInvoiceIssue(ISSUED, null, null, null)));
        assertTrue(!noteless.vatLiable()
                && setup.holders(wiring.station().id()).stream()
                        .anyMatch(holder -> holder.vatLiable() && holder.id() == giro.holderId()));
    }

    /**
     * The positions block prints an invoice's positions as a table: with VAT, the rate column, the net amount, the VAT
     * of every rate and the total; for a holder not liable to VAT, the positions and the total alone. Outside an
     * invoice template the block is refused.
     */
    @Test
    void thePositionsBlockPrintsTheTable() {
        var owner = wiring.owner();
        int table;
        try {
            wiring.templates().setArchived(owner, invoiceTemplate, true, 1, true);
            var request = TemplateRequestBuilder.letter("Rechnung mit Positionen")
                    .body(List.of(
                            row(text("Rechnung {{finance.number}} vom {{finance.date}} an {{finance.recipientName}}")),
                            row(positions())))
                    .financeKind(TemplateFinanceKind.INVOICE)
                    .build();
            table = wiring.templates().create(owner, request, 1, true).id();
            var taxed = documents.issueInvoice(
                    session(keeper),
                    new FinanceInvoiceIssue(
                            giro.id(),
                            fees.id(),
                            recipient(),
                            List.of(
                                    new InvoicePositionDraft("Saalmiete", new BigDecimal("2.5"), "Tag", 4000, 19),
                                    new InvoicePositionDraft("Getränke", BigDecimal.ONE, null, 1070, 7)),
                            "Feier",
                            ISSUED,
                            null,
                            null));
            var untaxed = documents.issueInvoice(
                    session(keeper),
                    new FinanceInvoiceIssue(plain.id(), fees.id(), recipient(), charge(2500), "x", ISSUED, null, null));

            String withVat = wiring.textOf(taxed.documentId());
            for (String expected : List.of(
                    "Saalmiete",
                    "2,5",
                    "Tag",
                    "40,00 €",
                    "19 %",
                    "Nettobetrag",
                    "110,70 €",
                    "zzgl. 7 % USt.",
                    "0,75 €",
                    "zzgl. 19 % USt.",
                    "19,00 €",
                    "Gesamtbetrag",
                    "130,45 €")) {
                assertTrue(withVat.contains(expected), () -> expected + " missing in " + withVat);
            }
            String withoutVat = wiring.textOf(untaxed.documentId());
            assertTrue(withoutVat.contains("Gesamtbetrag"), withoutVat);
            assertTrue(withoutVat.contains("25,00 €"), withoutVat);
            assertFalse(withoutVat.contains("USt."), withoutVat);
            assertFalse(withoutVat.contains("Nettobetrag"), withoutVat);
            wiring.templates().setArchived(owner, table, true, 1, true);
        } finally {
            wiring.templates().setArchived(owner, invoiceTemplate, false, 1, true);
        }
        var forMembers = TemplateRequestBuilder.letter("Brief mit Positionen")
                .body(List.of(row(positions())))
                .build();
        assertRefused(FinanceRefusal.FINANCE_POSITIONS_OUTSIDE_INVOICE, () -> wiring.templates()
                .create(owner, forMembers, 1, true));
    }

    /** One position at the amount, without VAT, as most invoices of these tests charge. */
    private static List<InvoicePositionDraft> charge(long cents) {
        return List.of(new InvoicePositionDraft("Saalmiete", BigDecimal.ONE, null, cents, 0));
    }

    private static FinanceDocumentRecipient recipient() {
        return new FinanceDocumentRecipient(donor.id(), null, null, "Musterweg 2\n12345 Musterstadt", null);
    }

    private static FinanceReceiptIssue receipt() {
        return new FinanceReceiptIssue(DONOR_ADDRESS, null);
    }

    /**
     * A donation on a fund of a split account is confirmed by the fund's holder: one held by the association issues the
     * receipt, one held by the youth fire brigade, which issues none, is refused, whoever holds the account. An invoice
     * for a fund is issued by its holder, and a collective receipt of the holder gathers the donations on its funds.
     */
    @Test
    void aDonationIsConfirmedByTheHolderOfItsFund() {
        var shared = setup.createAccount(
                        wiring.station().id(),
                        new AccountDraft(plain.holderId(), "Gemeinsam", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var youthFund = funds.create(shared.id(), plain.holderId(), "Jugend", 0);
        var associationFund = funds.create(shared.id(), giro.holderId(), "Förderverein", 0);
        var toAssociation = bookOnFund(shared, associationFund.id());
        var toYouth = bookOnFund(shared, youthFund.id());

        var issued = documents.issueDonationReceipt(session(keeper), toAssociation, receipt());
        var invoice = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(
                        shared.id(), fees.id(), recipient(), charge(900), "Miete", ISSUED, null, associationFund.id()));
        var later = bookOnFund(shared, associationFund.id());
        var collective = documents.issueCollectiveReceipt(
                session(keeper),
                new FinanceCollectiveReceiptIssue(
                        giro.holderId(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null));

        assertEquals(giro.holderId(), issued.holderId());
        assertEquals(giro.holderId(), invoice.holderId());
        assertEquals(giro.holderId(), collective.holderId());
        assertTrue(new FinanceDocumentRepository().confirms(later.id()));
        assertRefused(
                FinanceRefusal.DONATION_RECEIPTS_NOT_ALLOWED,
                () -> documents.issueDonationReceipt(session(keeper), toYouth, receipt()));
    }

    /**
     * Whoever keeps the books of one fund issues invoices and dues invoices within it, for the fund's holder, reads and
     * mails them, and reaches no other fund, no archived fund and no donation receipt; the holders they issue for are
     * their fund's, receipts stay with the keepers of whole accounts.
     */
    @Test
    void aFundsBookkeeperIssuesInvoicesWithinTheFund() {
        var fundKeeper = stationMemberRepo.create(
                wiring.station().id(),
                accountRepo.create("doc-fund@test.com", "Frieda", "Fonds").id());
        var shared = setup.createAccount(
                        wiring.station().id(),
                        new AccountDraft(
                                plain.holderId(), "Gemeinsam Fonds", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var youthFund = funds.create(shared.id(), plain.holderId(), "Jugend Fonds", 0);
        var associationFund = funds.create(shared.id(), giro.holderId(), "Förderverein Fonds", 0);
        restrictionService.setAudience(
                RestrictionType.FINANCE_FUND_BOOKKEEPERS, associationFund.id(), only(fundKeeper));
        var donation = bookOnFund(shared, associationFund.id());
        var elsewhere = documents.issueInvoice(
                session(keeper),
                new FinanceInvoiceIssue(giro.id(), fees.id(), recipient(), charge(700), "Saal", ISSUED, null, null));

        var invoice = documents.issueInvoice(
                session(fundKeeper),
                new FinanceInvoiceIssue(
                        shared.id(),
                        fees.id(),
                        recipient(),
                        charge(1200),
                        "Miete",
                        ISSUED,
                        null,
                        associationFund.id()));

        assertEquals(giro.holderId(), invoice.holderId());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> documents.issueInvoice(
                        session(fundKeeper),
                        new FinanceInvoiceIssue(
                                shared.id(), fees.id(), recipient(), charge(300), "x", ISSUED, null, youthFund.id())));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> documents.issueDonationReceipt(session(fundKeeper), donation, receipt()));
        var seen = documents.documents(session(fundKeeper)).stream()
                .map(FinanceDocument::id)
                .toList();
        assertFalse(seen.contains(invoice.id()), seen::toString);
        var asFundKeeper = invoiceService
                .findReadable(financeActor(session(fundKeeper)), invoice.invoiceId())
                .orElseThrow();
        assertEquals(new IssuedDocument(invoice.id(), invoice.reference(), null), asFundKeeper.issued());
        assertTrue(asFundKeeper.actions().contains(InvoiceAction.SEND));
        assertEquals(
                invoice.id(), documents.send(session(fundKeeper), invoice, null).id());
        var youthKeeper = stationMemberRepo.create(
                wiring.station().id(),
                accountRepo.create("doc-youth@test.com", "Jana", "Jugend").id());
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, youthFund.id(), only(youthKeeper));
        assertTrue(invoiceService
                .findReadable(financeActor(session(youthKeeper)), invoice.invoiceId())
                .map(view -> view.issued() == null && !view.actions().contains(InvoiceAction.SEND))
                .orElse(true));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> documentGuards.requireDocument(session(youthKeeper), invoice.id()));
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE, () -> documents.send(session(youthKeeper), invoice, null));
        assertEquals(
                invoice.id(),
                documentGuards
                        .requireDocument(session(fundKeeper), invoice.id())
                        .id());
        assertRefused(
                FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE,
                () -> documentGuards.requireDocument(session(fundKeeper), elsewhere.id()));
        assertEquals(
                List.of(giro.holderId()),
                documents.invoiceHolders(session(fundKeeper)).stream()
                        .map(FinanceDocumentService.FinanceInvoiceHolder::id)
                        .toList());
        assertTrue(documents.receiptHolders(session(fundKeeper)).isEmpty());
        assertTrue(invoiceService.invoices(session(fundKeeper)).stream()
                .anyMatch(view -> Objects.equals(view.invoice().id(), invoice.invoiceId())));

        var onFund = duesService.create(
                session(keeper),
                shared.id(),
                new DuesPlanDraft(
                        fees.id(), "Beitrag Fonds", 2026, 3000L, ISSUED, List.of(), false, associationFund.id()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var onYouth = duesService.create(
                session(keeper),
                shared.id(),
                new DuesPlanDraft(
                        fees.id(), "Beitrag Jugend Fonds", 2026, 3000L, ISSUED, List.of(), false, youthFund.id()),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(donor.id()), RestrictionMode.AND));
        var duesInvoice = documents.issueDuesInvoice(
                session(fundKeeper),
                duesService.entries(session(keeper), onFund).getFirst(),
                new FinanceDuesInvoiceIssue(ISSUED, null, null, null));
        assertTrue(
                documents.documents(session(fundKeeper)).stream().noneMatch(found -> found.id() == duesInvoice.id()));
        assertEquals(
                duesInvoice.id(),
                documentGuards
                        .requireDocument(session(fundKeeper), duesInvoice.id())
                        .id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> documents.issueDuesInvoice(
                        session(fundKeeper),
                        duesService.entries(session(keeper), onYouth).getFirst(),
                        new FinanceDuesInvoiceIssue(ISSUED, null, null, null)));

        funds.setArchived(associationFund.id(), true);
        assertRefused(
                FinanceRefusal.FUND_ARCHIVED,
                () -> documents.issueInvoice(
                        session(fundKeeper),
                        new FinanceInvoiceIssue(
                                shared.id(),
                                fees.id(),
                                recipient(),
                                charge(300),
                                "x",
                                ISSUED,
                                null,
                                associationFund.id())));
        funds.setArchived(associationFund.id(), false);
    }

    /**
     * A bookkeeper's receipts follow the five-year limit of the exemption notice on the day they are issued: a notice
     * dated exactly five years before still carries a single and a collective receipt, one day later it carries
     * neither.
     */
    @Test
    void anExemptionNoticeCarriesReceiptsForFiveYears() {
        var atLimit = holderWith("Bescheid am Limit", ExemptionKind.EXEMPTION_NOTICE, TODAY.minusYears(5));
        var tooOld = holderWith(
                "Bescheid zu alt",
                ExemptionKind.EXEMPTION_NOTICE,
                TODAY.minusYears(5).minusDays(1));

        assertNoticeCarries(atLimit, tooOld);
    }

    /**
     * A finding under § 60a AO carries a bookkeeper's receipts for three years: dated exactly three years before the
     * day of issue it still carries a single and a collective receipt, a day later it carries neither, and the
     * bookkeepers' choice of holders marks it once it is that old today.
     */
    @Test
    void aFindingCarriesReceiptsForThreeYears() {
        var atLimit = holderWith("Feststellung am Limit", ExemptionKind.SEPARATE_FINDING_60A, TODAY.minusYears(3));
        var tooOld = holderWith(
                "Feststellung zu alt",
                ExemptionKind.SEPARATE_FINDING_60A,
                TODAY.minusYears(3).minusDays(1));

        assertNoticeCarries(atLimit, tooOld);
        var choice = documents.receiptHolders(session(keeper));
        assertTrue(
                choice.stream()
                        .filter(holder -> holder.id() == tooOld.id())
                        .findFirst()
                        .orElseThrow()
                        .expired(),
                "past three years today, the finding is marked in the bookkeepers' choice");
        assertFalse(choice.stream()
                .filter(holder -> holder.id() == atLimit.id())
                .findFirst()
                .orElseThrow()
                .expired());
    }

    /** A donation booked after today, the day every receipt is issued on, is confirmed by neither kind of receipt. */
    @Test
    void aDonationAfterTodayIsNotConfirmedYet() {
        var holder = holderWith("Spende morgen", ExemptionKind.EXEMPTION_NOTICE, TODAY.minusYears(1));
        var account = new FinanceAccountRepository()
                .findByStation(wiring.station().id()).stream()
                        .filter(found -> found.holderId() == holder.id())
                        .findFirst()
                        .orElseThrow();
        var tomorrow = TODAY.plusDays(1);
        var readable = new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository())
                .requireReadable(session(keeper), account.id());
        var future = bookingService.create(
                session(keeper),
                readable,
                new BookingDraft(tomorrow, 500, donations.id(), null, donor.id(), null, "Spende morgen"));

        assertRefused(
                FinanceRefusal.DONATION_AFTER_TODAY,
                () -> documents.issueDonationReceipt(
                        session(keeper), future, new FinanceReceiptIssue(DONOR_ADDRESS, null)));
        assertRefused(
                FinanceRefusal.DONATION_AFTER_TODAY,
                () -> documents.issueCollectiveReceipt(
                        session(keeper),
                        new FinanceCollectiveReceiptIssue(
                                holder.id(), donor.id(), null, tomorrow.getYear(), DONOR_ADDRESS, null)));
    }

    /**
     * A donation offers a receipt where one can be issued: not under a notice that is too old, not for a donation
     * booked after today, and no more once a receipt confirms it.
     */
    @Test
    void aDonationOffersAReceiptWhereOneCanBeIssued() {
        var current = accountOf(holderWith("Bescheid Aktionen", ExemptionKind.EXEMPTION_NOTICE, TODAY.minusYears(1)));
        var old = accountOf(holderWith("Bescheid Aktionen alt", ExemptionKind.EXEMPTION_NOTICE, TODAY.minusYears(6)));
        var gift = book(current, 900, donations);
        var future = bookingService.create(
                session(keeper),
                readableOf(current),
                new BookingDraft(TODAY.plusDays(1), 500, donations.id(), null, donor.id(), null, "Spende morgen"));

        assertTrue(receiptOffered(current, gift));
        assertFalse(receiptOffered(current, future));
        assertFalse(receiptOffered(old, book(old, 900, donations)));
        documents.issueDonationReceipt(session(keeper), gift, receipt());
        assertFalse(receiptOffered(current, gift));
    }

    private static FinanceAccount accountOf(FinanceHolder holder) {
        return new FinanceAccountRepository()
                .findByStation(wiring.station().id()).stream()
                        .filter(found -> found.holderId() == holder.id())
                        .findFirst()
                        .orElseThrow();
    }

    private static ReadableAccount readableOf(FinanceAccount account) {
        return new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository())
                .requireReadable(session(keeper), account.id());
    }

    private static boolean receiptOffered(FinanceAccount account, FinanceBooking booking) {
        return bookingService.bookings(session(keeper), readableOf(account), booking.year()).stream()
                .filter(line -> line.booking().id() == booking.id())
                .findFirst()
                .orElseThrow()
                .actions()
                .contains(BookingAction.ISSUE_RECEIPT);
    }

    /**
     * A holder whose notice of the given kind is dated on a day, with an account whose books the keeper keeps and two
     * donations on it.
     */
    private FinanceHolder holderWith(String name, ExemptionKind kind, LocalDate noticeOn) {
        var holder = setup.createHolder(
                wiring.station().id(),
                new HolderDraft(
                        name,
                        "Wachstraße 1",
                        "12/345/67890",
                        "Finanzamt Musterstadt",
                        kind,
                        noticeOn,
                        kind == ExemptionKind.EXEMPTION_NOTICE ? 2018 : null,
                        kind == ExemptionKind.EXEMPTION_NOTICE ? 2020 : null,
                        "Förderung des Feuerschutzes",
                        "Karla Keeper",
                        null),
                SYSTEM_ACTOR);
        var account = setup.createAccount(
                        wiring.station().id(),
                        new AccountDraft(holder.id(), "Kasse " + name, AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        book(account, 1000, donations);
        book(account, 2000, donations);
        return holder;
    }

    /**
     * Receipts are issued today: the holder whose notice is just old enough carries a single and a collective receipt,
     * the one a day older carries neither.
     */
    private void assertNoticeCarries(FinanceHolder atLimit, FinanceHolder tooOld) {
        var tooOldDonation = donationsOf(tooOld).getFirst();
        assertRefused(
                FinanceRefusal.EXEMPTION_NOTICE_EXPIRED,
                () -> documents.issueDonationReceipt(
                        session(keeper), tooOldDonation, new FinanceReceiptIssue(DONOR_ADDRESS, null)));
        assertRefused(
                FinanceRefusal.EXEMPTION_NOTICE_EXPIRED,
                () -> documents.issueCollectiveReceipt(
                        session(keeper),
                        new FinanceCollectiveReceiptIssue(
                                tooOld.id(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null)));
        var first = donationsOf(atLimit).getFirst();
        var single =
                documents.issueDonationReceipt(session(keeper), first, new FinanceReceiptIssue(DONOR_ADDRESS, null));
        var collective = documents.issueCollectiveReceipt(
                session(keeper),
                new FinanceCollectiveReceiptIssue(
                        atLimit.id(), donor.id(), null, DONATED.getYear(), DONOR_ADDRESS, null));

        assertEquals(TODAY, single.issuedOn());
        assertEquals(first.amountCents(), single.amountCents());
        assertEquals(3000 - first.amountCents(), collective.amountCents());
    }

    private List<FinanceBooking> donationsOf(FinanceHolder holder) {
        return new FinanceDocumentRepository().unconfirmedDonations(holder.id(), donor.id(), null, DONATED.getYear());
    }

    private static FinanceBooking bookOnFund(FinanceAccount account, int fundId) {
        var readable = new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository())
                .requireReadable(session(keeper), account.id());
        return bookingService.create(
                session(keeper),
                readable,
                new BookingDraft(DONATED, 4000, donations.id(), null, donor.id(), null, "Spende", fundId));
    }

    private static FinanceBooking book(FinanceAccount account, long cents, FinanceCategory category) {
        var readable = new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository())
                .requireReadable(session(keeper), account.id());
        return bookingService.create(
                session(keeper),
                readable,
                new BookingDraft(DONATED, cents, category.id(), null, donor.id(), null, "Spende"));
    }

    private static Map<String, byte[]> entriesOf(byte[] zip) throws IOException {
        var entries = new HashMap<String, byte[]>();
        try (var in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.put(entry.getName(), in.readAllBytes());
            }
        }
        return entries;
    }

    private static long vouchersIn(Map<String, byte[]> entries) {
        return entries.keySet().stream()
                .filter(name -> name.startsWith("Belege/"))
                .count();
    }

    private static String csvIn(Map<String, byte[]> entries) {
        return entries.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".csv"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow();
    }

    /** A claim as it is, but owed the other way or held by another station. */
    private static FinanceClaim copyOf(FinanceClaim claim, ClaimDirection direction, int stationId) {
        return new FinanceClaim(
                claim.id(),
                stationId,
                claim.duesEntryId(),
                claim.invoiceId(),
                direction,
                claim.accountId(),
                claim.fundId(),
                claim.categoryId(),
                claim.partnerAccountId(),
                claim.amountCents(),
                claim.memberId(),
                claim.counterpartyId(),
                claim.partyName(),
                claim.label(),
                claim.reference(),
                claim.purpose(),
                claim.dueOn(),
                claim.releaseKind(),
                claim.releaseNote(),
                claim.paidCents(),
                claim.state(),
                claim.originPartnerId(),
                claim.originRef(),
                claim.duesPlanId());
    }

    private static InvoiceView invoiceView(int invoiceId) {
        return invoiceRepo.findView(wiring.station().id(), invoiceId).orElseThrow();
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}
