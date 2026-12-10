/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.contract.Acting;
import dev.chojo.ember.feature.federation.contract.FederationActor;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.PathParams;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingAction;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimAction;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.DuesEntryAction;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceAction;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.entity.StatementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.route.FinanceClaimRoutes.ClaimPaymentRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimEntry;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSync;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFund;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A support association keeps the youth group's account and shares it with the youth group's station, which picks
 * its own people to read it or keep its books; and it gives the youth group a budget to look after.
 */
class FinanceFederationTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final LocalDate DAY =
            LocalDate.now().getDayOfYear() > 3 ? LocalDate.now().minusDays(2) : LocalDate.now();

    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static FederationTestTransport transport;
    private static FinanceShareService shares;
    private static FinancePartnerService partnerService;
    private static FederatedFinanceService federated;
    private static FinanceBookingService bookingService;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;
    private static FinanceBudgetService budgets;
    private static final FinanceShareRepository shareRepo = new FinanceShareRepository();
    private static FinancePartnerClaimService partnerClaims;
    private static FinanceCollectedService collectedService;
    private static final FinanceAddressBookRepository addressBook = new FinanceAddressBookRepository();

    private static Station association;
    private static Station youth;
    private static Account treasurerAccount;
    private static Account wardenAccount;
    private static Account auditorAccount;
    private static StationMember treasurer;
    private static StationMember warden;
    private static StationMember auditor;
    private static FinanceAccount youthAccount;
    private static FinanceHolder holder;
    private static FinanceCategory gear;
    private static FinanceCategory income;
    private static final String MAPPING =
            "{\"dateColumn\":\"Tag\",\"amountColumn\":\"Betrag\",\"purposeColumn\":\"Zweck\",\"nameColumn\":\"Name\","
                    + "\"ibanColumn\":\"IBAN\"}";
    private static FinanceInvoiceService invoices;
    private static FinanceDuesService duesService;
    private static FinanceDuesGuards duesGuards;
    private static FinanceStatementService statementService;
    private static FinanceFederationServer server;
    private static FinanceInboxArrivals arrivals;
    private static FinanceDocumentService documentService;
    private static ForwardedFinanceCalls forwarded;
    private static final FinanceYearRepository yearRepo = new FinanceYearRepository();
    private static FinanceInvoicePaymentService payments;
    private static final FinanceReimbursementRepository reimbursementRepo = new FinanceReimbursementRepository();

    @BeforeAll
    static void setup() {
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        transport = new FederationTestTransport(mock(FederationHttpClient.class), federationRepo, stationRepo);
        var accounts = new FinanceAccountRepository();
        var bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var invoiceRepo = new FinanceInvoiceRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        var documents = newDocumentService();
        bookingService = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        var reimbursements = new FinanceReimbursementRepository();
        var eventBus = new DomainEventBus(Set.of());
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(invoiceRepo, accounts, categoryRepo, documents, new InvoiceFileReader(), addressBook),
                reimbursements,
                new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService),
                eventBus,
                financeChanges(),
                new FinanceBookingRepository());
        payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                documents,
                new PaidStamp(),
                stationRepo,
                reimbursements,
                eventBus,
                claimService(bookingService));
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                accounts,
                bookingRepo,
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        var addressBookService = new FinanceAddressBookService(
                addressBook, access, new PaymentCodeService(), financeChanges(), new DomainEventBus(Set.of()));
        var duesRepo = new FinanceDuesRepository();
        collectedService = new FinanceCollectedService(
                duesRepo,
                new FinancePartnerRepository(),
                federationRepo,
                federationService,
                transport.transport(),
                eventBus,
                Runnable::run);
        duesService = new FinanceDuesService(
                duesRepo,
                invoiceRepo,
                access,
                accounts,
                new FinanceHolderRepository(),
                categoryRepo,
                bookingService,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                eventBus,
                new FinancePartnerRepository(),
                new FinanceDuesFeeRepository(),
                collectedService,
                financeChanges(),
                claimService(bookingService));
        duesGuards = new FinanceDuesGuards(duesService, new FinanceDuesRepository());
        var statementRepo = new FinanceStatementRepository();
        partnerClaims = partnerClaims(bookingService, transport.transport());
        statementService = new FinanceStatementService(
                statementRepo,
                bookingRepo,
                bookingService,
                new StatementSuggestions(statementRepo, addressBook, payees, categoryRepo),
                partnerClaims,
                financeChanges(),
                new FinanceClaimRepository(),
                claimPayments(invoices, payments, duesService, partnerClaims));
        var years = new FinanceYearService(
                yearRepo, bookingRepo, accounts, bookingService, categoryRepo, access, stationRepo, memberNameResolver);
        documentService = mock(FinanceDocumentService.class);
        var reports = new FinanceYearReportService(
                bookingService,
                years,
                bookingRepo,
                categoryRepo,
                new FinanceBudgetRepository(),
                new FinanceHolderRepository(),
                invoiceRepo,
                payments,
                reimbursements,
                new FinanceDocumentRepository(),
                documentService,
                stationRepo,
                newStationLogoService(),
                new Api(),
                new FinanceChangeRepository());
        arrivals = mock(FinanceInboxArrivals.class);
        server = new FinanceFederationServer(
                shareRepo,
                federationService,
                stationRepo,
                categories,
                bookingService,
                bookingRepo,
                invoices,
                payments,
                budgets,
                addressBook,
                addressBookService,
                newStationMemberService(null, null),
                duesService,
                statementService,
                statementRepo,
                years,
                reports,
                documentService,
                partnerClaims,
                claimPayments(invoices, payments, duesService, partnerClaims),
                collectedService,
                new FinanceHolderRepository(),
                invoicePaymentCodes(),
                mock(ForwardedReimbursements.class),
                arrivals,
                new FinanceFundRepository());
        transport.serve(server);
        shares = new FinanceShareService(
                shareRepo, federationService, stationRepo, financeChanges(), () -> mock(ForwardedReimbursements.class));
        partnerService = new FinancePartnerService(
                new FinancePartnerRepository(),
                federationService,
                new FederationFanout(new TaskScheduler()),
                transport.transport(),
                restrictionService,
                stationRepo);
        federated = new FederatedFinanceService(partnerService, transport.transport());
        forwarded = new ForwardedFinanceCalls(federated);
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());

        association = stationRepo.create("Förderverein Finanzen");
        youth = stationRepo.create("Jugendfeuerwehr Finanzen");
        treasurerAccount = accountRepo.create("fed-treasurer@test.com", "Tanja", "Kasse");
        wardenAccount = accountRepo.create("fed-warden@test.com", "Wolf", "Wart");
        auditorAccount = accountRepo.create("fed-auditor@test.com", "Anke", "Prüfer");
        treasurer = stationMemberRepo.create(association.id(), treasurerAccount.id());
        warden = stationMemberRepo.create(youth.id(), wardenAccount.id());
        auditor = stationMemberRepo.create(youth.id(), auditorAccount.id());
        holder = setup.createHolder(
                association.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        gear = categories.create(association.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        income = categories.create(association.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(association.id());
        stationRepo.delete(youth.id());
        accountRepo.delete(treasurerAccount.id());
        accountRepo.delete(wardenAccount.id());
        accountRepo.delete(auditorAccount.id());
    }

    @BeforeEach
    void pair() {
        youthAccount = setup.createAccount(
                        association.id(),
                        new AccountDraft(
                                holder.id(),
                                "Konto Jugend " + System.nanoTime(),
                                AccountKind.CASH,
                                null,
                                null,
                                null,
                                false),
                        only(treasurer),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        bookingService.create(
                stationSession(treasurer),
                new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER),
                new BookingDraft(DAY, -1500, gear.id(), null, null, "Händler", "Zelte"));
        var keyPair = federationService.generateKeyPair();
        federationService.acceptInvite(
                association.id(), youth.id(), federationService.encodePublicKey(keyPair), null, null);
    }

    @AfterEach
    void unpair() {
        for (var p : federationService.findPartners(association.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(youth.id())) federationRepo.deletePartner(p.id());
    }

    /**
     * On an account shared whole, the partner's bookkeeper reads its funds and books or rebooks on the fund they choose;
     * an archived fund and a fund of another account are refused, and a reader of the share reads no funds.
     */
    @Test
    void aPartnerBookkeeperChoosesTheFundOfAWholeAccount() {
        switchOn();
        var fundRepo = new FinanceFundRepository();
        var first = fundRepo.findByAccount(youthAccount.id()).getFirst();
        var camp = fundRepo.create(youthAccount.id(), holder.id(), "Zeltlager", 0);
        var closed = fundRepo.create(youthAccount.id(), holder.id(), "Alt", 0);
        fundRepo.setArchived(closed.id(), true);
        var foreign = setup.createAccount(
                        association.id(),
                        new AccountDraft(
                                holder.id(),
                                "Konto fremd " + System.nanoTime(),
                                AccountKind.CASH,
                                null,
                                null,
                                null,
                                false),
                        only(treasurer),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var foreignFund = fundRepo.findByAccount(foreign.id()).getFirst();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id()).getFirst();
        partnerService.setRoles(youth.id(), shared.id(), only(warden), only(auditor));
        var uid = shared.accountUid();
        var stationUid = association.uid();
        var session = stationSession(warden);

        assertEquals(
                List.of(first.id(), camp.id(), closed.id()),
                forwarded.funds(session, stationUid, uid).stream()
                        .map(RemoteFund::id)
                        .toList());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forwarded.funds(stationSession(auditor), stationUid, uid));
        var booked = forwarded.book(session, stationUid, uid, onFund(-250, camp.id()));
        assertEquals(camp.id(), booked.fundId());
        assertEquals(
                first.id(),
                forwarded
                        .rebook(session, stationUid, uid, booked.id(), onFund(-250, first.id()))
                        .fundId());
        assertEquals(
                first.id(),
                forwarded.book(session, stationUid, uid, booking(-100)).fundId());
        assertRefused(
                FinanceRefusal.FUND_ARCHIVED, () -> forwarded.book(session, stationUid, uid, onFund(-90, closed.id())));
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> forwarded.book(session, stationUid, uid, onFund(-90, foreignFund.id())));
    }

    /** A new pair shares no finances: the capability starts switched off, and nothing can be shared yet. */
    @Test
    void aNewPairSharesNoFinances() {
        var partner = associationSide();
        assertFalse(federationService.hasCapability(partner, CapabilityType.FINANCE_SHARE, Direction.EXPORT));
        assertTrue(shares.partners(association.id()).isEmpty());
        assertRefused(
                FinanceRefusal.SHARE_CAPABILITY_OFF,
                () -> shares.share(youthAccount, partner.id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR));
    }

    /**
     * Shared as viewer, the account reaches only the people the youth station names: they read its bookings and
     * summary, but book nothing and see no payee data. Unsharing ends the access at once.
     */
    @Test
    void aViewerShareIsReadByThePeopleThePartnerNames() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        assertEquals(1, shared.size());
        assertTrue(federated.accounts(stationSession(auditor)).isEmpty());

        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();

        var reached = federated.accounts(stationSession(warden));
        assertEquals(1, reached.size());
        assertFalse(reached.getFirst().readable().access().books());
        assertEquals(
                1,
                forwarded
                        .bookings(stationSession(auditor), stationUid, uid, null)
                        .size());
        assertEquals(
                1500,
                forwarded
                        .summary(stationSession(auditor), stationUid, uid, null)
                        .expenseCents());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forwarded.book(stationSession(warden), stationUid, uid, booking(-200)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forwarded.memberBanks(stationSession(warden), stationUid, uid));
        transport.assertParity(youthSide(), RemoteFinanceRoutes.LIST_ACCOUNTS.at(), null, RemoteFinanceAccount.class);

        shares.unshare(youthAccount, associationSide().id(), SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.SHARED_ACCOUNT_NOT_HERE,
                () -> forwarded.bookings(stationSession(auditor), stationUid, uid, null));
    }

    /**
     * Shared as manager, the youth's bookkeeper books, files and pays an invoice and reads the payee data; every
     * write is recorded at the association with the youth station and the person. The bookkeeper is offered what
     * they may do with the invoice and the bookings; a reader of the share is offered nothing. On the shared account, which has
     * one fund, an opening without an amount keeps the balance. Switching the finances off
     * ends the access.
     */
    @Test
    void aManagerShareIsKeptByThePartnersBookkeepers() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();
        var session = stationSession(warden);

        var booked = forwarded.book(session, stationUid, uid, booking(-250));
        assertEquals(youthAccount.id(), booked.accountId());
        assertNull(booked.createdBy());
        assertTrue(forwarded.counterparties(session, stationUid, uid).isEmpty());
        assertTrue(forwarded.memberBanks(session, stationUid, uid).isEmpty());

        clearInvocations(arrivals);
        var invoice = federated.upload(
                session,
                stationUid,
                uid,
                TestUploads.of("rechnung.pdf", "application/pdf", PDF),
                null,
                InvoiceDirection.INCOMING);
        verify(arrivals).arrived(association.id(), null);
        var filled = forwarded.changeInvoice(
                session,
                stationUid,
                uid,
                invoice.invoice().id(),
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        null,
                        gear.id(),
                        null,
                        null,
                        "Zeltverleih",
                        "Z-1",
                        null,
                        null,
                        9000L,
                        null,
                        null,
                        null));
        assertEquals(youthAccount.id(), filled.invoice().accountId());
        forwarded.approve(session, stationUid, uid, invoice.invoice().id());
        assertTrue(forwarded
                .invoice(session, stationUid, uid, invoice.invoice().id())
                .actions()
                .contains(InvoiceAction.PAY));
        assertEquals(
                List.of(),
                forwarded
                        .invoice(
                                stationSession(auditor),
                                stationUid,
                                uid,
                                invoice.invoice().id())
                        .actions());
        var keptLine = forwarded.bookings(session, stationUid, uid, null).stream()
                .filter(line -> line.booking().id() == booked.id())
                .findFirst()
                .orElseThrow();
        assertEquals(List.of(BookingAction.EDIT, BookingAction.DELETE), keptLine.actions());
        assertTrue(forwarded.bookings(stationSession(auditor), stationUid, uid, null).stream()
                .allMatch(line -> line.actions().isEmpty()));
        forwarded.pay(session, stationUid, uid, invoice.invoice().id(), DAY, null);
        assertEquals(
                InvoiceStatus.PAID,
                forwarded
                        .invoice(
                                stationSession(auditor),
                                stationUid,
                                uid,
                                invoice.invoice().id())
                        .invoice()
                        .status());
        assertEquals(
                PDF.length,
                forwarded
                        .invoiceFile(
                                stationSession(auditor),
                                stationUid,
                                uid,
                                invoice.invoice().id(),
                                true)
                        .data()
                        .length);

        var activity = partnerChangesOnYouthAccount();
        assertTrue(activity.stream()
                .anyMatch(
                        entry -> entry.subject() == ChangeSubject.INVOICE && entry.action() == ChangeAction.APPROVED));
        assertTrue(activity.stream()
                .anyMatch(entry -> entry.subject() == ChangeSubject.BOOKING && entry.action() == ChangeAction.CREATED));
        assertTrue(
                activity.stream()
                        .allMatch(entry -> entry.actorName().equals("Session Holder")
                                && entry.partnerName().equals(youth.name())),
                () -> activity.toString());
        forwarded.unbook(session, stationUid, uid, booked.id());
        assertEquals(
                7_000, forwarded.opening(session, stationUid, uid, null, 7_000L).balanceCents());
        assertEquals(
                7_000, forwarded.opening(session, stationUid, uid, null, null).balanceCents());

        federationRepo.upsertCapability(associationSide().id(), CapabilityType.FINANCE_SHARE, Direction.EXPORT, false);
        assertRefused(
                FinanceRefusal.FINANCE_NOT_SHARED,
                () -> forwarded.bookings(stationSession(auditor), stationUid, uid, null));
    }

    /**
     * A fund shared on its own reaches the partner as one account under the account's and the fund's name. Its
     * bookkeepers book onto that fund and see only its bookings; a booking of another fund, the statements and the
     * documents of the whole account stay out of reach, and unsharing the fund ends the access.
     */
    @Test
    void aFundSharedOnItsOwnReachesOnlyThatFund() {
        switchOn();
        var fundRepo = new FinanceFundRepository();
        var first = fundRepo.findByAccount(youthAccount.id()).getFirst();
        var camp = fundRepo.create(youthAccount.id(), holder.id(), "Zeltlager", 0);
        var elsewhere = bookingService.create(
                stationSession(treasurer),
                new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER),
                new BookingDraft(DAY, -800, gear.id(), null, null, "Händler", "Werkzeug"));
        shares.shareFund(association.id(), camp, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        assertEquals(1, shared.size());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), RestrictionAudience.empty());
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();
        var session = stationSession(warden);

        var seen = federated.accounts(session).getFirst();
        assertEquals(
                youthAccount.name() + " · Zeltlager", seen.readable().account().name());
        assertEquals(camp.id(), seen.readable().fundId());
        assertEquals(0, forwarded.summary(session, stationUid, uid, null).balanceCents());

        assertEquals(
                List.of(camp.id()),
                forwarded.funds(session, stationUid, uid).stream()
                        .map(RemoteFund::id)
                        .toList());
        var booked = forwarded.book(session, stationUid, uid, onFund(-250, first.id()));
        assertEquals(camp.id(), booked.fundId());
        assertEquals(
                List.of(booked.id()),
                forwarded.bookings(session, stationUid, uid, null).stream()
                        .map(line -> line.booking().id())
                        .toList());
        assertEquals(-250, forwarded.summary(session, stationUid, uid, null).balanceCents());
        var invoice = federated.upload(
                session,
                stationUid,
                uid,
                TestUploads.of("lager.pdf", "application/pdf", PDF),
                null,
                InvoiceDirection.INCOMING);
        assertEquals(camp.id(), invoice.invoice().fundId());
        var filled = forwarded.changeInvoice(
                session,
                stationUid,
                uid,
                invoice.invoice().id(),
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        null,
                        gear.id(),
                        null,
                        null,
                        "Zeltverleih",
                        "Z-2",
                        null,
                        null,
                        4000L,
                        null,
                        null,
                        null));
        assertEquals(camp.id(), filled.invoice().fundId());
        assertEquals(1, forwarded.invoices(session, stationUid, uid).size());
        assertRefused(
                FinanceRefusal.BOOKING_NOT_HERE, () -> forwarded.unbook(session, stationUid, uid, elsewhere.id()));
        assertRefused(FinanceRefusal.SHARED_FUND_ONLY, () -> forwarded.statements(session, stationUid, uid));
        assertRefused(FinanceRefusal.SHARED_FUND_ONLY, () -> forwarded.documents(session, stationUid, uid));
        assertRefused(
                FinanceRefusal.BOOKING_NOT_HERE,
                () -> forwarded.rebook(session, stationUid, uid, elsewhere.id(), booking(-900)));
        assertRefused(
                FinanceRefusal.SHARED_FUND_ONLY, () -> forwarded.yearState(session, stationUid, uid, DAY.getYear()));
        assertRefused(FinanceRefusal.SHARED_FUND_ONLY, () -> forwarded.opening(session, stationUid, uid, DAY, 0L));

        int otherInvoice = openInvoice(3_300);
        assertTrue(forwarded.invoices(session, stationUid, uid).stream()
                .noneMatch(view -> view.invoice().id() == otherInvoice));
        assertRefused(FinanceRefusal.INVOICE_NOT_HERE, () -> forwarded.invoice(session, stationUid, uid, otherInvoice));
        assertRefused(
                FinanceRefusal.CLAIM_NOT_HERE, () -> forwarded.pay(session, stationUid, uid, otherInvoice, DAY, null));

        var keeper = stationSession(treasurer);
        var otherPlan = duesService.create(
                keeper,
                youthAccount.id(),
                new DuesPlanDraft(
                        income.id(), "Vereinsbeitrag", DAY.getYear(), 3_000L, DAY, List.of(), false, first.id()),
                only(treasurer));
        var campPlan = duesService.create(
                keeper,
                youthAccount.id(),
                new DuesPlanDraft(income.id(), "Lagerbeitrag", DAY.getYear(), 1_200L, DAY, List.of(), false, camp.id()),
                only(treasurer));
        assertEquals(
                List.of(campPlan.id()),
                forwarded.duesPlans(session, stationUid, uid).stream()
                        .map(FinanceDuesPlan::id)
                        .toList());
        assertRefused(
                FinanceRefusal.DUES_PLAN_NOT_HERE,
                () -> forwarded.duesEntries(session, stationUid, uid, otherPlan.id()));

        var manager = stationSession(treasurer, StationPermission.FINANCE_MANAGER);
        var campBudget = budgets.create(
                financeActor(manager),
                new BudgetDraft(gear.id(), youthAccount.id(), null, "Lager", DAY.getYear(), 5_000, 0, null, camp.id()));
        var otherBudget = budgets.create(
                financeActor(manager),
                new BudgetDraft(
                        gear.id(), youthAccount.id(), null, "Verein", DAY.getYear(), 5_000, 0, null, first.id()));
        var asking = new ServingPartner(associationSide(), youth.uid());
        var onAccount = new PathParams(Map.of("accountUid", uid.toString()), Map.of());
        assertRefused(FinanceRefusal.SHARED_FUND_ONLY, () -> server.counterparties(asking, onAccount));
        assertRefused(FinanceRefusal.SHARED_FUND_ONLY, () -> server.memberNames(asking, onAccount));
        assertRefused(FinanceRefusal.SHARED_FUND_ONLY, () -> server.memberBanks(asking, onAccount));
        assertRefused(
                FinanceRefusal.SHARED_FUND_ONLY,
                () -> server.paymentCode(
                        asking, new PathParams(Map.of("accountUid", uid.toString()), Map.of("memberId", "1"))));
        var rental = new FinanceAddressBookRepository()
                .create(
                        association.id(),
                        new CounterpartyDraft("Zeltverleih Fonds", "DE89370400440532013000", null, null, null, null));
        var named = invoices.update(
                financeActor(stationSession(treasurer)),
                filled,
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        youthAccount.id(),
                        gear.id(),
                        rental.id(),
                        null,
                        null,
                        "Z-2",
                        null,
                        null,
                        4000L,
                        null,
                        null,
                        null,
                        camp.id()));
        invoices.approve(financeActor(stationSession(treasurer)), named);
        var code = server.invoicePaymentCode(
                asking,
                new PathParams(
                        Map.of(
                                "accountUid",
                                uid.toString(),
                                "invoiceId",
                                String.valueOf(named.invoice().id())),
                        Map.of("by", "Wolf Wart")));
        assertEquals("image/png", code.mimeType());
        var read = new FinanceChangeRepository()
                .ofSubject(association.id(), ChangeSubject.COUNTERPARTY, rental.id()).stream()
                        .filter(change -> change.action() == ChangeAction.VIEWED)
                        .findFirst()
                        .orElseThrow();
        assertEquals(ChangeActorKind.PARTNER, read.actorKind());
        assertEquals("Wolf Wart", read.actorName());
        assertFalse(read.partnerName().isBlank());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> server.invoicePaymentCode(
                        asking,
                        new PathParams(
                                Map.of("accountUid", uid.toString(), "invoiceId", String.valueOf(otherInvoice)),
                                Map.of())));
        var seenBudgets = server.budgetViews(asking).stream()
                .map(view -> view.budget().id())
                .toList();
        assertTrue(seenBudgets.contains(campBudget.id()), seenBudgets::toString);
        assertFalse(seenBudgets.contains(otherBudget.id()), seenBudgets::toString);
        var tent = bookingService.create(
                stationSession(treasurer),
                new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER),
                new BookingDraft(DAY, -500, gear.id(), null, null, null, "Zelt", camp.id()));
        bookingService.update(
                stationSession(treasurer),
                tent,
                new BookingDraft(DAY, -500, gear.id(), null, null, null, "Zelt für das Lager", camp.id()));
        assertFalse(new FinanceChangeRepository()
                .lateBookingChanges(youthAccount.id(), null, tent.year(), ZoneId.of("Europe/Berlin"))
                .isEmpty());
        var archive = server.yearFile(
                asking,
                new PathParams(
                        Map.of("accountUid", uid.toString(), "year", String.valueOf(DAY.getYear())),
                        Map.of("books", "true")),
                true);
        var archived = entriesOf(Base64.getDecoder().decode(archive.data()));
        assertFalse(archived.isEmpty());
        assertTrue(
                archived.stream().noneMatch(name -> name.contains("Änderungen") || name.contains("Changes")),
                archived::toString);
        budgets.delete(financeActor(manager), campBudget);
        budgets.delete(financeActor(manager), otherBudget);

        shares.unshareFund(association.id(), camp, associationSide().id(), SYSTEM_ACTOR);
        assertRefused(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE, () -> forwarded.bookings(session, stationUid, uid, null));
    }

    /** A fund shared to read only is read by the partner's people and takes no booking from them. */
    @Test
    void aFundSharedToReadTakesNoBookings() {
        switchOn();
        var fundRepo = new FinanceFundRepository();
        var camp = fundRepo.create(youthAccount.id(), holder.id(), "Zeltlager", 0);
        shares.shareFund(association.id(), camp, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();

        assertTrue(forwarded
                .bookings(stationSession(auditor), association.uid(), uid, null)
                .isEmpty());
        assertRefused(
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                () -> server.book(
                        new ServingPartner(associationSide(), youth.uid()),
                        new PathParams(Map.of("accountUid", uid.toString()), Map.of()),
                        bookingRequest(DAY)));
    }

    /**
     * Dues of the youth station collected on the fund the association shares with it: the association expects them
     * by reference, books a statement line carrying one on import onto the fund and reports it back, so the youth
     * station sees the dues paid; an undo there opens them again. The youth station's bookkeeper pays by hand through
     * the share. A reference already carried by the association's own dues on the account is refused, and removing
     * the plan lets the association expect nothing more.
     */
    @Test
    void duesCollectedOnAPartnersFundAreBookedThereAndReportedBack() {
        switchOn();
        var fundRepo = new FinanceFundRepository();
        var camp = fundRepo.create(youthAccount.id(), holder.id(), "Jugendfeuerwehr", 0);
        shares.shareFund(association.id(), camp, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), RestrictionAudience.empty());
        var keeper = stationSession(warden);
        var mirror = shared.getFirst().id();

        var plan = duesService.create(
                keeper,
                new FinanceDuesService.DuesTarget(null, mirror),
                new DuesPlanDraft(income.id(), "Zeltlager", DAY.getYear(), 4_000L, DAY, List.of(), false, null),
                only(auditor));
        assertTrue(plan.collectedByPartner());
        var entry = duesService.entries(keeper, plan).getFirst();
        var onAccount = new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER);
        var expected = copiesOn(youthAccount.id());
        assertEquals(1, expected.size());
        assertEquals(entry.reference(), expected.getFirst().reference());
        assertEquals(camp.id(), expected.getFirst().fundId());
        assertEquals(4_000L, expected.getFirst().amountCents());

        String csv = "Tag;Betrag;Zweck;Name;IBAN\n%s;40,00;%s Zeltlager;Anke Prüfer;\n"
                .formatted(DAY.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")), entry.reference());
        var view = statementService.upload(
                financeActor(stationSession(treasurer)),
                onAccount,
                FinanceStatementService.requestFile(
                        TestUploads.of("auszug.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))),
                null,
                MAPPING,
                false);
        var line = view.lines().getFirst().line();
        assertEquals(StatementOutcome.SETTLED, line.outcome());
        var booking = new FinanceBookingRepository()
                .findById(Objects.requireNonNull(line.bookingId()))
                .orElseThrow();
        assertEquals(camp.id(), booking.fundId());
        assertEquals(income.id(), booking.categoryId());
        var paid = duesGuards.requireEntry(keeper, entry.id());
        assertEquals(DuesStatus.PAID, paid.status());
        assertTrue(duesService.payments(paid).getFirst().reported());
        assertRefused(
                FinanceRefusal.BOOKING_PAYS_EXPECTED, () -> bookingService.delete(stationSession(treasurer), booking));

        partnerClaims.undoCopy(
                SYSTEM_ACTOR,
                onAccount,
                new FinanceClaimRepository()
                        .findCopy(associationSide().id(), entry.id())
                        .orElseThrow(),
                booking.id());
        assertEquals(
                DuesStatus.OPEN, duesGuards.requireEntry(keeper, entry.id()).status());

        var byHand = duesService.pay(keeper, duesGuards.requireEntry(keeper, entry.id()), DAY, 1_000L, null);
        assertEquals(camp.id(), byHand.fundId());
        assertEquals(1_000, duesGuards.requireEntry(keeper, entry.id()).paidCents());
        assertEquals(1_000, copiesOn(youthAccount.id()).getFirst().paidCents());
        assertRefused(FinanceRefusal.DUES_HAVE_PAYMENTS, () -> duesService.delete(keeper, plan));
        duesService.undoPayment(keeper, duesGuards.requireEntry(keeper, entry.id()), byHand.id());
        assertEquals(0, duesGuards.requireEntry(keeper, entry.id()).paidCents());

        var own = duesService.create(
                stationSession(treasurer),
                youthAccount.id(),
                new DuesPlanDraft(income.id(), "Vereinsbeitrag", DAY.getYear(), 3_000L, DAY, List.of()),
                only(treasurer));
        var ownReference =
                duesService.entries(stationSession(treasurer), own).getFirst().reference();
        var clash = partnerClaims.sync(
                associationSide().id(),
                youthAccount,
                camp.id(),
                plan.id(),
                new RemoteClaimSync(
                        income.id(), "Zeltlager", List.of(new RemoteClaimEntry(entry.id(), ownReference, 4_000, ""))));
        assertEquals(List.of(entry.id()), clash.takenEntryIds());
        collectedService.sync(youth.id(), plan.id());
        assertEquals(entry.reference(), copiesOn(youthAccount.id()).getFirst().reference());

        duesService.delete(keeper, plan);
        assertTrue(
                new FinanceClaimRepository().copiesOn(youthAccount.id()).isEmpty(),
                "a removed plan takes its unpaid copies");
    }

    /**
     * Collecting on a partner's account keeps to the share and to the people named for it: a partner's report counts
     * only from the partner the account belongs to and while the finances are imported; the keeping station takes a
     * sync only to keep the books, with an income category and valid references; a member without the books of the
     * shared account neither sees nor sets up such a plan; a statement line is assigned to a partner's copied dues by
     * hand, never over what is missing; and a reference is drawn again only within its own plan.
     */
    @Test
    void collectingKeepsToTheShareAndItsPeople() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), RestrictionAudience.empty());
        var keeper = stationSession(warden);
        var target = new FinanceDuesService.DuesTarget(null, shared.getFirst().id());
        var draft = new DuesPlanDraft(income.id(), "Zeltlager", DAY.getYear(), 4_000L, DAY, List.of(), false, null);

        assertRefused(
                FinanceRefusal.DUES_PLAN_NOT_HERE,
                () -> duesService.create(stationSession(auditor), target, draft, only(auditor)));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_DIRECTION,
                () -> duesService.create(
                        keeper,
                        target,
                        new DuesPlanDraft(gear.id(), "Zeltlager", DAY.getYear(), 4_000L, DAY, List.of(), false, null),
                        only(auditor)));
        var plan = duesService.create(keeper, target, draft, only(auditor));
        assertTrue(duesService.plans(stationSession(auditor)).stream().noneMatch(found -> found.id() == plan.id()));
        var entry = duesService.entries(keeper, plan).getFirst();
        var onAccount = new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER);
        var payment = copiesOn(youthAccount.id()).getFirst();

        var fromYouth = new ServingPartner(youthSide(), association.uid());
        var fromAssociation = new ServingPartner(associationSide(), youth.uid());
        var report = new RemoteCollectedPayment(entry.id(), 999_999, 1_000, DAY, false);
        federationRepo.upsertCapability(associationSide().id(), CapabilityType.FINANCE_SHARE, Direction.IMPORT, true);
        assertRefused(
                FinanceRefusal.COLLECTED_PAYMENT_NOT_HERE, () -> collectedService.report(fromAssociation, report));
        federationRepo.upsertCapability(youthSide().id(), CapabilityType.FINANCE_SHARE, Direction.IMPORT, false);
        assertRefused(FinanceRefusal.FINANCE_NOT_SHARED, () -> collectedService.report(fromYouth, report));
        federationRepo.upsertCapability(youthSide().id(), CapabilityType.FINANCE_SHARE, Direction.IMPORT, true);

        var accountParams = new PathParams(
                Map.of(
                        "accountUid",
                        shareRepo.uidOf(youthAccount.id()).orElseThrow().toString(),
                        "planId",
                        "77"),
                Map.of());
        assertRefused(
                FinanceRefusal.EXPECTED_PAYMENT_INVALID,
                () -> server.syncClaims(
                        fromAssociation,
                        accountParams,
                        new RemoteClaimSync(income.id(), "X", List.of(new RemoteClaimEntry(1, "nope", 100, "")))));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_DIRECTION,
                () -> server.syncClaims(
                        fromAssociation, accountParams, new RemoteClaimSync(gear.id(), "X", List.of())));
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                () -> server.syncClaims(
                        fromAssociation, accountParams, new RemoteClaimSync(income.id(), "X", List.of())));
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);

        String csv = "Tag;Betrag;Zweck;Name;IBAN\n%s;50,00;Lager Anke;Anke Prüfer;\n%s;15,00;Lager Anke;Anke Prüfer;\n"
                .formatted(
                        DAY.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                        DAY.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")));
        var view = statementService.upload(
                financeActor(stationSession(treasurer)),
                onAccount,
                FinanceStatementService.requestFile(
                        TestUploads.of("auszug.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))),
                null,
                MAPPING,
                false);
        var tooMuch = view.lines().getFirst().line();
        var fitting = view.lines().getLast().line();
        assertRefused(
                FinanceRefusal.STATEMENT_CLAIM_MISMATCH,
                () -> statementService.confirm(
                        financeActor(stationSession(treasurer)),
                        view.statement(),
                        List.of(FinanceStatementDecision.settle(tooMuch.id(), payment.id()))));
        var confirmed = statementService.confirm(
                financeActor(stationSession(treasurer)),
                view.statement(),
                List.of(FinanceStatementDecision.settle(fitting.id(), payment.id())));
        var line = confirmed.lines().stream()
                .filter(found -> found.line().id() == fitting.id())
                .findFirst()
                .orElseThrow();
        assertEquals(StatementOutcome.SETTLED, line.line().outcome());
        assertEquals(payment.id(), line.claimId());
        assertEquals(1_500, duesGuards.requireEntry(keeper, entry.id()).paidCents());

        String before = entry.reference();
        new FinanceDuesRepository().redrawReference(plan.id() + 1, entry.id());
        assertEquals(before, duesGuards.requireEntry(keeper, entry.id()).reference());
    }

    /**
     * The receipt of a reimbursement on a shared account is handled by the partner's bookkeepers, a second person
     * even for the association's only bookkeeper who filed it, and stays hidden from the partner's readers.
     */
    @Test
    void aReceiptIsHandledByThePartnersBookkeepersOnly() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();
        var keeper = stationSession(treasurer);
        var inbox = invoices.upload(
                financeActor(keeper),
                null,
                null,
                invoices.requestFile(keeper.stationId(), TestUploads.of("beleg.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        var filled = invoices.update(
                financeActor(keeper),
                inbox,
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        youthAccount.id(),
                        gear.id(),
                        null,
                        treasurer.id(),
                        null,
                        "",
                        null,
                        null,
                        2_380L,
                        null,
                        null,
                        null));
        int receipt = invoices.approve(financeActor(keeper), filled).invoice().id();
        reimbursementRepo.assign(
                reimbursementRepo.create(association.id(), treasurer.id(), receipt, "Handschuhe", 2_380, null),
                youthAccount.id(),
                new FinanceFundRepository()
                        .findByAccount(youthAccount.id())
                        .getFirst()
                        .id());

        assertTrue(forwarded.invoices(stationSession(auditor), stationUid, uid).stream()
                .noneMatch(view -> view.invoice().id() == receipt));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> forwarded.invoice(stationSession(auditor), stationUid, uid, receipt));
        var seen = forwarded.invoices(stationSession(warden), stationUid, uid).stream()
                .filter(view -> view.invoice().id() == receipt)
                .findFirst()
                .orElseThrow();
        assertFalse(seen.ownReceipt());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> payments.pay(
                        keeper,
                        new FinanceInvoiceRepository()
                                .findView(association.id(), receipt)
                                .orElseThrow(),
                        DAY,
                        null,
                        null));

        forwarded.pay(stationSession(warden), stationUid, uid, receipt, DAY, null);
        assertEquals(
                InvoiceStatus.PAID,
                forwarded
                        .invoice(stationSession(warden), stationUid, uid, receipt)
                        .invoice()
                        .status());

        var forReader = forwarded.yearFile(stationSession(auditor), stationUid, uid, DAY.getYear(), true);
        var forKeeper = forwarded.yearFile(stationSession(warden), stationUid, uid, DAY.getYear(), true);
        assertEquals("application/zip", forKeeper.mimeType());
        assertEquals(
                entriesOf(forReader.data()).size() + 1,
                entriesOf(forKeeper.data()).size());
    }

    /**
     * Dues paid into a shared account are kept by the partner's bookkeepers: they read the plans and what each
     * member owes, pay and undo, and every write is recorded. The partner's readers reach none of it.
     */
    @Test
    void duesOnASharedAccountAreKeptByThePartnersBookkeepers() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();
        duesService.create(
                stationSession(treasurer),
                youthAccount.id(),
                new DuesPlanDraft(income.id(), "Jugendbeitrag", DAY.getYear(), 2_400L, DAY, List.of()),
                only(treasurer));
        var session = stationSession(warden);

        var plans = forwarded.duesPlans(session, stationUid, uid);
        assertEquals(1, plans.size());
        var entry = forwarded
                .duesEntries(session, stationUid, uid, plans.getFirst().id())
                .getFirst();
        assertEquals(2_400, entry.amountCents());
        assertEquals(List.of(DuesEntryAction.PAY), entry.actions());
        var booking = forwarded.payDues(session, stationUid, uid, entry.id(), DAY, 1_000L, null);
        var paid = forwarded.duesPayments(session, stationUid, uid, entry.id());
        assertEquals(1, paid.size());
        assertEquals(List.of(ClaimAction.UNDO), paid.getFirst().actions());
        assertRefused(
                FinanceRefusal.DUES_OVERPAID,
                () -> forwarded.payDues(session, stationUid, uid, entry.id(), DAY, 5_000L, null));
        forwarded.undoDues(session, stationUid, uid, entry.id(), booking.id());
        assertTrue(forwarded.duesPayments(session, stationUid, uid, entry.id()).isEmpty());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forwarded.duesPlans(stationSession(auditor), stationUid, uid));

        var actions = partnerChangesOnYouthAccount().stream()
                .filter(change -> change.subject() == ChangeSubject.BOOKING)
                .map(FinanceChange::action)
                .toList();
        assertTrue(actions.contains(ChangeAction.CREATED), actions::toString);
        assertTrue(actions.contains(ChangeAction.DELETED), actions::toString);
    }

    /**
     * The partner's bookkeepers read a bank statement for a shared account, its lines matched to the account's dues,
     * and confirm it at the keeping station, where they also undo the match of a line again; a file above what
     * crosses between stations is refused before it goes.
     */
    @Test
    void statementsOfASharedAccountAreReadByThePartnersBookkeepers() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();
        var plan = duesService.create(
                stationSession(treasurer),
                youthAccount.id(),
                new DuesPlanDraft(income.id(), "Zeltlager", DAY.getYear(), 3_000L, DAY, List.of()),
                only(treasurer));
        var entry = duesService.entries(stationSession(treasurer), plan).getFirst();
        var session = stationSession(warden);
        String csv = "Tag;Betrag;Zweck;Name;IBAN\n%s;30,00;Zeltlager;%s;\n"
                .formatted(DAY.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")), entry.memberName());

        var view = federated.uploadStatement(
                session,
                stationUid,
                uid,
                TestUploads.of("auszug.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                null,
                MAPPING,
                false);
        var line = view.lines().getFirst();
        assertEquals(StatementAction.SETTLE, line.suggestion().action());
        assertEquals(1, forwarded.statements(session, stationUid, uid).size());
        var confirmed = forwarded.confirmStatement(
                session,
                stationUid,
                uid,
                view.statement().id(),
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
        assertEquals(StatementStatus.DONE, confirmed.statement().status());
        assertEquals(
                StatementOutcome.SETTLED, confirmed.lines().getFirst().line().outcome());
        assertEquals(
                List.of(view.statement().id()),
                forwarded.doneStatements(session, stationUid, uid, 10, 0).stream()
                        .map(FinanceStatement::id)
                        .toList());
        assertTrue(forwarded.doneStatements(session, stationUid, uid, 10, 1).isEmpty());
        assertTrue(forwarded.statements(session, stationUid, uid).isEmpty());
        var unmatched = forwarded.unmatchStatementLine(
                session, stationUid, uid, view.statement().id(), line.line().id());
        assertEquals(StatementStatus.OPEN, unmatched.statement().status());
        assertTrue(unmatched.lines().getFirst().line().open());
        assertEquals(
                0,
                duesService.entries(stationSession(treasurer), plan).getFirst().paidCents());
        assertTrue(partnerChangesOnYouthAccount().stream()
                .anyMatch(change ->
                        change.subject() == ChangeSubject.STATEMENT_LINE && change.action() == ChangeAction.UNMATCHED));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forwarded.statements(stationSession(auditor), stationUid, uid));
        assertRefused(
                FinanceRefusal.PARTNER_FILE_TOO_LARGE,
                () -> federated.uploadStatement(
                        session,
                        stationUid,
                        uid,
                        TestUploads.of("gross.csv", "text/csv", new byte[FinanceFederationServer.MAX_FILE_BYTES + 1]),
                        null,
                        MAPPING,
                        false));
        assertTrue(partnerChangesOnYouthAccount().stream()
                .anyMatch(change ->
                        change.subject() == ChangeSubject.STATEMENT && change.action() == ChangeAction.CONFIRMED));
    }

    /**
     * The documents issued on a shared account reach the partner's bookkeepers, asked for that account alone, and
     * none of its readers.
     */
    @Test
    void issuedDocumentsReachOnlyThePartnersBookkeepers() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        when(documentService.documentsOn(any())).thenReturn(List.of());

        assertTrue(forwarded
                .documents(stationSession(warden), association.uid(), uid)
                .isEmpty());
        verify(documentService).documentsOn(argThat(account -> account.id() == youthAccount.id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> forwarded.documents(stationSession(auditor), association.uid(), uid));
    }

    /**
     * The year of a shared account is read by the partner's readers, with its report; closing and reopening it stay
     * with the keeping station, whose close the partner then reads.
     */
    @Test
    void theYearOfASharedAccountIsReadByThePartner() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), only(auditor));
        var uid = shared.getFirst().accountUid();
        var stationUid = association.uid();
        int lastYear = DAY.getYear() - 1;

        var state = forwarded.yearState(stationSession(auditor), stationUid, uid, lastYear);
        assertTrue(state.over());
        assertFalse(state.closed());
        yearRepo.close(youthAccount.id(), lastYear, treasurer.id(), 0);
        assertTrue(forwarded
                .yearState(stationSession(warden), stationUid, uid, lastYear)
                .closed());
        var report = forwarded.yearFile(stationSession(auditor), stationUid, uid, lastYear, false);
        assertEquals("application/pdf", report.mimeType());
        assertTrue(new String(report.data(), 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"));
    }

    /**
     * The receipt of a reimbursement assigned to a shared account but not approved yet shows to no partner, not even
     * one keeping the account's books, since it carries the member's name and file and moves only through the
     * reimbursement; once approved, the partner's bookkeepers see it.
     */
    @Test
    void anUnapprovedReceiptStaysAwayFromThePartner() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var keeper = stationSession(treasurer);
        var inbox = invoices.upload(
                financeActor(keeper),
                null,
                null,
                invoices.requestFile(keeper.stationId(), TestUploads.of("beleg.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        int fund = new FinanceFundRepository()
                .findByAccount(youthAccount.id())
                .getFirst()
                .id();
        int receipt = invoices.update(
                        financeActor(keeper),
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                youthAccount.id(),
                                gear.id(),
                                null,
                                treasurer.id(),
                                null,
                                "",
                                null,
                                null,
                                1_500L,
                                null,
                                null,
                                "Seile",
                                fund))
                .invoice()
                .id();
        reimbursementRepo.assign(
                reimbursementRepo.create(association.id(), treasurer.id(), receipt, "Seile", 1_500, null),
                youthAccount.id(),
                fund);
        var asking = new ServingPartner(associationSide(), youth.uid());
        var withBooks = accountParams(Map.of(), Map.of("books", "true"));

        assertTrue(server.invoiceList(asking, withBooks).stream()
                .noneMatch(view -> view.invoice().id() == receipt));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> server.invoice(
                        asking, accountParams(Map.of("invoiceId", String.valueOf(receipt)), Map.of("books", "true"))));

        new FinanceInvoiceRepository().approve(receipt);
        assertTrue(server.invoiceList(asking, withBooks).stream()
                .anyMatch(view -> view.invoice().id() == receipt));
    }

    /**
     * The keeping station holds every write to the share as it stands now: a write on a share to read is refused,
     * also when the partner's copy still names it a share to keep the books, a reader asking with the books flag on
     * such a share gets no receipts, and a paused pair reaches nothing.
     */
    @Test
    void theKeepingStationHoldsWritesToTheShare() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var receipt = openInvoice(2_000);
        reimbursementRepo.assign(
                reimbursementRepo.create(association.id(), treasurer.id(), receipt, "Zelt", 2_000, null),
                youthAccount.id(),
                new FinanceFundRepository()
                        .findByAccount(youthAccount.id())
                        .getFirst()
                        .id());
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());
        var account = accountParams(Map.of(), Map.of());

        assertRefused(FinanceRefusal.SHARED_ACCOUNT_READ_ONLY, () -> server.book(asking, account, bookingRequest(DAY)));
        var withBooks = accountParams(Map.of(), Map.of("books", "true"));
        assertTrue(server.invoiceList(asking, withBooks).stream()
                .noneMatch(view -> view.invoice().id() == receipt));

        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var shared = partnerService.sharedAccounts(youth.id());
        partnerService.setRoles(youth.id(), shared.getFirst().id(), only(warden), RestrictionAudience.empty());
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.SHARED_ACCOUNT_READ_ONLY,
                () -> forwarded.book(
                        stationSession(warden),
                        association.uid(),
                        shared.getFirst().accountUid(),
                        booking(-100)));

        federationRepo.updatePartnerStatus(associationSide().id(), FederationPartner.FederationStatus.SUSPENDED);
        var paused = new ServingPartner(associationSide(), youth.uid());
        assertRefused(FinanceRefusal.FINANCE_NOT_SHARED, () -> server.invoiceList(paused, account));
    }

    /**
     * A partner's write is held to the books as the keeping station holds its own: a booking into a closed year is
     * refused, a booking a donation receipt confirms stays, and an invoice issued for dues is paid through the dues'
     * claim, never as an invoice of its own.
     */
    @Test
    void partnerWritesKeepTheRulesOfTheBooks() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());
        var account = accountParams(Map.of(), Map.of());
        int lastYear = DAY.getYear() - 1;
        yearRepo.close(youthAccount.id(), lastYear, treasurer.id(), 0);
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> server.book(asking, account, bookingRequest(LocalDate.of(lastYear, 6, 1))));

        var gift = server.book(asking, account, bookingRequest(DAY));
        var documents = newDocumentService();
        var file = documents.storeInvoice(
                association.id(), "SP", "sp.pdf", "application/pdf", PDF, Uploader.member(treasurer.id()));
        var issued = new FinanceDocumentRepository();
        int number = issued.nextNumber(holder.id(), FinanceDocumentKind.DONATION_RECEIPT, DAY.getYear());
        int receipt = issued.create(new FinanceDocumentRepository.Issued(
                association.id(),
                holder.id(),
                FinanceDocumentKind.DONATION_RECEIPT,
                DAY.getYear(),
                number,
                FinanceDocumentKind.DONATION_RECEIPT.reference(DAY.getYear(), number),
                file.id(),
                null,
                null,
                null,
                "Spender",
                "",
                "",
                250,
                DAY,
                "Spende",
                null,
                treasurer.id()));
        issued.addBooking(receipt, gift.id());
        assertRefused(
                FinanceRefusal.BOOKING_CONFIRMED_BY_RECEIPT,
                () -> server.unbook(
                        asking,
                        accountParams(Map.of("bookingId", String.valueOf(gift.id())), Map.of()),
                        new Acting<Void>(wolf(), null)));

        var dues = new FinanceDuesRepository();
        int plan = dues.createPlan(
                association.id(), youthAccount.id(), income.id(), "Beitrag", DAY.getYear(), 3_000, DAY, treasurer.id());
        int entry = dues.createEntry(plan, treasurer.id(), "Tanja Kasse", 3_000).orElseThrow();
        var invoiceFile = documents.storeInvoice(
                association.id(), "RE", "re.pdf", "application/pdf", PDF, Uploader.member(treasurer.id()));
        int duesClaim = new FinanceClaimRepository()
                .findByDuesEntry(entry)
                .orElseThrow()
                .id();
        int duesInvoice = new FinanceInvoiceRepository()
                .createBilling(association.id(), invoiceFile.id(), duesClaim, treasurer.id())
                .id();
        int invoiceNumber = issued.nextNumber(holder.id(), FinanceDocumentKind.INVOICE, DAY.getYear());
        int issuedInvoice = issued.create(new FinanceDocumentRepository.Issued(
                association.id(),
                holder.id(),
                FinanceDocumentKind.INVOICE,
                DAY.getYear(),
                invoiceNumber,
                FinanceDocumentKind.INVOICE.reference(DAY.getYear(), invoiceNumber),
                invoiceFile.id(),
                duesInvoice,
                treasurer.id(),
                null,
                "Tanja Kasse",
                "",
                "",
                3_000,
                DAY,
                "Beitrag",
                null,
                treasurer.id()));
        var actor = new FederationActor(warden.uid(), "Wolf Wart");
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> payments.payOn(
                        new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER),
                        new FinanceInvoiceRepository()
                                .findView(association.id(), duesInvoice)
                                .orElseThrow(),
                        DAY,
                        null,
                        null,
                        ChangeActor.of(stationSession(treasurer))));
        var booking = server.payClaim(
                asking,
                accountParams(Map.of("claimId", String.valueOf(duesClaim)), Map.of()),
                new Acting<>(actor, new ClaimPaymentRequest(DAY, null, null)));
        assertEquals(3_000, booking.amountCents());
        assertEquals(
                InvoiceStatus.PAID,
                new FinanceInvoiceRepository()
                        .findById(duesInvoice)
                        .orElseThrow()
                        .status());
    }

    /** The owners of a budget given to a partner station split it, but never change the given budget itself. */
    @Test
    void aGivenBudgetStaysAsTheKeepingStationSetIt() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var frame = budgets.create(
                financeActor(stationSession(treasurer, StationPermission.FINANCE_MANAGER)),
                new BudgetDraft(gear.id(), youthAccount.id(), null, "Gegeben", DAY.getYear(), 10_000, 0, null));
        shares.give(frame, List.of(associationSide().id()), SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());

        assertRefused(
                FinanceRefusal.BUDGET_NOT_YOURS,
                () -> server.changePart(
                        asking,
                        new PathParams(Map.of("budgetId", String.valueOf(frame.id())), Map.of()),
                        new Acting<>(
                                wolf(),
                                new BudgetDraft(
                                        gear.id(),
                                        youthAccount.id(),
                                        null,
                                        "Gegeben",
                                        DAY.getYear(),
                                        99_000,
                                        0,
                                        null))));
    }

    /**
     * A budget given to a partner station shows only the parts on what the partner reads: a part kept on an account
     * not shared with it stays out of sight and answers as not there, its plan shows as further parts, and its use is
     * left out.
     */
    @Test
    void aGivenBudgetHidesPartsOnAccountsThePartnerDoesNotRead() {
        switchOn();
        var manager = financeActor(stationSession(treasurer, StationPermission.FINANCE_MANAGER));
        var tents = categories.create(
                association.id(), new CategoryDraft(null, "Zelte " + System.nanoTime(), CategoryDirection.EXPENSE));
        var frame = budgets.create(
                manager, new BudgetDraft(tents.id(), null, null, "Rahmen", DAY.getYear(), 10_000, 0, null));
        var hidden = budgets.create(
                manager,
                new BudgetDraft(tents.id(), youthAccount.id(), frame.id(), "Verborgen", DAY.getYear(), 3_000, 0, null));
        shares.give(frame, List.of(associationSide().id()), SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());
        var readable = setup.createAccount(
                        association.id(),
                        new AccountDraft(
                                holder.id(),
                                "Konto Partner " + System.nanoTime(),
                                AccountKind.CASH,
                                null,
                                null,
                                null,
                                false),
                        RestrictionAudience.empty(),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        shares.share(readable, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        Long usedBefore =
                frameOf(server.budgetViews(asking), frame.id()).spending().usedCents();
        var tentOnHidden = bookingService.create(
                stationSession(treasurer),
                new ReadableAccount(youthAccount, AccountAccess.BOOKKEEPER),
                new BookingDraft(DAY, -500, tents.id(), null, null, null, "Zelt"));

        var seen = server.budgetViews(asking);

        var shownFrame = frameOf(seen, frame.id());
        assertTrue(seen.stream().noneMatch(view -> view.budget().id() == hidden.id()), seen::toString);
        assertEquals(3_000, shownFrame.spending().otherPartsCents());
        assertNotNull(usedBefore, "the partner reads the use of a budget on no account");
        assertEquals(usedBefore, shownFrame.spending().usedCents(), "the hidden part's booking is left out");
        assertRefused(
                FinanceRefusal.BUDGET_NOT_HERE,
                () -> server.changePart(
                        asking,
                        new PathParams(Map.of("budgetId", String.valueOf(hidden.id())), Map.of()),
                        new Acting<>(
                                wolf(),
                                new BudgetDraft(
                                        tents.id(),
                                        youthAccount.id(),
                                        frame.id(),
                                        "Verborgen",
                                        DAY.getYear(),
                                        1,
                                        0,
                                        null))));
        var unshared = setup.createAccount(
                        association.id(),
                        new AccountDraft(
                                holder.id(),
                                "Konto fremd " + System.nanoTime(),
                                AccountKind.CASH,
                                null,
                                null,
                                null,
                                false),
                        only(treasurer),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        var direct = bookingService.create(
                stationSession(treasurer),
                new ReadableAccount(unshared, AccountAccess.BOOKKEEPER),
                new BookingDraft(DAY, -200, tents.id(), null, null, null, "Hering"));
        assertNull(
                frameOf(server.budgetViews(asking), frame.id()).spending().usedCents(),
                "money counted on an account the partner does not read withholds the use");
        bookingService.delete(stationSession(treasurer), direct);
        bookingService.delete(stationSession(treasurer), tentOnHidden);
        budgets.delete(manager, hidden);
        budgets.delete(manager, frame);
    }

    /**
     * A budget given on an account the partner does not read still shows the parts the partner sets aside in it, since
     * they stay on the given budget's own account.
     */
    @Test
    void thePartnersOwnPartsOfAGivenBudgetStayInSight() {
        switchOn();
        var manager = financeActor(stationSession(treasurer, StationPermission.FINANCE_MANAGER));
        var frame = budgets.create(
                manager, new BudgetDraft(gear.id(), youthAccount.id(), null, "Gegeben", DAY.getYear(), 8_000, 0, null));
        shares.give(frame, List.of(associationSide().id()), SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());

        var part = server.createPart(
                asking,
                PathParams.NONE,
                new Acting<>(
                        wolf(),
                        new BudgetDraft(
                                gear.id(),
                                youthAccount.id(),
                                frame.id(),
                                "Eigener Teil",
                                DAY.getYear(),
                                2_000,
                                0,
                                null)));

        var views = server.budgetViews(asking);
        assertTrue(views.stream().anyMatch(view -> view.budget().id() == part.id()), views::toString);
        assertEquals(
                0,
                views.stream()
                        .filter(view -> view.budget().id() == frame.id())
                        .findFirst()
                        .orElseThrow()
                        .spending()
                        .otherPartsCents());
        budgets.delete(manager, part);
        budgets.delete(manager, frame);
    }

    /**
     * The owners of the keeping station's budgets never leave it: the partner reads a given budget without the
     * members, groups and tags named as its owners.
     */
    @Test
    void ownersOfTheKeepingStationStayThere() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var frame = budgets.create(
                financeActor(stationSession(treasurer, StationPermission.FINANCE_MANAGER)),
                new BudgetDraft(
                        gear.id(),
                        youthAccount.id(),
                        null,
                        "Mit Verantwortlichen",
                        DAY.getYear(),
                        10_000,
                        0,
                        only(treasurer)));
        shares.give(frame, List.of(associationSide().id()), SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());

        var seen = server.budgetViews(asking).stream()
                .filter(view -> view.budget().id() == frame.id())
                .findFirst()
                .orElseThrow();
        assertTrue(seen.owners().memberIds().isEmpty());
    }

    /** A partner's query parameter that is no number is refused, not answered with a failure. */
    @Test
    void malformedNumbersAreRefused() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var asking = new ServingPartner(associationSide(), youth.uid());
        assertRefused(
                FinanceRefusal.FINANCIAL_YEAR_INVALID,
                () -> server.bookingLines(asking, accountParams(Map.of(), Map.of("year", "zwei"))));
        assertRefused(
                FinanceRefusal.MEMBER_NOT_HERE,
                () -> server.paymentCode(asking, accountParams(Map.of(), Map.of("memberId", "x"))));
    }

    /**
     * A budget given to the youth station is owned by the people the youth station names: they split parts off it
     * on the shared account, and nobody else of the youth station may.
     */
    @Test
    void aGivenBudgetIsOwnedByThePeopleThePartnerNames() {
        switchOn();
        shares.share(youthAccount, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);
        partnerService.setRoles(
                youth.id(),
                partnerService.sharedAccounts(youth.id()).getFirst().id(),
                RestrictionAudience.empty(),
                only(warden));
        var frame = budgets.create(
                financeActor(stationSession(treasurer, StationPermission.FINANCE_MANAGER)),
                new BudgetDraft(gear.id(), youthAccount.id(), null, "Jugend", DAY.getYear(), 10_000, 0, null));
        shares.give(frame, List.of(associationSide().id()), SYSTEM_ACTOR);
        var given = partnerService.givenBudgets(youth.id());
        assertEquals(1, given.size());
        partnerService.setOwners(youth.id(), given.getFirst().id(), only(warden));

        var seen = federated.budgets(stationSession(warden));
        assertEquals(1, seen.size());
        var view = seen.getFirst().budgets().getFirst();
        assertTrue(view.maySplit());
        assertEquals(1500L, view.spending().usedCents());

        var part = federated.createPart(
                stationSession(warden),
                association.uid(),
                new BudgetDraft(gear.id(), youthAccount.id(), frame.id(), "Zeltlager", DAY.getYear(), 4_000, 0, null));
        assertEquals(frame.id(), part.parentId());
        assertRefused(
                FinanceRefusal.BUDGET_NOT_YOURS,
                () -> federated.removePart(stationSession(auditor), association.uid(), part.id()));
        assertRefused(
                FinanceRefusal.BUDGET_PARTS_EXCEED,
                () -> federated.createPart(
                        stationSession(warden),
                        association.uid(),
                        new BudgetDraft(
                                gear.id(), youthAccount.id(), frame.id(), "Zu viel", DAY.getYear(), 7_000, 0, null)));
        federated.removePart(stationSession(warden), association.uid(), part.id());
        assertTrue(financeChanges().ofSubject(association.id(), ChangeSubject.BUDGET, part.id()).stream()
                .anyMatch(change ->
                        change.action() == ChangeAction.DELETED && change.actorKind() == ChangeActorKind.PARTNER));
        budgets.delete(financeActor(stationSession(treasurer, StationPermission.FINANCE_MANAGER)), frame);
    }

    private PathParams accountParams(Map<String, String> more, Map<String, String> query) {
        var path = new java.util.HashMap<String, String>(more);
        path.put("accountUid", shareRepo.uidOf(youthAccount.id()).orElseThrow().toString());
        return new PathParams(path, query);
    }

    private static Acting<BookingDraft> bookingRequest(LocalDate day) {
        return new Acting<>(wolf(), new BookingDraft(day, -250, gear.id(), null, null, "Spender", "Spende"));
    }

    private static FederationActor wolf() {
        return new FederationActor(warden.uid(), "Wolf Wart");
    }

    /** An open invoice on the youth account, approved by the association's treasurer. */
    private static int openInvoice(long cents) {
        var keeper = stationSession(treasurer);
        var inbox = invoices.upload(
                financeActor(keeper),
                null,
                null,
                invoices.requestFile(keeper.stationId(), TestUploads.of("rechnung.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        var filled = invoices.update(
                financeActor(keeper),
                inbox,
                new InvoiceDraft(
                        InvoiceDirection.INCOMING,
                        youthAccount.id(),
                        gear.id(),
                        null,
                        null,
                        "Händler",
                        "R-" + cents,
                        null,
                        null,
                        cents,
                        null,
                        null,
                        null));
        return invoices.approve(financeActor(keeper), filled).invoice().id();
    }

    private static List<String> entriesOf(byte[] zip) {
        var names = new java.util.ArrayList<String>();
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) names.add(entry.getName());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return names;
    }

    private static void switchOn() {
        federationRepo.upsertCapability(associationSide().id(), CapabilityType.FINANCE_SHARE, Direction.EXPORT, true);
        federationRepo.upsertCapability(youthSide().id(), CapabilityType.FINANCE_SHARE, Direction.IMPORT, true);
    }

    private static BudgetView frameOf(List<BudgetView> views, int budgetId) {
        return views.stream()
                .filter(view -> view.budget().id() == budgetId)
                .findFirst()
                .orElseThrow();
    }

    private static List<FinanceChange> partnerChangesOnYouthAccount() {
        return new FinanceChangeRepository()
                .ofAccount(youthAccount.id(), List.of(), 200).stream()
                        .filter(change -> change.actorKind() == ChangeActorKind.PARTNER)
                        .toList();
    }

    private static FederationPartner associationSide() {
        return federationService.findPartners(association.id()).getFirst();
    }

    private static FederationPartner youthSide() {
        return federationService.findPartners(youth.id()).getFirst();
    }

    private static BookingDraft booking(long cents) {
        return new BookingDraft(DAY, cents, gear.id(), null, null, "Baumarkt", "Material");
    }

    private static BookingDraft onFund(long cents, int fundId) {
        return new BookingDraft(DAY, cents, gear.id(), null, null, "Baumarkt", "Material", fundId);
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }

    private static List<FinanceClaim> copiesOn(int accountId) {
        return new FinanceClaimRepository()
                .openOn(accountId).stream()
                        .filter(claim -> claim.originPartnerId() != null)
                        .toList();
    }
}
