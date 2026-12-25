/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.DocumentFilter;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimAction;
import dev.chojo.ember.feature.finance.entity.ClaimPaymentLine;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceAction;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceOrigin;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadingSource;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.handler.ProcurementInvoiceAmountChangedHandler;
import dev.chojo.ember.feature.inventory.handler.ProcurementInvoiceApprovedHandler;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.inventory.service.ProcurementInvoiceService;
import dev.chojo.ember.feature.inventory.service.ProcurementPrices;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Invoices: the inbox, checking, cancelling, removing, who reads which, and staying out of the documents. */
class FinanceInvoiceServiceTest extends RepositoryTestBase {
    private static final String OTHER_STATION_IBAN = "DE02120300000000202051";
    private static final String TWICE_IBAN = "DE02500105170137075030";
    private static final String ARCHIVED_IBAN = "DE75512108001245126199";
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static FinanceInvoiceService invoices;
    private static FinanceInvoiceGuards invoiceGuards;
    private static final ProcurementPrices PRICES = new ProcurementPrices(new ProcurementRepository());
    private static ProcurementInvoiceService procurementInvoices;
    private static FinanceInboxArrivals inboxArrivals;
    private static final FinanceReimbursementService gearReimbursements = mock(FinanceReimbursementService.class);
    private static FinanceBudgetService budgetService;
    private static final FinanceEventBudgetService procurementBudgets = mock(FinanceEventBudgetService.class);
    private static FinanceInvoicePaymentService payments;
    private static FinanceBookingService bookingService;
    private static FinanceBookingGuards bookingGuards;
    private static FinanceBookingRepository bookingRepo;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;
    private static DocumentService documents;

    private static Station station;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account managerAccount;
    private static Account memberAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember manager;
    private static StationMember member;
    private static FinanceAccount account;
    private static FinanceCategory gear;
    private static FinanceCategory dues;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        documents = newDocumentService();
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                memberDocumentRepo,
                documents,
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(
                        invoiceRepo,
                        accounts,
                        categoryRepo,
                        documents,
                        new InvoiceFileReader(),
                        new FinanceAddressBookRepository()),
                new FinanceReimbursementRepository(),
                new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService),
                new DomainEventBus(Set.of(
                        new ProcurementInvoiceApprovedHandler(invoiceRepo, PRICES),
                        new ProcurementInvoiceAmountChangedHandler(invoiceRepo, PRICES))),
                financeChanges(),
                new FinanceBookingRepository());
        invoiceGuards = new FinanceInvoiceGuards(invoices, financeAccess());
        inboxArrivals = mock(FinanceInboxArrivals.class);
        procurementInvoices = new ProcurementInvoiceService(
                procurementRepo,
                invoices,
                PRICES,
                new ModuleAvailability(stationRepo, clusterRepo),
                inboxArrivals,
                gearReimbursements,
                procurementBudgets);
        budgetService = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                accounts,
                bookings,
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                new FinanceFundRepository(),
                stationRepo);
        payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                documents,
                new PaidStamp(),
                stationRepo,
                new FinanceReimbursementRepository(),
                new DomainEventBus(Set.of()),
                claimService(bookingService));
        bookingGuards = new FinanceBookingGuards(
                access, new FinanceBookingRepository(), new FinanceAccountRepository(), new FinanceFundRepository());
        bookingRepo = bookings;
        FinanceInvoiceServiceTest.bookingService = bookingService;
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookings,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                invoiceRepo,
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Invoice Station");
        keeperAccount = accountRepo.create("invoice-keeper@test.com", "Ines", "Keeper");
        viewerAccount = accountRepo.create("invoice-viewer@test.com", "Ivo", "Viewer");
        managerAccount = accountRepo.create("invoice-manager@test.com", "Ida", "Manager");
        memberAccount = accountRepo.create("invoice-member@test.com", "Ilse", "Member");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        manager = stationMemberRepo.create(station.id(), managerAccount.id());
        member = stationMemberRepo.create(station.id(), memberAccount.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        account = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Giro", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer),
                        SYSTEM_ACTOR)
                .account();
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(managerAccount.id());
        accountRepo.delete(memberAccount.id());
    }

    /**
     * An open incoming invoice draws a payment code from the IBAN read from its e-invoice, for its bookkeepers only;
     * an invoice still in the inbox draws none.
     */
    @Test
    void anOpenInvoiceDrawsAPaymentCodeForItsBookkeepers() {
        var codes = new InvoicePaymentCodes(
                new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository()),
                new FinanceAddressBookRepository(),
                new PaymentCodeService(),
                financeBankReads(),
                new FinanceReimbursementRepository());
        var arrived = invoices.upload(
                financeActor(stationSession(keeper)),
                null,
                null,
                invoices.requestFile(
                        stationSession(keeper).stationId(),
                        TestUploads.of(
                                "code.xml",
                                "application/xml",
                                InvoiceSamples.ubl().getBytes(StandardCharsets.UTF_8))),
                null,
                InvoiceDirection.INCOMING);
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE, () -> codes.codeFor(stationSession(keeper), arrived, null, null));

        var filled =
                invoices.update(financeActor(stationSession(keeper)), arrived, draft(account.id(), gear.id(), 5_350L));
        var open = invoices.approve(financeActor(stationSession(keeper)), filled);

        assertTrue(codes.codeFor(stationSession(keeper), open, null, null).length > 0);
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> codes.codeFor(stationSession(viewer), open, null, null));
    }

    /**
     * The address book entry set as payee pays before what was read from its file, and a member set as payee is paid
     * to their bank details; an amount asked for is checked; an invoice without a known IBAN draws no code, and an
     * outgoing one none either.
     */
    @Test
    void thePaymentCodeTakesTheAddressBookFirst() {
        var codes = new InvoicePaymentCodes(
                new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository()),
                new FinanceAddressBookRepository(),
                new PaymentCodeService(),
                financeBankReads(),
                new FinanceReimbursementRepository());
        var keeperSession = stationSession(keeper);
        var entry = new FinanceAddressBookRepository()
                .create(
                        station.id(),
                        new CounterpartyDraft(
                                "Code Lieferant", "DE02120300000000202051", "BYLADEM1001", null, null, null));
        var arrived = invoices.upload(
                financeActor(keeperSession),
                null,
                null,
                invoices.requestFile(
                        keeperSession.stationId(),
                        TestUploads.of(
                                "entry.xml",
                                "application/xml",
                                InvoiceSamples.ubl().getBytes(StandardCharsets.UTF_8))),
                null,
                InvoiceDirection.INCOMING);
        var named = invoices.update(
                financeActor(keeperSession),
                arrived,
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        account.id(),
                        gear.id(),
                        entry.id(),
                        null,
                        null,
                        "4712",
                        null,
                        null,
                        5_350L,
                        null,
                        null,
                        null));
        var open = invoices.approve(financeActor(keeperSession), named);

        assertEquals("DE02120300000000202051", codes.payeeOf(open).iban());
        assertTrue(codes.codeFor(keeperSession, open, 1_000L, "Teilzahlung").length > 0);
        assertRefused(FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE, () -> codes.codeFor(keeperSession, open, 0L, null));

        var unknown = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession), upload(keeperSession), draft(account.id(), gear.id(), 900L)));
        assertRefused(FinanceRefusal.PAYEE_WITHOUT_IBAN, () -> codes.codeFor(keeperSession, unknown, null, null));

        var sent = upload(keeperSession);
        var outgoing = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession),
                        sent,
                        new InvoiceDraft(
                                InvoiceDirection.OUTGOING,
                                account.id(),
                                dues.id(),
                                null,
                                null,
                                "Kunde",
                                "A-1",
                                null,
                                null,
                                700L,
                                null,
                                null,
                                null)));
        assertRefused(FinanceRefusal.INVOICE_NOT_PAYABLE, () -> codes.codeFor(keeperSession, outgoing, null, null));

        new FinanceAddressBookRepository().saveBank(member.id(), "Mia Mitglied", "DE75512108001245126199", null);
        var toMember = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession),
                        upload(keeperSession),
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                account.id(),
                                gear.id(),
                                null,
                                member.id(),
                                null,
                                "A-2",
                                null,
                                null,
                                800L,
                                null,
                                null,
                                null)));
        assertEquals("DE75512108001245126199", codes.payeeOf(toMember).iban());
    }

    /** An invoice goes into the inbox, is checked onto an account and waits for payment; its file is kept. */
    @Test
    void anInvoiceIsCheckedOutOfTheInbox() {
        var inbox = upload(stationSession(manager, StationPermission.FINANCE_MANAGER));
        assertEquals(InvoiceStatus.INBOX, inbox.invoice().status());
        assertArrayEquals(PDF, payments.file(inbox, false).orElseThrow());
        assertRefused(
                FinanceRefusal.INVOICE_INCOMPLETE, () -> invoices.approve(financeActor(stationSession(keeper)), inbox));

        var filled =
                invoices.update(financeActor(stationSession(keeper)), inbox, draft(account.id(), gear.id(), 11_900L));
        assertEquals("Lieferant", filled.invoice().counterpartyName());
        assertEquals(InvoiceStatus.INBOX, filled.invoice().status());
        var open = invoices.approve(financeActor(stationSession(keeper)), filled);
        assertEquals(InvoiceStatus.OPEN, open.invoice().status());

        assertRefused(
                FinanceRefusal.INVOICE_INCOMPLETE,
                () -> invoices.update(financeActor(stationSession(keeper)), open, draft(null, gear.id(), 1L)));
        var cancelled = invoices.setCancelled(financeActor(stationSession(keeper)), open, true);
        assertEquals(InvoiceStatus.CANCELLED, cancelled.invoice().status());
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.setCancelled(financeActor(stationSession(keeper)), cancelled, true));
        assertEquals(
                InvoiceStatus.OPEN,
                invoices.setCancelled(financeActor(stationSession(keeper)), cancelled, false)
                        .invoice()
                        .status());
        var spare =
                categories.create(station.id(), new CategoryDraft(null, "Nur Rechnungen", CategoryDirection.EXPENSE));
        invoices.update(
                financeActor(stationSession(keeper)),
                upload(stationSession(keeper)),
                draft(account.id(), spare.id(), 1L));
        assertRefused(FinanceRefusal.CATEGORY_USED_BY_INVOICES, () -> categories.delete(spare));
        assertRefused(FinanceRefusal.ACCOUNT_HAS_RECORDS, () -> setup.deleteAccount(account.id(), SYSTEM_ACTOR));
        invoices.delete(financeActor(stationSession(keeper)), open);
        assertTrue(memberDocumentRepo.findById(open.invoice().documentId()).isEmpty());
    }

    /**
     * The inbox is for those who sort it, an invoice on an account for its readers; only its bookkeepers
     * handle it, and nobody else finds it.
     */
    @Test
    void invoicesAreReadByTheirAccountsReaders() {
        var inbox = upload(stationSession(keeper));
        var onAccount =
                invoices.update(financeActor(stationSession(keeper)), inbox, draft(account.id(), gear.id(), 500L));

        assertTrue(ids(stationSession(viewer)).contains(onAccount.invoice().id()));
        assertEquals(
                onAccount.invoice().id(),
                invoiceGuards
                        .requireInvoice(
                                stationSession(viewer), onAccount.invoice().id())
                        .invoice()
                        .id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.update(
                        financeActor(stationSession(viewer)), onAccount, draft(account.id(), gear.id(), 1L)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.delete(financeActor(stationSession(viewer)), onAccount));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> invoiceGuards.requireInvoice(
                        stationSession(member), onAccount.invoice().id()));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> invoiceGuards.requireInvoice(
                        stationSession(manager, StationPermission.FINANCE_MANAGER),
                        onAccount.invoice().id()));
        assertRefused(FinanceRefusal.INVOICE_NOT_YOURS, () -> upload(stationSession(member)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> invoices.update(
                        financeActor(stationSession(manager, StationPermission.FINANCE_MANAGER)),
                        upload(stationSession(manager, StationPermission.FINANCE_MANAGER)),
                        draft(account.id(), gear.id(), 1L)));
        assertFalse(ids(stationSession(member)).contains(onAccount.invoice().id()));
    }

    /**
     * The history of an invoice holds its own entries and those of its claim, for the readers of its account; the
     * history of the claim holds the claim's. A member who does not reach the invoice reads none of it.
     */
    @Test
    void anInvoicesHistoryHoldsItsClaim() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession), upload(keeperSession), draft(account.id(), gear.id(), 900L)));
        payments.pay(keeperSession, open, LocalDate.of(2026, 4, 2), 300L, "Anzahlung");
        var changes = new FinanceChangeService(
                new FinanceChangeRepository(),
                new FinanceAccessService(
                        new FinanceAccountRepository(),
                        new FinanceFundRepository(),
                        restrictionService,
                        new FinanceBudgetRepository()),
                invoices,
                invoiceRepo,
                new FinanceClaimRepository(),
                new FinanceReimbursementRepository(),
                mock(FinanceReimbursementService.class),
                memberNameResolver);
        int invoiceId = open.invoice().id();
        int claimId = open.invoice().claimId();

        var ofInvoice = changes.historyOf(stationSession(viewer), ChangeSubject.INVOICE, invoiceId);
        var ofClaim = changes.historyOf(stationSession(viewer), ChangeSubject.CLAIM, claimId);

        assertTrue(
                ofInvoice.stream()
                        .anyMatch(change ->
                                change.subject() == ChangeSubject.INVOICE && change.action() == ChangeAction.APPROVED),
                ofInvoice::toString);
        assertTrue(
                ofInvoice.stream()
                        .anyMatch(change ->
                                change.subject() == ChangeSubject.CLAIM && change.action() == ChangeAction.PAID),
                ofInvoice::toString);
        assertTrue(ofClaim.stream().allMatch(change -> change.subject() == ChangeSubject.CLAIM), ofClaim::toString);
        assertTrue(ofClaim.stream().anyMatch(change -> change.action() == ChangeAction.PAID), ofClaim::toString);
        assertTrue(changes.historyOf(stationSession(member), ChangeSubject.INVOICE, invoiceId)
                .isEmpty());
        assertTrue(changes.historyOf(stationSession(member), ChangeSubject.CLAIM, claimId)
                .isEmpty());
    }

    /**
     * An invoice still in the inbox makes nobody a payee of its fund, since nobody checked it; once approved, the
     * address book entry it is paid to is one.
     */
    @Test
    void onlyACheckedInvoiceMakesItsPartyAPayee() {
        var keeperSession = stationSession(keeper);
        var addressBook = new FinanceAddressBookRepository();
        var supplier = addressBook.create(
                station.id(), new CounterpartyDraft("Payee Lieferant", null, null, null, null, null));
        var named = new InvoiceDraft(
                InvoiceDirection.INCOMING,
                account.id(),
                gear.id(),
                supplier.id(),
                null,
                null,
                "4712",
                null,
                null,
                800L,
                null,
                null,
                null,
                null);
        var inbox = invoices.update(financeActor(keeperSession), upload(keeperSession), named);
        var funds = new FinanceFundRepository()
                .findByAccount(account.id()).stream().map(fund -> fund.id()).toList();

        var whileInInbox = addressBook.payeesOf(station.id(), funds).counterpartyIds();
        invoices.approve(financeActor(keeperSession), inbox);
        var onceApproved = addressBook.payeesOf(station.id(), funds).counterpartyIds();

        assertFalse(whileInInbox.contains(supplier.id()), whileInInbox::toString);
        assertTrue(onceApproved.contains(supplier.id()), onceApproved::toString);
    }

    /** Amount, VAT, category direction and dates are checked. */
    @Test
    void anInvoiceIsChecked() {
        var inbox = upload(stationSession(keeper));
        var keeperSession = stationSession(keeper);

        assertRefused(
                FinanceRefusal.INVOICE_CATEGORY_DIRECTION,
                () -> invoices.update(financeActor(keeperSession), inbox, draft(account.id(), dues.id(), 1L)));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> invoices.update(
                        financeActor(keeperSession), inbox, draft(account.id(), gear.id(), 100_000_000_000L)));
        assertRefused(
                FinanceRefusal.INVOICE_VAT_INVALID,
                () -> invoices.update(
                        financeActor(keeperSession),
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                100L,
                                190,
                                200L,
                                null)));
        assertRefused(
                FinanceRefusal.INVOICE_VAT_INVALID,
                () -> invoices.update(
                        financeActor(keeperSession),
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                100L,
                                1001,
                                null,
                                null)));
        assertRefused(
                FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE,
                () -> invoices.update(
                        financeActor(keeperSession),
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                LocalDate.of(3000, 1, 1),
                                null,
                                null,
                                null,
                                null,
                                null)));
        assertRefused(
                FinanceRefusal.FINANCE_TEXT_TOO_LONG,
                () -> invoices.update(
                        financeActor(keeperSession),
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                "x".repeat(101),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null)));
        var outgoing = invoices.update(
                financeActor(keeperSession),
                inbox,
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        account.id(),
                        dues.id(),
                        null,
                        member.id(),
                        null,
                        "R-1",
                        LocalDate.of(2026, 3, 1),
                        LocalDate.of(2026, 3, 31),
                        2_500L,
                        0,
                        0L,
                        "Beitrag"));
        assertEquals(InvoiceDirection.OUTGOING, outgoing.invoice().direction());
        assertFalse(outgoing.invoice().counterpartyName().isBlank());
    }

    /** An invoice is kept out of every document list and every document route. */
    @Test
    void anInvoiceStaysOutOfTheDocuments() {
        var inbox = upload(stationSession(keeper));
        int documentId = inbox.invoice().documentId();

        var everything = new DocumentFilter(List.of(), null, true, false, false, false);
        assertFalse(memberDocumentRepo
                .idsByStation(station.id(), everything, "simple")
                .contains(documentId));
        assertTrue(memberDocumentRepo.findByStation(station.id(), everything, "simple", 100, 0).stream()
                .noneMatch(found -> found.id() == documentId));
        assertEquals(
                memberDocumentRepo
                        .idsByStation(station.id(), everything, "simple")
                        .size(),
                memberDocumentRepo.countByStation(station.id(), everything, "simple"));
        assertTrue(memberDocumentRepo.findByMember(station.id(), member.id(), true).stream()
                .noneMatch(found -> found.id() == documentId));
        var document = memberDocumentRepo.findById(documentId).orElseThrow();
        assertTrue(document.invoice());
        assertRefused(
                DocumentRefusal.DOCUMENT_NOT_YOURS_TO_CHANGE,
                () -> documents.remove(station.id(), List.of(document), DocumentDoor.STATION));
    }

    /** A paid invoice is part of the books: it is neither changed nor removed. */
    @Test
    void aPaidInvoiceIsKept() {
        var open = invoices.approve(
                financeActor(stationSession(keeper)),
                invoices.update(
                        financeActor(stationSession(keeper)),
                        upload(stationSession(keeper)),
                        draft(account.id(), gear.id(), 900L)));
        payments.pay(stationSession(keeper), open, LocalDate.of(2026, 2, 1), null, null);
        var paid = invoiceGuards.requireInvoice(
                stationSession(keeper), open.invoice().id());

        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.update(financeActor(stationSession(keeper)), paid, draft(account.id(), gear.id(), 1L)));
        assertRefused(
                FinanceRefusal.INVOICE_RETAINED, () -> invoices.delete(financeActor(stationSession(keeper)), paid));
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.setCancelled(financeActor(stationSession(keeper)), paid, true));
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.update(financeActor(stationSession(keeper)), open, draft(account.id(), gear.id(), 1L)));
    }

    /**
     * An archived account or category takes no invoice newly; a missing direction, an amount of zero and an
     * account the caller keeps no books of are refused.
     */
    @Test
    void wrongPlacesAreRefused() {
        var keeperSession = stationSession(keeper);
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Alt", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var archived = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Alt", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        setup.setArchived(archived.id(), true, SYSTEM_ACTOR);
        var elsewhere = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Fremd", AccountKind.CASH, null, null, null, false),
                        only(manager),
                        only(keeper),
                        SYSTEM_ACTOR)
                .account();
        var oldCategory =
                categories.create(station.id(), new CategoryDraft(null, "Alte Kategorie", CategoryDirection.EXPENSE));
        categories.setArchived(oldCategory.id(), true);
        var inbox = upload(keeperSession);

        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> invoices.update(financeActor(keeperSession), inbox, draft(archived.id(), gear.id(), 1L)));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_ARCHIVED,
                () -> invoices.update(financeActor(keeperSession), inbox, draft(account.id(), oldCategory.id(), 1L)));
        assertRefused(
                FinanceRefusal.INVOICE_DIRECTION_INVALID,
                () -> invoices.update(
                        financeActor(keeperSession),
                        inbox,
                        new InvoiceDraft(
                                null, null, null, null, null, null, null, null, null, null, null, null, null)));
        assertRefused(
                FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE,
                () -> invoices.update(financeActor(keeperSession), inbox, draft(account.id(), gear.id(), 0L)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.update(financeActor(keeperSession), inbox, draft(elsewhere.id(), gear.id(), 1L)));
    }

    /**
     * Paying books the amount as spending on the invoice's account, stamps a copy of a PDF and locks the booking
     * to the invoice; undoing removes both and opens the invoice again.
     */
    @Test
    void anInvoiceIsPaidAndThePaymentUndone() throws Exception {
        var keeperSession = stationSession(keeper);
        var uploaded = invoices.upload(
                financeActor(keeperSession),
                null,
                null,
                invoices.requestFile(
                        keeperSession.stationId(), TestUploads.of("echt.pdf", "application/pdf", realPdf())),
                null,
                InvoiceDirection.INCOMING);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(financeActor(keeperSession), uploaded, draft(account.id(), gear.id(), 4_200L)));

        var booking = payments.pay(keeperSession, open, LocalDate.of(2026, 4, 2), null, null);

        assertEquals(-4_200, booking.amountCents());
        assertEquals("4711", booking.purpose());
        var paid = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.PAID, paid.invoice().status());
        assertEquals(booking.id(), paid.invoice().bookingId());
        assertTrue(paid.invoice().paidCopy());
        assertFalse(Arrays.equals(realPdf(), payments.file(paid, false).orElseThrow()));
        assertTrue(payments.file(paid, true).orElseThrow().length > 0);
        assertRefused(
                FinanceRefusal.BOOKING_PAYS_INVOICE,
                () -> bookingService.delete(keeperSession, bookingGuards.requireBooking(keeperSession, booking.id())));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> payments.pay(keeperSession, paid, LocalDate.of(2026, 4, 2), null, null));
        assertRefused(FinanceRefusal.INVOICE_RETAINED, () -> invoices.delete(financeActor(keeperSession), paid));

        payments.undo(keeperSession, paid, paid.invoice().bookingId());

        var reopened =
                invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.OPEN, reopened.invoice().status());
        assertFalse(reopened.invoice().paidCopy());
        assertTrue(bookingRepo.findById(booking.id()).isEmpty());
        assertRefused(FinanceRefusal.INVOICE_NOT_PAYABLE, () -> payments.undo(keeperSession, reopened, booking.id()));
        ChangeLogAssertions.assertDeletedCopy(booking, ChangeLogAssertions.actorName(keeperSession));
    }

    /**
     * An invoice of an account belongs to the fund it names, its first fund when it names none, keeps its fund
     * when changed without naming one, and is paid on that fund; a fund of another account is refused.
     */
    @Test
    void anInvoiceIsPaidOnItsFund() {
        var keeperSession = stationSession(keeper);
        var split = setup.createAccount(
                        station.id(),
                        new AccountDraft(account.holderId(), "Geteilt", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer),
                        SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(split.id()).getFirst();
        var youthFund = funds.create(split.id(), account.holderId(), "Jugend", 0);
        var named = invoices.update(
                financeActor(keeperSession),
                upload(keeperSession),
                withFund(draft(split.id(), gear.id(), 900L), youthFund.id()));
        var unnamed =
                invoices.update(financeActor(keeperSession), upload(keeperSession), draft(split.id(), gear.id(), 300L));

        var kept = invoices.update(financeActor(keeperSession), named, draft(split.id(), gear.id(), 950L));
        var booking = payments.pay(
                keeperSession,
                invoices.approve(financeActor(keeperSession), kept),
                LocalDate.of(2026, 4, 2),
                null,
                null);

        assertEquals(youthFund.id(), kept.invoice().fundId());
        assertEquals(first.id(), unnamed.invoice().fundId());
        assertEquals(youthFund.id(), booking.fundId());
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> invoices.update(
                        financeActor(keeperSession),
                        upload(keeperSession),
                        withFund(draft(account.id(), gear.id(), 1L), youthFund.id())));
    }

    /**
     * Whoever keeps the books of one fund only reads and pays the invoices of that fund and reaches none of another
     * fund of the same account.
     */
    @Test
    void aFundsPeoplePayTheInvoicesOfTheirFund() {
        var keeperSession = stationSession(keeper);
        var split = setup.createAccount(
                        station.id(),
                        new AccountDraft(
                                account.holderId(), "Geteilt Leute", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(split.id()).getFirst();
        var youthFund = funds.create(split.id(), account.holderId(), "Jugend", 0);
        var fundKeeper = stationMemberRepo.create(
                station.id(),
                accountRepo.create("invoice-fund@test.com", "Fiona", "Fund").id());
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, youthFund.id(), only(fundKeeper));
        var ours = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession),
                        upload(keeperSession),
                        withFund(draft(split.id(), gear.id(), 700L), youthFund.id())));
        var theirs = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession),
                        upload(keeperSession),
                        withFund(draft(split.id(), gear.id(), 800L), first.id())));
        var fundSession = stationSession(fundKeeper);

        var read = invoiceGuards.requireInvoice(fundSession, ours.invoice().id());
        var booking = payments.pay(fundSession, read, LocalDate.of(2026, 4, 3), null, null);

        assertEquals(youthFund.id(), booking.fundId());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> invoiceGuards.requireInvoice(fundSession, theirs.invoice().id()));
        var another = invoices.update(
                financeActor(keeperSession),
                upload(keeperSession),
                withFund(draft(split.id(), gear.id(), 900L), youthFund.id()));
        var mine = invoiceGuards.requireInvoice(fundSession, another.invoice().id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.update(
                        financeActor(fundSession), mine, withFund(draft(split.id(), gear.id(), 900L), first.id())));
    }

    /**
     * An invoice placed on an account with one fund lands in that fund, stays there once another fund is added, and an
     * invoice placed later without naming a fund takes the first fund too.
     */
    @Test
    void anInvoiceOnAnAccountAlwaysHasAFund() {
        var keeperSession = stationSession(keeper);
        var later = setup.createAccount(
                        station.id(),
                        new AccountDraft(
                                account.holderId(), "Später geteilt", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var before =
                invoices.update(financeActor(keeperSession), upload(keeperSession), draft(later.id(), gear.id(), 300L));
        var funds = new FinanceFundRepository();
        var first = funds.findByAccount(later.id()).getFirst();
        assertEquals(first.id(), before.invoice().fundId());
        funds.create(later.id(), account.holderId(), "Jugend", 0);
        var after =
                invoices.update(financeActor(keeperSession), upload(keeperSession), draft(later.id(), gear.id(), 400L));

        assertEquals(
                first.id(),
                invoiceGuards
                        .requireInvoice(keeperSession, before.invoice().id())
                        .invoice()
                        .fundId());
        assertEquals(first.id(), after.invoice().fundId());
    }

    private static InvoiceDraft withFund(InvoiceDraft draft, int fundId) {
        return new InvoiceDraft(
                draft.direction(),
                draft.accountId(),
                draft.categoryId(),
                draft.counterpartyId(),
                draft.memberId(),
                draft.counterpartyName(),
                draft.invoiceNumber(),
                draft.invoiceDate(),
                draft.dueDate(),
                draft.amountCents(),
                draft.vatRatePermille(),
                draft.vatCents(),
                draft.note(),
                fundId);
    }

    /** An outgoing invoice is paid as income; a closed year keeps its payment; viewers pay nothing. */
    @Test
    void paymentsFollowDirectionAndYears() {
        var keeperSession = stationSession(keeper);
        var outgoing = invoices.update(
                financeActor(keeperSession),
                upload(keeperSession),
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        account.id(),
                        dues.id(),
                        null,
                        null,
                        "Mitglied",
                        "R-7",
                        null,
                        null,
                        1_500L,
                        null,
                        null,
                        null));
        var open = invoices.approve(financeActor(keeperSession), outgoing);
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> payments.pay(stationSession(viewer), open, LocalDate.of(2025, 5, 1), null, null));

        var booking = payments.pay(keeperSession, open, LocalDate.of(2025, 5, 1), null, "Beitrag");

        assertEquals(1_500, booking.amountCents());
        assertFalse(invoiceGuards
                .requireInvoice(keeperSession, open.invoice().id())
                .invoice()
                .paidCopy());
        bookingRepo.close(account.id(), 2025, keeper.id());
        var paid = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> payments.undo(keeperSession, paid, paid.invoice().bookingId()));
    }

    /** Removing a paid invoice's document after its years removes the stamped copy with it. */
    @Test
    void theStampedCopyGoesWithTheDocument() throws Exception {
        var keeperSession = stationSession(keeper);
        var uploaded = invoices.upload(
                financeActor(keeperSession),
                null,
                null,
                invoices.requestFile(
                        keeperSession.stationId(), TestUploads.of("weg.pdf", "application/pdf", realPdf())),
                null,
                InvoiceDirection.INCOMING);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(financeActor(keeperSession), uploaded, draft(account.id(), gear.id(), 77L)));
        payments.pay(keeperSession, open, LocalDate.of(2026, 3, 3), null, null);
        var paid = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        var document = memberDocumentRepo.findById(paid.invoice().documentId()).orElseThrow();
        assertTrue(documents.readPaidCopy(document).isPresent());

        documents.delete(document);

        assertTrue(documents.readPaidCopy(document).isEmpty());
    }

    /**
     * An invoice is paid in parts: each payment books what was given, the invoice stays open with its open rest until
     * the last one, each payment is offered to be taken back to the keeper of the books, and undoing one payment opens a
     * paid invoice again while the other payment stays.
     */
    @Test
    void anInvoiceIsPaidInParts() {
        var keeperSession = stationSession(keeper);
        var open = openInvoice(10_000L);

        var first = payments.pay(keeperSession, open, LocalDate.of(2026, 3, 1), 4_000L, null);
        var partly = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.OPEN, partly.invoice().status());
        assertEquals(4_000L, partly.invoice().paidCents());
        assertEquals(6_000L, partly.invoice().openCents());
        assertEquals(-4_000L, first.amountCents());
        assertRefused(
                FinanceRefusal.DUES_OVERPAID,
                () -> payments.pay(keeperSession, partly, LocalDate.of(2026, 3, 2), 7_000L, null));

        var second = payments.pay(keeperSession, partly, LocalDate.of(2026, 3, 2), null, null);
        var paid = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.PAID, paid.invoice().status());
        assertEquals(-6_000L, second.amountCents());
        assertEquals(LocalDate.of(2026, 3, 2), paid.invoice().paidOn());
        assertEquals(
                List.of(first.id(), second.id()),
                paid.payments().stream().map(ClaimPaymentLine::bookingId).toList());
        assertTrue(
                paid.payments().stream().allMatch(payment -> payment.actions().equals(List.of(ClaimAction.UNDO))));
        assertTrue(invoiceGuards
                .requireInvoice(stationSession(viewer), open.invoice().id())
                .payments()
                .stream()
                .allMatch(payment -> payment.actions().isEmpty()));

        payments.undo(keeperSession, paid, first.id());
        var reopened =
                invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.OPEN, reopened.invoice().status());
        assertEquals(6_000L, reopened.invoice().paidCents());
        assertTrue(bookingRepo.findById(second.id()).isPresent());
    }

    /** Once money was paid on an invoice, its amount does not go below the payments, but may go down to above them. */
    @Test
    void anInvoiceWithAPaymentKeepsWhatWasPaid() {
        var keeperSession = stationSession(keeper);
        var open = openInvoice(10_000L);
        payments.pay(keeperSession, open, LocalDate.of(2026, 3, 1), 4_000L, null);
        var partly = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());

        assertRefused(
                FinanceRefusal.CLAIM_HAS_PAYMENTS,
                () -> invoices.update(financeActor(keeperSession), partly, draft(account.id(), gear.id(), 3_000L)));
        var lowered = invoices.update(financeActor(keeperSession), partly, draft(account.id(), gear.id(), 5_000L));
        assertEquals(InvoiceStatus.OPEN, lowered.invoice().status());
    }

    /** A payment books the invoice as it was read: one changed in between is not marked paid. */
    @Test
    void aChangedInvoiceIsNotMarkedPaid() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession), upload(keeperSession), draft(account.id(), gear.id(), 300L)));
        invoices.update(financeActor(keeperSession), open, draft(account.id(), gear.id(), 400L));

        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> payments.pay(keeperSession, open, LocalDate.of(2026, 3, 3), null, null));
        assertEquals(
                InvoiceStatus.OPEN,
                invoiceGuards
                        .requireInvoice(keeperSession, open.invoice().id())
                        .invoice()
                        .status());
    }

    /** The booking of a paid invoice is not changed directly; a viewer does not undo the payment. */
    @Test
    void thePaymentStaysWithTheInvoice() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession), upload(keeperSession), draft(account.id(), gear.id(), 55L)));
        var booking = payments.pay(keeperSession, open, LocalDate.of(2026, 3, 4), null, null);
        var paid = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());

        assertRefused(
                FinanceRefusal.BOOKING_PAYS_INVOICE,
                () -> bookingService.update(
                        keeperSession,
                        bookingGuards.requireBooking(keeperSession, booking.id()),
                        new BookingDraft(LocalDate.of(2026, 3, 4), -55, gear.id(), null, null, null, null)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> payments.undo(stationSession(viewer), paid, paid.invoice().bookingId()));
    }

    /** An invoice paid in part is kept from its last payment on, and a cancelled one keeps what was paid on it. */
    @Test
    void aPartPaidInvoiceIsKeptFromItsLastPaymentAndCancelledWithItsMoney() {
        var keeperSession = stationSession(keeper);
        var open = openInvoice(10_000L);
        payments.pay(keeperSession, open, LocalDate.of(2026, 3, 1), 2_000L, null);
        var partly = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        payments.pay(keeperSession, partly, LocalDate.of(2026, 6, 1), 3_000L, null);
        var later = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());

        assertTrue(invoices.retainedOn(later.invoice(), LocalDate.of(2036, 12, 31)));
        assertFalse(invoices.retainedOn(later.invoice(), LocalDate.of(2037, 1, 1)));
        assertRefused(FinanceRefusal.INVOICE_RETAINED, () -> invoices.delete(financeActor(keeperSession), later));

        var cancelled = invoices.setCancelled(financeActor(keeperSession), later, true);
        assertEquals(InvoiceStatus.CANCELLED, cancelled.invoice().status());
        assertEquals(5_000L, cancelled.invoice().paidCents());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> payments.pay(keeperSession, cancelled, LocalDate.of(2026, 6, 2), 1_000L, null));
        var reopened = invoices.setCancelled(financeActor(keeperSession), cancelled, false);
        assertEquals(InvoiceStatus.OPEN, reopened.invoice().status());
        assertEquals(5_000L, reopened.invoice().openCents());
    }

    /** A paid invoice is kept until ten years after the end of the financial year it was paid in. */
    @Test
    void aPaidInvoiceIsKeptTenYears() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession), upload(keeperSession), draft(account.id(), gear.id(), 10L)));
        payments.pay(keeperSession, open, LocalDate.of(2026, 6, 1), null, null);
        var paid =
                invoiceGuards.requireInvoice(keeperSession, open.invoice().id()).invoice();

        assertTrue(invoices.retainedOn(paid, LocalDate.of(2036, 12, 31)));
        assertFalse(invoices.retainedOn(paid, LocalDate.of(2037, 1, 1)));
    }

    private static byte[] realPdf() throws IOException {
        try (var document = new PDDocument()) {
            document.addPage(new PDPage());
            var out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        }
    }

    /**
     * A Factur-X invoice arrives prefilled from its embedded data and shows what was read. An IBAN the address book
     * knows picks that entry. What a person enters afterwards stays, whatever is read again.
     */
    @Test
    void anEInvoiceArrivesPrefilledAndKeepsWhatAPersonEnters() {
        var supplier = new FinanceAddressBookRepository()
                .create(
                        station.id(),
                        new CounterpartyDraft("Müller Lieferant", InvoiceSamples.IBAN, null, null, null, null));
        var keeperSession = stationSession(keeper);
        var arrived = invoices.upload(
                financeActor(keeperSession),
                null,
                null,
                invoices.requestFile(
                        keeperSession.stationId(),
                        TestUploads.of(
                                "rechnung.pdf",
                                "application/pdf",
                                InvoiceSamples.facturX(InvoiceSamples.crossIndustryWithLines()))),
                null,
                InvoiceDirection.INCOMING);

        var invoice = arrived.invoice();
        assertEquals(
                2,
                invoiceGuards
                        .requireInvoice(keeperSession, invoice.id())
                        .reading()
                        .lines()
                        .size());
        var listed = invoices.invoices(keeperSession).stream()
                .filter(entry -> entry.invoice().id() == invoice.id())
                .findFirst()
                .orElseThrow();
        assertTrue(Objects.requireNonNull(listed.reading()).lines().isEmpty());
        assertEquals("RE-2026-0815", invoice.invoiceNumber());
        assertEquals(LocalDate.of(2026, 11, 15), invoice.invoiceDate());
        assertEquals(LocalDate.of(2026, 12, 15), invoice.dueDate());
        assertEquals(11_900L, invoice.amountCents());
        assertEquals(1_900L, invoice.vatCents());
        assertEquals(190, invoice.vatRatePermille());
        assertEquals(supplier.id(), invoice.counterpartyId());
        assertEquals("Müller Lieferant", invoice.counterpartyName());
        assertEquals(ReadingSource.E_INVOICE, arrived.reading().source());
        assertEquals(InvoiceSamples.IBAN, arrived.reading().iban());

        var typed = invoices.update(financeActor(keeperSession), arrived, draft(null, null, 5_000L));
        invoiceRepo.prefill(invoice.id(), arrived.reading(), null, "Jemand anderes");
        var kept = invoiceGuards.requireInvoice(keeperSession, invoice.id()).invoice();
        assertEquals(5_000L, kept.amountCents());
        assertEquals("4711", kept.invoiceNumber());
        assertEquals(typed.invoice().counterpartyName(), kept.counterpartyName());

        var plain = upload(keeperSession);
        assertNull(plain.reading());
        assertEquals("", plain.invoice().invoiceNumber());
    }

    /**
     * An IBAN picks an address book entry only where exactly one entry in use at the station carries it: an entry
     * of another station, two entries, or an archived one pick nothing, and the name read is put in instead.
     */
    @Test
    void anIbanPicksOnlyTheOneEntryOfTheStationInUse() {
        var book = new FinanceAddressBookRepository();
        var keeperSession = stationSession(keeper);
        var elsewhere = stationRepo.create("Finance Invoice Elsewhere");
        try {
            book.create(
                    elsewhere.id(),
                    new CounterpartyDraft("Fremder Eintrag", OTHER_STATION_IBAN, null, null, null, null));
            book.create(station.id(), new CounterpartyDraft("Erster", TWICE_IBAN, null, null, null, null));
            book.create(station.id(), new CounterpartyDraft("Zweiter", TWICE_IBAN, null, null, null, null));
            var archived =
                    book.create(station.id(), new CounterpartyDraft("Alt", ARCHIVED_IBAN, null, null, null, null));
            book.setArchived(archived.id(), true);

            for (String iban : List.of(OTHER_STATION_IBAN, TWICE_IBAN, ARCHIVED_IBAN)) {
                var invoice = eInvoiceWith(keeperSession, iban).invoice();
                assertNull(invoice.counterpartyId(), iban);
                assertEquals("Feuerwehrbedarf Müller GmbH", invoice.counterpartyName(), iban);
            }
        } finally {
            stationRepo.delete(elsewhere.id());
        }
    }

    private static InvoiceView eInvoiceWith(StationSession session, String iban) {
        String xml = InvoiceSamples.crossIndustry("EUR", "19").replace(InvoiceSamples.IBAN, iban);
        return invoices.upload(
                financeActor(session),
                null,
                null,
                invoices.requestFile(
                        session.stationId(),
                        TestUploads.of("rechnung.pdf", "application/pdf", InvoiceSamples.facturX(xml))),
                null,
                InvoiceDirection.INCOMING);
    }

    /**
     * Procurements naming one invoice share its amount out evenly as their prices, the cents left over going to the
     * oldest. Readers of the invoice see it in full; a procurement manager without finance access sees its state only.
     */
    @Test
    void procurementsShareTheAmountOfTheInvoiceTheyName() {
        var jackets = inventoryRepo.create(station.id(), "Jacken A10", InventoryType.INTERNAL, false);
        var first = procurementRepo.create(station.id(), jackets.id(), null, null, null, null, null, null);
        var second = procurementRepo.create(station.id(), jackets.id(), null, null, null, null, null, null);
        var third = procurementRepo.create(station.id(), jackets.id(), null, null, null, null, null, null);
        var open = invoices.approve(
                financeActor(stationSession(keeper)),
                invoices.update(
                        financeActor(stationSession(keeper)),
                        upload(stationSession(keeper)),
                        draft(account.id(), gear.id(), 10_000L)));
        var buyer = stationSession(member, StationPermission.INVENTORY_PROCUREMENT);

        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> procurementInvoices.link(buyer, first, open.invoice().id()));
        procurementInvoices.link(stationSession(viewer), first, open.invoice().id());
        procurementInvoices.link(stationSession(viewer), second, open.invoice().id());
        procurementInvoices.link(stationSession(viewer), third, open.invoice().id());

        assertEquals(3334L, procurementRepo.findById(first.id()).orElseThrow().priceCents());
        assertEquals(3333L, procurementRepo.findById(second.id()).orElseThrow().priceCents());
        assertEquals(3333L, procurementRepo.findById(third.id()).orElseThrow().priceCents());
        var seenByViewer = procurementInvoices
                .linkedInvoices(stationSession(viewer))
                .get(open.invoice().id());
        assertTrue(seenByViewer.named().readable());
        assertEquals(3, seenByViewer.procurements());
        var seenByBuyer =
                procurementInvoices.linkedInvoices(buyer).get(open.invoice().id());
        assertFalse(seenByBuyer.named().readable());
        assertEquals(InvoiceStatus.OPEN, seenByBuyer.named().invoice().status());

        assertRefused(
                InventoryRefusal.PROCUREMENT_PRICE_INVALID, () -> procurementInvoices.setPrice(reloaded(second), -1L));
        assertRefused(
                InventoryRefusal.PROCUREMENT_PRICE_INVALID,
                () -> procurementInvoices.setPrice(reloaded(second), 100_000_000_000L));
        procurementInvoices.unlink(reloaded(third));
        var unlinked = reloaded(third);
        assertNull(unlinked.invoiceId());
        assertEquals(3333L, unlinked.priceCents(), "the price stays with the procurement");
        assertEquals(5000L, reloaded(first).priceCents(), "the procurements left share the invoice again");
        assertEquals(
                List.of(first.id(), second.id()),
                procurementInvoices.onInvoice(station.id(), open.invoice().id()).stream()
                        .map(Procurement::id)
                        .toList());
    }

    /**
     * One invoice named for several procurements at once is shared out among all of them, a procurement moved off
     * another invoice leaves that invoice to the procurements still naming it, and naming none is refused.
     */
    @Test
    void severalProcurementsNameOneInvoiceAtOnce() {
        var boots = inventoryRepo.create(station.id(), "Sammelstiefel A10", InventoryType.INTERNAL, false);
        var first = procurementRepo.create(station.id(), boots.id(), null, null, null, null, null, null);
        var second = procurementRepo.create(station.id(), boots.id(), null, null, null, null, null, null);
        var third = procurementRepo.create(station.id(), boots.id(), null, null, null, null, null, null);
        var earlier = invoices.approve(
                financeActor(stationSession(keeper)),
                invoices.update(
                        financeActor(stationSession(keeper)),
                        upload(stationSession(keeper)),
                        draft(account.id(), gear.id(), 4_000L)));
        var open = invoices.approve(
                financeActor(stationSession(keeper)),
                invoices.update(
                        financeActor(stationSession(keeper)),
                        upload(stationSession(keeper)),
                        draft(account.id(), gear.id(), 9_000L)));
        procurementInvoices.link(
                stationSession(keeper), first, earlier.invoice().id());
        procurementInvoices.link(
                stationSession(keeper), third, earlier.invoice().id());

        assertRefused(
                InventoryRefusal.PROCUREMENT_SELECTION_EMPTY,
                () -> procurementInvoices.linkAll(
                        stationSession(keeper), List.of(), open.invoice().id()));
        procurementInvoices.linkAll(
                stationSession(keeper),
                List.of(reloaded(first), reloaded(second)),
                open.invoice().id());

        assertEquals(4500L, reloaded(first).priceCents());
        assertEquals(4500L, reloaded(second).priceCents());
        assertEquals(open.invoice().id(), reloaded(second).invoiceId());
        assertEquals(
                4000L, reloaded(third).priceCents(), "the earlier invoice is left to the procurement still naming it");
    }

    /**
     * A price set by hand stays as it is when the invoice is shared out again: the other procurements share what is
     * left of its amount, never less than nothing, and clearing the price by hand gives the procurement its share back.
     */
    @Test
    void aPriceSetByHandStaysWhenTheInvoiceIsSharedAgain() {
        var helmets = inventoryRepo.create(station.id(), "Helme A10", InventoryType.INTERNAL, false);
        var first = procurementRepo.create(station.id(), helmets.id(), null, null, null, null, null, null);
        var second = procurementRepo.create(station.id(), helmets.id(), null, null, null, null, null, null);
        var third = procurementRepo.create(station.id(), helmets.id(), null, null, null, null, null, null);
        var open = invoices.approve(
                financeActor(stationSession(keeper)),
                invoices.update(
                        financeActor(stationSession(keeper)),
                        upload(stationSession(keeper)),
                        draft(account.id(), gear.id(), 10_000L)));
        int invoiceId = open.invoice().id();
        procurementInvoices.link(stationSession(keeper), first, invoiceId);
        procurementInvoices.link(stationSession(keeper), second, invoiceId);

        procurementInvoices.setPrice(reloaded(second), 4_200L);
        assertTrue(reloaded(second).priceSet());
        assertEquals(5800L, reloaded(first).priceCents(), "the other procurement takes what is left");

        procurementInvoices.link(stationSession(keeper), third, invoiceId);
        assertEquals(4200L, reloaded(second).priceCents(), "linking another procurement keeps the price set by hand");
        assertEquals(2900L, reloaded(first).priceCents());
        assertEquals(2900L, reloaded(third).priceCents());
        assertFalse(reloaded(third).priceSet());

        procurementInvoices.setPrice(reloaded(second), 12_000L);
        assertEquals(0L, reloaded(first).priceCents(), "a price above the invoice leaves the others nothing");
        assertEquals(0L, reloaded(third).priceCents());

        procurementInvoices.setPrice(reloaded(second), null);
        assertFalse(reloaded(second).priceSet());
        assertEquals(3334L, reloaded(first).priceCents(), "a cleared price takes its share again");
        assertEquals(3333L, reloaded(second).priceCents());
        assertEquals(3333L, reloaded(third).priceCents());
    }

    /**
     * Only an incoming invoice that is open or paid is named. An invoice handed in from a procurement waits in the
     * inbox without an amount; once it leaves the inbox its procurements get their share, and removing it lets them
     * name none while keeping their prices.
     */
    @Test
    void anInvoiceHandedInFromAProcurementPricesItOnceChecked() {
        var boots = inventoryRepo.create(station.id(), "Stiefel A10", InventoryType.INTERNAL, false);
        var order = procurementRepo.create(station.id(), boots.id(), null, null, null, null, null, null);
        var inbox = upload(stationSession(keeper));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_LINKABLE,
                () -> procurementInvoices.link(
                        stationSession(keeper), order, inbox.invoice().id()));
        var issuedToUs = invoices.update(
                financeActor(stationSession(keeper)),
                invoices.upload(
                        financeActor(stationSession(keeper)),
                        null,
                        null,
                        invoices.requestFile(
                                stationSession(keeper).stationId(),
                                TestUploads.of("ausgang.pdf", "application/pdf", PDF)),
                        null,
                        InvoiceDirection.OUTGOING),
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        account.id(),
                        dues.id(),
                        null,
                        null,
                        "Mitglied",
                        "A-1",
                        null,
                        null,
                        2_000L,
                        null,
                        null,
                        null));
        var outgoing = invoices.approve(financeActor(stationSession(keeper)), issuedToUs);
        assertRefused(
                FinanceRefusal.INVOICE_NOT_LINKABLE,
                () -> procurementInvoices.link(
                        stationSession(keeper), order, outgoing.invoice().id()));

        var buyer = stationSession(member, StationPermission.INVENTORY_PROCUREMENT);
        procurementInvoices.handIn(buyer, order, TestUploads.of("stiefel.pdf", "application/pdf", PDF), null);
        verify(inboxArrivals).arrived(station.id(), member.id());
        var handedIn = procurementRepo.findById(order.id()).orElseThrow();
        assertNull(handedIn.priceCents());
        var seen = procurementInvoices.linkedInvoices(buyer).get(handedIn.invoiceId());
        assertEquals(InvoiceStatus.INBOX, seen.named().invoice().status());
        assertFalse(seen.named().readable());

        var checked = invoices.update(
                financeActor(stationSession(keeper)),
                invoiceGuards.requireInvoice(stationSession(keeper), handedIn.invoiceId()),
                draft(account.id(), gear.id(), 8_990L));
        invoices.approve(financeActor(stationSession(keeper)), checked);
        assertEquals(8990L, procurementRepo.findById(order.id()).orElseThrow().priceCents());

        invoices.delete(
                financeActor(stationSession(keeper)),
                invoiceGuards.requireInvoice(stationSession(keeper), handedIn.invoiceId()));
        var afterRemoval = procurementRepo.findById(order.id()).orElseThrow();
        assertNull(afterRemoval.invoiceId());
        assertEquals(8990L, afterRemoval.priceCents());
    }

    /**
     * Gear a member bought takes its price from their paid reimbursement, which takes the place of an invoice the
     * procurement named; several procurements share it like an invoice, and naming an invoice again lets the
     * reimbursement go. A reimbursement the caller may not link is refused and changes nothing.
     */
    @Test
    void gearPaidByAReimbursementTakesItsAmount() {
        var vests = inventoryRepo.create(station.id(), "Westen F7", InventoryType.INTERNAL, false);
        var first = procurementRepo.create(station.id(), vests.id(), null, null, null, null, null, null);
        var second = procurementRepo.create(station.id(), vests.id(), null, null, null, null, null, null);
        int reimbursementId = reimbursementRow(9_000L);
        var paid = mock(FinanceReimbursement.class);
        when(paid.id()).thenReturn(reimbursementId);
        var keeperSession = stationSession(keeper);
        when(gearReimbursements.requireGearLinkable(keeperSession, reimbursementId))
                .thenReturn(paid);
        when(gearReimbursements.requireGearLinkable(keeperSession, reimbursementId + 1))
                .thenThrow(FinanceRefusal.GEAR_REIMBURSEMENT_NOT_YOURS.raise());
        var invoiceId = openInvoice(10_000L).invoice().id();
        procurementInvoices.link(keeperSession, first, invoiceId);

        procurementInvoices.linkReimbursement(keeperSession, reloaded(first), reimbursementId);
        assertNull(reloaded(first).invoiceId(), "the reimbursement takes the place of the invoice");
        assertEquals(reimbursementId, reloaded(first).reimbursementId());
        assertEquals(9_000L, reloaded(first).priceCents());
        procurementInvoices.linkReimbursement(keeperSession, second, reimbursementId);
        assertEquals(4_500L, reloaded(first).priceCents());
        assertEquals(4_500L, reloaded(second).priceCents());

        assertRefused(
                FinanceRefusal.GEAR_REIMBURSEMENT_NOT_YOURS,
                () -> procurementInvoices.linkReimbursement(keeperSession, reloaded(first), reimbursementId + 1));
        assertEquals(reimbursementId, reloaded(first).reimbursementId());

        procurementInvoices.unlinkReimbursement(reloaded(second));
        assertNull(reloaded(second).reimbursementId());
        assertEquals(4_500L, reloaded(second).priceCents(), "the price stays with the procurement");
        assertEquals(9_000L, reloaded(first).priceCents(), "the procurement left takes the whole amount");

        procurementInvoices.link(keeperSession, reloaded(first), invoiceId);
        assertNull(reloaded(first).reimbursementId(), "naming an invoice lets the reimbursement go");
        assertEquals(10_000L, reloaded(first).priceCents());
    }

    /**
     * A procurement ordered against a budget counts its price as ordered there. Once an invoice is named, the open rest
     * of the invoice counts instead, shared out by the prices of its procurements, and what was paid on it is a booking
     * the budget uses. Once the invoice is cancelled, the price counts again less its share of what was paid. A planned
     * procurement and one a reimbursement paid for count nothing, and what is ordered comes off what is left of the plan.
     */
    @Test
    void orderedProcurementsCountAgainstTheirBudgetOnce() {
        var ordered =
                categories.create(station.id(), new CategoryDraft(null, "Bestellt F7", CategoryDirection.EXPENSE));
        var payDay = LocalDate.of(2026, 5, 4);
        int year = new FinanceCategoryRepository()
                .settings(station.id())
                .yearOf(payDay)
                .year();
        var budget = new FinanceBudgetRepository()
                .create(
                        station.id(),
                        new BudgetDraft(ordered.id(), account.id(), null, "Bestellt", year, 100_000, 0, null));
        var helmets = inventoryRepo.create(station.id(), "Helme F7", InventoryType.INTERNAL, false);
        var byHand = orderedAgainst(helmets.id(), budget.id(), 2_000L);
        var planned = procurementRepo.create(station.id(), helmets.id(), null, null, null, null, null, null);
        procurementRepo.setPrice(planned.id(), 5_000L);
        procurementRepo.setBudget(planned.id(), budget.id());
        var reimbursed = orderedAgainst(helmets.id(), budget.id(), 7_000L);
        procurementRepo.setReimbursement(reimbursed.id(), reimbursementRow(7_000L));
        var invoiced = orderedAgainst(helmets.id(), budget.id(), null);
        var withoutBudget = procurementRepo.create(station.id(), helmets.id(), null, null, null, null, null, null);
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession),
                        upload(keeperSession),
                        draft(account.id(), ordered.id(), 10_000L)));
        procurementInvoices.link(keeperSession, invoiced, open.invoice().id());
        procurementInvoices.link(keeperSession, withoutBudget, open.invoice().id());

        var before = sideOf(budget.id(), year);
        assertEquals(2_000L + 5_000L, before.orderedCents(), "the price, and half of the open invoice");
        assertEquals(0L, before.usedCents());
        assertEquals(100_000L - 7_000L, before.leftCents());

        payments.pay(keeperSession, open, payDay, 4_000L, null);
        var after = sideOf(budget.id(), year);
        assertEquals(2_000L + 3_000L, after.orderedCents(), "half of what is still open on the invoice");
        assertEquals(4_000L, after.usedCents(), "the payment is booked against the budget");
        assertEquals(100_000L - 4_000L - 5_000L, after.leftCents());
        assertEquals(0L, viewOf(budget.id(), year).income().orderedCents(), "nothing is ordered on the income side");
        assertNull(byHand.invoiceId());

        invoices.setCancelled(
                financeActor(keeperSession),
                invoiceGuards.requireInvoice(keeperSession, open.invoice().id()),
                true);
        var cancelled = sideOf(budget.id(), year);
        assertEquals(
                2_000L + 5_000L - 2_000L,
                cancelled.orderedCents(),
                "a cancelled invoice gives back the price less its share of what was paid");
        assertEquals(4_000L, cancelled.usedCents(), "the payment stays booked against the budget");
    }

    /**
     * A procurement is ordered against a budget the service lets the caller charge; saving the budget it already names
     * keeps it without asking again, so a budget chosen by somebody else or of a year that is over stays, and any other
     * refused budget leaves it as it was.
     */
    @Test
    void aProcurementKeepsItsBudgetWhenSavedAgain() {
        var kept = categories.create(station.id(), new CategoryDraft(null, "Behalten F7", CategoryDirection.EXPENSE));
        var budgetRepo = new FinanceBudgetRepository();
        var past = budgetRepo.create(
                station.id(), new BudgetDraft(kept.id(), account.id(), null, "Alt", 2020, 100, 0, null));
        var other = budgetRepo.create(
                station.id(), new BudgetDraft(kept.id(), account.id(), null, "Neu", 2020, 100, 0, null));
        var lamps = inventoryRepo.create(station.id(), "Lampen F7", InventoryType.INTERNAL, false);
        var order = procurementRepo.create(station.id(), lamps.id(), null, null, null, null, null, null);
        procurementRepo.setBudget(order.id(), past.id());
        var buyer = stationSession(member, StationPermission.INVENTORY_PROCUREMENT);
        when(procurementBudgets.requireProcurementChoice(buyer, other.id()))
                .thenThrow(FinanceRefusal.BUDGET_NOT_HERE.raise());

        procurementInvoices.chooseBudget(buyer, reloaded(order), past.id());
        assertEquals(past.id(), reloaded(order).budgetId());
        verify(procurementBudgets, never()).requireProcurementChoice(buyer, past.id());
        assertRefused(
                FinanceRefusal.BUDGET_NOT_HERE,
                () -> procurementInvoices.chooseBudget(buyer, reloaded(order), other.id()));
        assertEquals(past.id(), reloaded(order).budgetId());
        procurementInvoices.chooseBudget(buyer, reloaded(order), null);
        assertNull(reloaded(order).budgetId());
    }

    private static BudgetSide sideOf(int budgetId, int year) {
        return viewOf(budgetId, year).spending();
    }

    private static BudgetView viewOf(int budgetId, int year) {
        return budgetService.budgets(financeActor(stationSession(keeper)), year).stream()
                .filter(view -> view.budget().id() == budgetId)
                .findFirst()
                .orElseThrow();
    }

    private static Procurement orderedAgainst(int inventoryId, int budgetId, @Nullable Long priceCents) {
        var procurement = procurementRepo.create(station.id(), inventoryId, null, null, null, null, null, null);
        procurementRepo.setOrdered(procurement.id(), keeper.id());
        procurementRepo.setBudget(procurement.id(), budgetId);
        if (priceCents != null) procurementRepo.setPrice(procurement.id(), priceCents);
        return reloaded(procurement);
    }

    /** A reimbursement of the member whose receipt still waits in the inbox, so its own amount counts. */
    private static int reimbursementRow(long amountCents) {
        var receipt = upload(stationSession(keeper));
        return new FinanceReimbursementRepository()
                .create(station.id(), member.id(), receipt.invoice().id(), "Westen", amountCents, null);
    }

    /**
     * A cancelled invoice, the receipt of a reimbursement and an invoice of another station are never named; an
     * outgoing or inbox invoice is refused as well (see the hand-in test).
     */
    @Test
    void onlyAnOpenOrPaidPurchaseOfTheStationIsNamed() {
        var gloves = inventoryRepo.create(station.id(), "Handschuhe A10", InventoryType.INTERNAL, false);
        var order = procurementRepo.create(station.id(), gloves.id(), null, null, null, null, null, null);
        var cancelled = invoices.setCancelled(financeActor(stationSession(keeper)), openInvoice(5_000L), true);
        assertRefused(
                FinanceRefusal.INVOICE_NOT_LINKABLE,
                () -> procurementInvoices.link(
                        stationSession(keeper), order, cancelled.invoice().id()));

        var receipt = openInvoice(4_000L);
        var reimbursementRepo = new FinanceReimbursementRepository();
        reimbursementRepo.assign(
                reimbursementRepo.create(
                        station.id(), member.id(), receipt.invoice().id(), "Auslage", 4_000L, null),
                account.id(),
                new FinanceFundRepository()
                        .findByAccount(account.id())
                        .getFirst()
                        .id());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_LINKABLE,
                () -> procurementInvoices.link(
                        stationSession(keeper), order, receipt.invoice().id()));

        var elsewhere = stationRepo.create("Other Station A10");
        try {
            var document = documents.storeInvoice(
                    elsewhere.id(), "Fremd", "fremd.pdf", "application/pdf", PDF, Uploader.nobody());
            var foreign =
                    invoiceRepo.create(elsewhere.id(), document.id(), InvoiceDirection.INCOMING, null, null, null);
            assertRefused(
                    FinanceRefusal.INVOICE_NOT_HERE,
                    () -> procurementInvoices.link(stationSession(keeper), order, foreign.id()));
        } finally {
            stationRepo.delete(elsewhere.id());
        }
        assertNull(reloaded(order).invoiceId());
    }

    /**
     * A procurement moved to another invoice leaves its old invoice shared out again among the procurements left there,
     * and a bookkeeper changing the amount of an invoice out of the inbox prices its procurements again.
     */
    @Test
    void aMovedProcurementAndAChangedAmountShareTheInvoicesAgain() {
        var hoods = inventoryRepo.create(station.id(), "Hauben A10", InventoryType.INTERNAL, false);
        var first = procurementRepo.create(station.id(), hoods.id(), null, null, null, null, null, null);
        var second = procurementRepo.create(station.id(), hoods.id(), null, null, null, null, null, null);
        var before = openInvoice(6_000L);
        var after = openInvoice(1_000L);
        procurementInvoices.link(stationSession(keeper), first, before.invoice().id());
        procurementInvoices.link(
                stationSession(keeper), second, before.invoice().id());
        assertEquals(3000L, reloaded(first).priceCents());

        procurementInvoices.link(
                stationSession(keeper), reloaded(second), after.invoice().id());
        assertEquals(6000L, reloaded(first).priceCents(), "the procurement left on the old invoice takes all of it");
        assertEquals(1000L, reloaded(second).priceCents());

        invoices.update(
                financeActor(stationSession(keeper)),
                invoiceGuards.requireInvoice(
                        stationSession(keeper), before.invoice().id()),
                draft(account.id(), gear.id(), 7_500L));
        assertEquals(7500L, reloaded(first).priceCents(), "a changed amount prices the procurement again");
    }

    /**
     * The invoice's page offers exactly what each reader may do, and what it leaves out is refused: whoever keeps the
     * books edits, lets out, pays, cancels, reopens and deletes; a sorter of the inbox without books edits and
     * deletes but lets nothing out; a viewer does nothing; a paid invoice within its retention takes nothing.
     */
    @Test
    void theDetailOffersWhatEachReaderMayDo() {
        var keeperSession = stationSession(keeper);
        var sorter = stationSession(
                stationMemberRepo.create(
                        station.id(),
                        accountRepo
                                .create("invoice-sorter@test.com", "Sina", "Sorter")
                                .id()),
                StationPermission.FINANCE_MANAGER);
        var inbox = upload(keeperSession);
        assertEquals(InvoiceOrigin.UPLOADED, inbox.origin());
        assertNull(inbox.issued());
        assertEquals(
                List.of(InvoiceAction.EDIT, InvoiceAction.APPROVE, InvoiceAction.DELETE),
                actionsOf(keeperSession, inbox));
        assertEquals(List.of(InvoiceAction.EDIT, InvoiceAction.DELETE), actionsOf(sorter, inbox));

        var open = openInvoice(1_000L);
        assertEquals(
                List.of(InvoiceAction.EDIT, InvoiceAction.PAY, InvoiceAction.CANCEL, InvoiceAction.DELETE),
                actionsOf(keeperSession, open));
        assertEquals(List.of(), actionsOf(stationSession(viewer), open));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.setCancelled(financeActor(stationSession(viewer)), open, true));

        var cancelled = invoices.setCancelled(financeActor(keeperSession), open, true);
        assertEquals(List.of(InvoiceAction.EDIT, InvoiceAction.REOPEN, InvoiceAction.DELETE), cancelled.actions());

        var paying = openInvoice(500L);
        payments.pay(keeperSession, paying, LocalDate.of(2026, 3, 1), null, null);
        var paid = invoiceGuards.requireInvoice(keeperSession, paying.invoice().id());
        assertEquals(List.of(), actionsOf(keeperSession, paid));
        assertRefused(FinanceRefusal.INVOICE_RETAINED, () -> invoices.delete(financeActor(keeperSession), paid));
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.update(financeActor(keeperSession), paid, draft(account.id(), gear.id(), 500L)));
    }

    /** Another member's receipt is changed and let out through its reimbursement only; an open one is still paid. */
    @Test
    void aReceiptOffersNoEditingOrApproving() {
        var keeperSession = stationSession(keeper);
        var reimbursementRepo = new FinanceReimbursementRepository();
        var inbox = invoices.update(
                financeActor(keeperSession), upload(keeperSession), draft(account.id(), gear.id(), 1_200L));
        int inboxReimbursement = reimbursementRepo.create(
                station.id(), member.id(), inbox.invoice().id(), "Ausgelegt", 1_200L, null);
        reimbursementRepo.assign(
                inboxReimbursement, account.id(), inbox.invoice().fundId());
        assertEquals(List.of(), actionsOf(keeperSession, inbox));

        var open = openInvoice(1_300L);
        int openReimbursement = reimbursementRepo.create(
                station.id(), member.id(), open.invoice().id(), "Ausgelegt", 1_300L, null);
        reimbursementRepo.assign(openReimbursement, account.id(), open.invoice().fundId());
        assertEquals(List.of(InvoiceAction.PAY), actionsOf(keeperSession, open));
        assertEquals(
                InvoiceOrigin.RECEIPT,
                invoiceGuards.requireInvoice(keeperSession, open.invoice().id()).origin());
    }

    /**
     * A paid invoice past its retention offers deleting it, and deleting it takes its claim and the link of its
     * payment, while the booking stays.
     */
    @Test
    void aPaidInvoicePastItsRetentionIsDeleted() {
        var keeperSession = stationSession(keeper);
        var open = openInvoice(800L);
        var booking = payments.pay(keeperSession, open, LocalDate.of(2014, 3, 1), null, null);
        var paid = invoiceGuards.requireInvoice(keeperSession, open.invoice().id());
        int claimId = paid.invoice().claimId();
        assertEquals(List.of(InvoiceAction.DELETE), actionsOf(keeperSession, paid));

        invoices.delete(financeActor(keeperSession), paid);

        var claims = new FinanceClaimRepository();
        assertTrue(claims.findById(claimId).isEmpty());
        assertTrue(claims.paymentLines(List.of(claimId)).isEmpty());
        assertTrue(bookingRepo.findById(booking.id()).isPresent());
    }

    private static List<InvoiceAction> actionsOf(StationSession session, InvoiceView view) {
        return invoices.findReadable(financeActor(session), view.invoice().id())
                .map(InvoiceView::actions)
                .orElse(List.of());
    }

    private static InvoiceView openInvoice(long amountCents) {
        return invoices.approve(
                financeActor(stationSession(keeper)),
                invoices.update(
                        financeActor(stationSession(keeper)),
                        upload(stationSession(keeper)),
                        draft(account.id(), gear.id(), amountCents)));
    }

    private static Procurement reloaded(Procurement procurement) {
        return procurementRepo.findById(procurement.id()).orElseThrow();
    }

    private static InvoiceView upload(StationSession session) {
        return invoices.upload(
                financeActor(session),
                null,
                null,
                invoices.requestFile(session.stationId(), TestUploads.of("rechnung.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
    }

    private static InvoiceDraft draft(Integer accountId, Integer categoryId, Long amount) {
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                accountId,
                categoryId,
                null,
                null,
                "Lieferant",
                "4711",
                null,
                null,
                amount,
                null,
                null,
                null);
    }

    private static List<Integer> ids(StationSession session) {
        return invoices.invoices(session).stream()
                .map(view -> view.invoice().id())
                .toList();
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}
