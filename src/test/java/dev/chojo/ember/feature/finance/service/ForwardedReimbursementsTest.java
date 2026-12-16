/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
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
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.PathParams;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementAction;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementStep;
import dev.chojo.ember.feature.finance.handler.ForwardedReceiptPaidHandler;
import dev.chojo.ember.feature.finance.handler.ForwardedReceiptUnpaidHandler;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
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
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteReimbursementForward;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteReimbursementReport;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

/**
 * Reimbursements forwarded between partner stations: the youth station's member files one, its sorter forwards it to
 * the association's account shared with the youth station, the association's bookkeeper handles it there with the
 * member's bank details, and every step goes back; recalls, a share or partnership ending and the member's deletion
 * reach the other side.
 */
class ForwardedReimbursementsTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final String IBAN = "DE89370400440532013000";

    private static final FinanceReimbursementRepository reimbursementRepo = new FinanceReimbursementRepository();
    private static final FinanceShareRepository shareRepo = new FinanceShareRepository();
    private static final FinanceAddressBookRepository addressBook = new FinanceAddressBookRepository();
    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static FederationTestTransport transport;
    private static FinanceShareService shares;
    private static FinancePartnerService partnerService;
    private static FinanceReimbursementService reimbursements;
    private static FinanceReimbursementGuards guards;
    private static ForwardedReimbursements forwarded;
    private static ReimbursementClosing closing;
    private static FinanceInvoiceRepository invoiceRepo;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;
    private static FinanceInvoicePaymentService payments;
    private static FinanceFederationServer server;
    private static Function<FederationTransport, ForwardedReimbursements> forwardedOver;
    private static Function<FinanceReimbursementRepository, FinanceReimbursementService> serviceOver;
    private static BiFunction<FinanceReimbursementRepository, ForwardedReimbursements, FinanceReimbursementService>
            serviceWith;

    private static Station association;
    private static Station youth;
    private static final List<Account> people = new java.util.ArrayList<>();
    private static StationMember treasurer;
    private static StationMember sorter;
    private static StationMember filer;
    private static StationMember fundKeeper;
    private static FinanceAccount sharedAccount;
    private static FinanceCategory gear;

    @BeforeAll
    static void setup() {
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        transport = new FederationTestTransport(mock(FederationHttpClient.class), federationRepo, stationRepo);
        var accounts = new FinanceAccountRepository();
        var bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        invoiceRepo = new FinanceInvoiceRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressBook, stationMemberRepo, memberNameResolver);
        var documents = newDocumentService();
        var bookingService = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        var forwardedHolder = new ForwardedReimbursements[1];
        var eventBus = new DomainEventBus(Set.of(
                new ForwardedReceiptPaidHandler(() -> forwardedHolder[0]),
                new ForwardedReceiptUnpaidHandler(() -> forwardedHolder[0])));
        var handlers = new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService);
        var inbox =
                new InvoiceInbox(invoiceRepo, accounts, categoryRepo, documents, new InvoiceFileReader(), addressBook);
        var invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                newDocumentIntake(),
                stationRepo,
                inbox,
                reimbursementRepo,
                handlers,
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
                reimbursementRepo,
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
        closing = new ReimbursementClosing(reimbursementRepo, invoiceRepo, memberDocumentRepo, documents);
        forwarded = new ForwardedReimbursements(
                reimbursementRepo,
                invoiceRepo,
                payments,
                addressBook,
                access,
                inbox,
                closing,
                federationRepo,
                transport.transport(),
                eventBus,
                financeChanges(),
                shareRepo,
                Runnable::run);
        forwardedHolder[0] = forwarded;
        forwardedOver = other -> new ForwardedReimbursements(
                reimbursementRepo,
                invoiceRepo,
                payments,
                addressBook,
                access,
                inbox,
                closing,
                federationRepo,
                other,
                eventBus,
                financeChanges(),
                shareRepo,
                Runnable::run);
        var duesRepo = new FinanceDuesRepository();
        var collectedService = new FinanceCollectedService(
                duesRepo,
                new FinancePartnerRepository(),
                federationRepo,
                federationService,
                transport.transport(),
                eventBus,
                Runnable::run);
        var duesService = new FinanceDuesService(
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
        var statementRepo = new FinanceStatementRepository();
        var partnerClaims = partnerClaims(bookingService, transport.transport());
        var statementService = new FinanceStatementService(
                statementRepo,
                bookingRepo,
                bookingService,
                new StatementSuggestions(statementRepo, addressBook, payees, categoryRepo),
                partnerClaims,
                financeChanges(),
                new dev.chojo.ember.feature.finance.repository.FinanceClaimRepository(),
                claimPayments(invoices, payments, duesService, partnerClaims));
        var years = new FinanceYearService(
                new FinanceYearRepository(),
                bookingRepo,
                accounts,
                bookingService,
                categoryRepo,
                access,
                stationRepo,
                memberNameResolver);
        var documentService = mock(FinanceDocumentService.class);
        var reports = new FinanceYearReportService(
                bookingService,
                years,
                bookingRepo,
                categoryRepo,
                new FinanceBudgetRepository(),
                new FinanceHolderRepository(),
                invoiceRepo,
                payments,
                reimbursementRepo,
                new FinanceDocumentRepository(),
                documentService,
                stationRepo,
                newStationLogoService(),
                new Api(),
                new FinanceChangeRepository());
        server = new FinanceFederationServer(
                shareRepo,
                federationService,
                stationRepo,
                categories,
                bookingService,
                bookingRepo,
                invoices,
                payments,
                new FinanceBudgetService(
                        new FinanceBudgetRepository(),
                        categoryRepo,
                        accounts,
                        bookingRepo,
                        access,
                        restrictionService,
                        stationRepo,
                        financeChanges()),
                addressBook,
                new FinanceAddressBookService(
                        addressBook, access, new PaymentCodeService(), financeChanges(), new DomainEventBus(Set.of())),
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
                forwarded,
                mock(FinanceInboxArrivals.class),
                new FinanceFundRepository());
        transport.serve(server);
        shares = new FinanceShareService(shareRepo, federationService, stationRepo, financeChanges(), () -> forwarded);
        partnerService = new FinancePartnerService(
                new FinancePartnerRepository(),
                federationService,
                new FederationFanout(new TaskScheduler()),
                transport.transport(),
                restrictionService,
                stationRepo);
        serviceWith = (repository, other) -> new FinanceReimbursementService(
                repository,
                invoiceRepo,
                payments,
                access,
                accounts,
                new FinanceFundRepository(),
                categoryRepo,
                payees,
                closing,
                newDocumentIntake(),
                inbox,
                handlers,
                eventBus,
                financeChanges(),
                other,
                partnerService,
                financeBankReads(),
                mock(FinanceEventBudgetService.class));
        serviceOver = repository -> new FinanceReimbursementService(
                repository,
                invoiceRepo,
                payments,
                access,
                accounts,
                new FinanceFundRepository(),
                categoryRepo,
                payees,
                closing,
                newDocumentIntake(),
                inbox,
                handlers,
                eventBus,
                financeChanges(),
                forwarded,
                partnerService,
                financeBankReads(),
                mock(FinanceEventBudgetService.class));
        reimbursements = new FinanceReimbursementService(
                reimbursementRepo,
                invoiceRepo,
                payments,
                access,
                accounts,
                new FinanceFundRepository(),
                categoryRepo,
                payees,
                closing,
                newDocumentIntake(),
                inbox,
                handlers,
                eventBus,
                financeChanges(),
                forwarded,
                partnerService,
                financeBankReads(),
                mock(FinanceEventBudgetService.class));
        guards = new FinanceReimbursementGuards(reimbursements, reimbursementRepo);
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());

        association = stationRepo.create("Förderverein Erstattungen");
        youth = stationRepo.create("Jugendfeuerwehr Erstattungen");
        treasurer = person(association, "fwd-treasurer", "Tanja");
        sorter = person(youth, "fwd-sorter", "Sören");
        filer = person(youth, "fwd-filer", "Fiona");
        fundKeeper = person(association, "fwd-fund-keeper", "Frieda");
        addressBook.saveBank(filer.id(), "Fiona Test", IBAN, null);
        var holder = setup.createHolder(
                association.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        gear = categories.create(association.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        sharedAccount = setup.createAccount(
                        association.id(),
                        new AccountDraft(holder.id(), "Konto Jugend", AccountKind.CASH, null, null, null, false),
                        only(treasurer),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(association.id());
        stationRepo.delete(youth.id());
        people.forEach(person -> accountRepo.delete(person.id()));
    }

    @BeforeEach
    void pair() {
        var keyPair = federationService.generateKeyPair();
        federationService.acceptInvite(
                association.id(), youth.id(), federationService.encodePublicKey(keyPair), null, null);
        federationRepo.upsertCapability(associationSide().id(), CapabilityType.FINANCE_SHARE, Direction.EXPORT, true);
        federationRepo.upsertCapability(youthSide().id(), CapabilityType.FINANCE_SHARE, Direction.IMPORT, true);
        shares.share(sharedAccount, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var mirror = partnerService.sharedAccounts(youth.id()).getFirst();
        partnerService.setRoles(youth.id(), mirror.id(), only(sorter), RestrictionAudience.empty());
    }

    @AfterEach
    void unpair() {
        for (var p : federationService.findPartners(association.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(youth.id())) federationRepo.deletePartner(p.id());
    }

    /**
     * The sorter forwards the reimbursement to the shared account; it lands there assigned with the member's name and
     * IBAN, kept out of the origin's invoices. The bookkeeper there reads the IBAN, approves it, draws the payment
     * code from the IBAN and pays it; each step reaches the origin, and paying it removes the IBAN.
     */
    @Test
    void aForwardedReimbursementIsHandledAtThePartnerAndReportedBack() {
        var filed = forward(file("Seile"));

        assertEquals(ReimbursementStatus.ASSIGNED, filed.status());
        assertTrue(filed.forwarded());
        assertNull(filed.accountId());
        var receipt = invoiceRepo.findById(filed.invoiceId()).orElseThrow();
        assertEquals(InvoiceStatus.INBOX, receipt.status());
        assertNull(receipt.accountId());
        assertTrue(hasChange(youth.id(), filed.id(), ChangeAction.FORWARDED));

        var copy = copyOf(filed);
        assertEquals(ReimbursementStatus.ASSIGNED, copy.status());
        assertEquals(sharedAccount.id(), copy.accountId());
        assertNull(copy.memberId());
        assertEquals("Fiona Test", copy.memberName());
        assertTrue(copy.fromPartner());
        var keeper = stationSession(treasurer);
        assertEquals(
                IBAN,
                reimbursements
                        .payee(keeper, guards.requireReimbursement(keeper, copy.id()))
                        .iban());

        var approved = reimbursements.approve(keeper, copy, null, gear.id(), 1_500);
        assertEquals(ReimbursementStatus.APPROVED, origin(filed).status());
        var open = invoiceRepo.findView(association.id(), copy.invoiceId()).orElseThrow();
        assertTrue(invoicePaymentCodes().codeFor(keeper, open, null, null).length > 0);

        reimbursements.pay(keeper, approved, LocalDate.now(), null, null);
        assertEquals(ReimbursementStatus.PAID, origin(filed).status());
        assertTrue(reimbursementRepo.payeeIbanOf(copy.id()).isEmpty());
    }

    /** The sorter forwards only to an account whose books they keep through the share. */
    @Test
    void onlyAKeeperThroughTheShareForwards() {
        var mirror = partnerService.sharedAccounts(youth.id()).getFirst();
        partnerService.setRoles(youth.id(), mirror.id(), RestrictionAudience.empty(), only(sorter));
        var filed = file("Zelt");
        var session = sorterSession();

        assertTrue(reimbursements.targets(session).partners().isEmpty());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> reimbursements.assign(session, filed, null, null, mirror.id()));
    }

    /** The member's change recalls the reimbursement from the partner, which drops it; it goes back to sorting. */
    @Test
    void aChangeOfTheMemberRecallsIt() {
        var filed = forward(file("Karabiner"));
        var copy = copyOf(filed);

        var changed = reimbursements.update(stationSession(filer), filed, "Karabiner", 1_600, null);

        assertEquals(ReimbursementStatus.SUBMITTED, changed.status());
        assertFalse(changed.forwarded());
        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(copy).status());
        assertTrue(reimbursementRepo.payeeIbanOf(copy.id()).isEmpty());
        assertTrue(hasChange(association.id(), copy.id(), ChangeAction.RECALLED));
        assertTrue(hasChange(youth.id(), filed.id(), ChangeAction.RECALLED));
    }

    /** Once the partner approved it, a withdrawal is refused, since the recall is. */
    @Test
    void anApprovedReimbursementIsNotRecalled() {
        var filed = forward(file("Helm"));
        reimbursements.approve(stationSession(treasurer), copyOf(filed), null, gear.id(), 1_500);

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.withdraw(stationSession(filer), origin(filed)));
        assertEquals(ReimbursementStatus.APPROVED, origin(filed).status());
    }

    /** A rejection at the partner ends it at the origin with the reason, and removes the IBAN there. */
    @Test
    void aRejectionAtThePartnerEndsIt() {
        var filed = forward(file("Doppelt"));
        var copy = copyOf(filed);

        reimbursements.reject(stationSession(treasurer), copy, "Schon bezahlt");

        var ended = origin(filed);
        assertEquals(ReimbursementStatus.REJECTED, ended.status());
        assertEquals("Schon bezahlt", ended.rejectReason());
        assertNull(ended.invoiceId());
        assertTrue(reimbursementRepo.payeeIbanOf(copy.id()).isEmpty());
    }

    /** Given back at the partner, or the share ending before approval, it goes back to sorting at the origin. */
    @Test
    void aReturnOrAnEndedShareGivesItBack() {
        var returned = forward(file("Leine"));
        var returnedCopy = copyOf(returned);
        reimbursements.returnToSorting(stationSession(treasurer), returnedCopy);
        assertEquals(ReimbursementStatus.SUBMITTED, origin(returned).status());
        assertTrue(reimbursementRepo.payeeIbanOf(returnedCopy.id()).isEmpty());

        var dropped = forward(file("Lampe"));
        var droppedCopy = copyOf(dropped);
        var kept = forward(file("Funk"));
        reimbursements.approve(stationSession(treasurer), copyOf(kept), null, gear.id(), 1_500);
        shares.unshare(sharedAccount, associationSide().id(), SYSTEM_ACTOR);

        assertEquals(ReimbursementStatus.SUBMITTED, origin(dropped).status());
        assertTrue(reimbursementRepo.payeeIbanOf(droppedCopy.id()).isEmpty());
        assertEquals(ReimbursementStatus.APPROVED, origin(kept).status());
        assertTrue(reimbursementRepo.payeeIbanOf(copyOf(kept).id()).isPresent(), "an approved one keeps it to pay");
        assertEquals(ReimbursementStatus.APPROVED, copyAgain(copyOf(kept)).status());
    }

    /**
     * Once the partnership ended, the origin puts what was not approved back to sorting and keeps the approved one as
     * at the former partner; the partner drops what it did not approve.
     */
    @Test
    void anEndedPartnershipLeavesEachSideOnItsOwn() {
        var open = forward(file("Rucksack"));
        var approved = forward(file("Stiefel"));
        var openCopy = copyOf(open);
        reimbursements.approve(stationSession(treasurer), copyOf(approved), null, gear.id(), 1_500);
        var approvedCopy = copyOf(approved);

        unpair();
        forwarded.sweep();

        assertEquals(ReimbursementStatus.SUBMITTED, origin(open).status());
        var former = origin(approved);
        assertEquals(ReimbursementStatus.APPROVED, former.status());
        assertTrue(former.formerPartner());
        assertTrue(guards.requireReimbursement(stationSession(filer), former.id())
                .actions()
                .isEmpty());
        assertEquals(
                List.of(ReimbursementAction.ASSIGN, ReimbursementAction.REJECT),
                guards.requireReimbursement(sorterSession(), open.id()).actions());
        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(openCopy).status());
        assertTrue(reimbursementRepo.payeeIbanOf(openCopy.id()).isEmpty());
        assertEquals(ReimbursementStatus.APPROVED, copyAgain(approvedCopy).status());
        pair();
    }

    /** Deleting the member recalls their forwarded reimbursement through the queue. */
    @Test
    void theMembersDeletionRecallsIt() {
        var filed = forward(file("Kompass"));
        var copy = copyOf(filed);

        closing.memberDeleted(youth.id(), filer.id());
        forwarded.report();

        assertEquals(ReimbursementStatus.WITHDRAWN, origin(filed).status());
        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(copy).status());
    }

    /** Given back once, a reimbursement is forwarded to the same partner again and lands there anew. */
    @Test
    void aReimbursementGivenBackIsForwardedAgain() {
        var filed = forward(file("Plane"));
        var first = copyOf(filed);
        reimbursements.returnToSorting(stationSession(treasurer), first);

        var again = forward(origin(filed));

        var second = copyOf(again);
        assertEquals(ReimbursementStatus.ASSIGNED, again.status());
        assertEquals(ReimbursementStatus.ASSIGNED, second.status());
        assertFalse(first.id() == second.id());
        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(first).status());
    }

    /**
     * Where the step here fails after the partner took the reimbursement, its recall is queued and sent, so no copy with
     * the member's IBAN stays there; a partner on this installation shares the transaction and never keeps one.
     */
    @Test
    void aForwardFailingHereIsRecalledThere() {
        var failingHere = spy(new FinanceReimbursementRepository());
        doReturn(false).when(failingHere).forward(anyInt(), anyInt(), anyInt());
        var filed = file("Haken");
        var session = sorterSession();
        var target = reimbursements.targets(session).partners().getFirst();

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> serviceOver.apply(failingHere).assign(session, filed, null, null, target.partnerAccountId()));

        var copy = reimbursementRepo.findByOrigin(associationSide().id(), filed.id());
        assertTrue(copy.isEmpty() || copy.get().status() == ReimbursementStatus.WITHDRAWN, "no copy runs there");
        copy.ifPresent(
                found -> assertTrue(reimbursementRepo.payeeIbanOf(found.id()).isEmpty()));
        assertTrue(reimbursementRepo.pendingReports().stream().noneMatch(report -> report.ref() == filed.id()));
        assertEquals(ReimbursementStatus.SUBMITTED, origin(filed).status());
    }

    /**
     * Each side is offered what it may do with a forwarded reimbursement: the origin sorts it again or takes it back but
     * neither approves nor pays it, its member changes it while it is open; the partner handles it and gives it back
     * but never sorts it. Once the partner approved it, the origin is offered nothing and its sorter no longer reads it.
     */
    @Test
    void eachSideIsOfferedWhatItMayDo() {
        var filed = forward(file("Gurt"));
        var copy = copyOf(filed);

        assertEquals(
                List.of(ReimbursementAction.ASSIGN, ReimbursementAction.RETURN), actionsOf(sorterSession(), filed));
        assertEquals(
                List.of(ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW),
                actionsOf(stationSession(filer), filed));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU,
                () -> reimbursements.reject(sorterSession(), origin(filed), "Nein"));
        assertEquals(
                List.of(ReimbursementAction.APPROVE, ReimbursementAction.REJECT, ReimbursementAction.RETURN),
                actionsOf(stationSession(treasurer), copy));

        var approved = reimbursements.approve(stationSession(treasurer), copy, null, gear.id(), 1_500);
        assertEquals(
                List.of(ReimbursementAction.REJECT, ReimbursementAction.PAY),
                actionsOf(stationSession(treasurer), approved));
        assertRefused(FinanceRefusal.REIMBURSEMENT_NOT_HERE, () -> actionsOf(sorterSession(), filed));
        assertTrue(actionsOf(stationSession(filer), filed).isEmpty());
        reimbursements.reject(stationSession(treasurer), approved, "Aufgeräumt");
    }

    private static List<ReimbursementAction> actionsOf(StationSession session, FinanceReimbursement reimbursement) {
        return guards.requireReimbursement(session, reimbursement.id()).actions();
    }

    /** A partner's bookkeeper sorting there does not move a reimbursement another station forwarded. */
    @Test
    void aForwardedReimbursementIsNotSortedAtThePartner() {
        var copy = copyOf(forward(file("Schlauch")));

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.assign(stationSession(treasurer), copy, sharedAccount.id(), null, null));
    }

    /** A payment taken back at the partner shows the reimbursement approved again at the origin, not paid. */
    @Test
    void anUndonePaymentIsReportedBack() {
        var filed = forward(file("Pumpe"));
        var keeper = stationSession(treasurer);
        var approved = reimbursements.approve(keeper, copyOf(filed), null, gear.id(), 1_500);
        var booking = reimbursements.pay(keeper, approved, LocalDate.now(), null, null);
        assertEquals(ReimbursementStatus.PAID, origin(filed).status());

        var paid = invoiceRepo.findView(association.id(), approved.invoiceId()).orElseThrow();
        payments.undo(keeper, paid, booking.id());

        assertEquals(ReimbursementStatus.APPROVED, origin(filed).status());
    }

    /**
     * Steps wait in the queue while the other station cannot be reached, keep their order once it can, and an approval
     * reported after the payment never takes the payment back.
     */
    @Test
    void theQueueHoldsAndKeepsTheOrder() {
        var filed = forward(file("Seil"));
        reimbursements.approve(stationSession(treasurer), copyOf(filed), null, gear.id(), 1_500);
        var down = mock(FederationTransport.class);
        doThrow(new IllegalStateException("down")).when(down).deliver(any(), any(), any());
        reimbursementRepo.addReport(associationSide().id(), filed.id(), ReimbursementStep.PAID, "");
        reimbursementRepo.addReport(associationSide().id(), filed.id(), ReimbursementStep.UNPAID, "");
        reimbursementRepo.addReport(associationSide().id(), filed.id(), ReimbursementStep.PAID, "");
        reimbursementRepo.addReport(associationSide().id(), filed.id(), ReimbursementStep.APPROVED, "");

        forwardedOver.apply(down).report();
        assertEquals(4, pendingFor(filed));
        assertEquals(ReimbursementStatus.APPROVED, origin(filed).status());

        forwarded.report();
        assertEquals(0, pendingFor(filed));
        assertEquals(ReimbursementStatus.PAID, origin(filed).status());
    }

    /** Another partner's report or recall does not reach a reimbursement forwarded between other stations. */
    @Test
    void anotherPartnerReachesNothing() {
        var filed = forward(file("Leiter"));
        var copy = copyOf(filed);
        var other = stationRepo.create("Andere Wehr Erstattungen");
        try {
            var keyPair = federationService.generateKeyPair();
            federationService.acceptInvite(
                    youth.id(), other.id(), federationService.encodePublicKey(keyPair), null, null);
            federationService.acceptInvite(
                    association.id(),
                    other.id(),
                    federationService.encodePublicKey(federationService.generateKeyPair()),
                    null,
                    null);
            var atYouth = rowOf(youth, other);
            var atAssociation = rowOf(association, other);

            assertRefused(
                    FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                    () -> forwarded.applyReport(
                            new ServingPartner(atYouth, other.uid()),
                            filed.id(),
                            new RemoteReimbursementReport(ReimbursementStep.REJECTED, "Nein"),
                            ChangeActor.system("test")));
            forwarded.recallHere(
                    new ServingPartner(atAssociation, other.uid()), filed.id(), ChangeActor.system("test"));

            assertEquals(ReimbursementStatus.ASSIGNED, origin(filed).status());
            assertEquals(ReimbursementStatus.ASSIGNED, copyAgain(copy).status());
        } finally {
            for (var p : federationService.findPartners(other.id())) federationRepo.deletePartner(p.id());
            stationRepo.delete(other.id());
        }
    }

    /**
     * A read of the forwarded IBAN by somebody keeping a fund's books only is recorded, for the details and the payment
     * code; a read by a keeper of the whole account is not. The name and IBAN never enter the address book or the
     * members' bank details.
     */
    @Test
    void readsOfTheForwardedIbanAreRecordedForFundKeepers() {
        int fund = new FinanceFundRepository()
                .findByAccount(sharedAccount.id())
                .getFirst()
                .id();
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fund, only(fundKeeper));
        try {
            var copy = copyOf(forward(file("Brille")));
            reimbursements.payee(stationSession(treasurer), copy);
            assertEquals(0, viewed(copy));

            reimbursements.payee(stationSession(fundKeeper), copy);
            assertEquals(1, viewed(copy));
            var approved = reimbursements.approve(stationSession(treasurer), copy, null, gear.id(), 1_500);
            var open =
                    invoiceRepo.findView(association.id(), approved.invoiceId()).orElseThrow();
            invoicePaymentCodes().codeFor(stationSession(fundKeeper), open, null, null);
            assertEquals(2, viewed(copy));

            assertTrue(addressBook.findByStation(association.id()).stream()
                    .noneMatch(entry -> entry.name().contains("Fiona")));
            assertTrue(addressBook.banksAt(association.id()).stream().noneMatch(bank -> IBAN.equals(bank.iban())));
        } finally {
            restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fund, RestrictionAudience.empty());
        }
    }

    /** A receipt larger than files may travel with is refused before it is decoded. */
    @Test
    void aReceiptTooLargeIsRefused() {
        var asking = new ServingPartner(associationSide(), youth.uid());
        var params = new PathParams(
                Map.of(
                        "accountUid",
                        shareRepo.uidOf(sharedAccount.id()).orElseThrow().toString()),
                Map.of());
        var body = new RemoteReimbursementForward(
                99,
                "Zelt",
                1_500,
                "Fiona Test",
                null,
                null,
                "beleg.pdf",
                "application/pdf",
                "A".repeat(14_000_004),
                null);

        assertRefused(
                FinanceRefusal.PARTNER_FILE_TOO_LARGE,
                () -> server.forwardReimbursement(
                        asking, params, new Acting<>(new FederationActor(sorter.uid(), "Sören"), body)));
    }

    /**
     * The sorter chooses a fund of the account shared whole, and the reimbursement lands there; the partner refuses an
     * archived fund and a fund of another of its accounts, and the assignment fails with it.
     */
    @Test
    void theSorterChoosesTheFundAtThePartner() {
        var fundRepo = new FinanceFundRepository();
        var camp = fundRepo.create(sharedAccount.id(), sharedAccount.holderId(), "Lager " + System.nanoTime(), 0);
        var closed = fundRepo.create(sharedAccount.id(), sharedAccount.holderId(), "Alt " + System.nanoTime(), 0);
        fundRepo.setArchived(closed.id(), true);
        var other = setup.createAccount(
                        association.id(),
                        new AccountDraft(
                                sharedAccount.holderId(),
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
        var foreign = fundRepo.findByAccount(other.id()).getFirst();

        assertEquals(camp.id(), copyOf(forward(file("Plane"), camp.id())).fundId());
        assertRefused(FinanceRefusal.FUND_ARCHIVED, () -> forward(file("Becher"), closed.id()));
        assertRefused(FinanceRefusal.FUND_NOT_HERE, () -> forward(file("Teller"), foreign.id()));
    }

    /** Where only a fund of the account is shared, the reimbursement lands on that fund, whatever fund is named. */
    @Test
    void aFundShareKeepsItsFund() {
        var fundRepo = new FinanceFundRepository();
        var first = fundRepo.findByAccount(sharedAccount.id()).getFirst();
        var tents = fundRepo.create(sharedAccount.id(), sharedAccount.holderId(), "Zelte " + System.nanoTime(), 0);
        shares.unshare(sharedAccount, associationSide().id(), SYSTEM_ACTOR);
        shares.shareFund(association.id(), tents, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);
        var mirror = partnerService.sharedAccounts(youth.id()).getFirst();
        partnerService.setRoles(youth.id(), mirror.id(), only(sorter), RestrictionAudience.empty());

        assertEquals(tents.id(), copyOf(forward(file("Hering"), first.id())).fundId());
        shares.unshareFund(association.id(), tents, associationSide().id(), SYSTEM_ACTOR);
    }

    /** Ending the share of the whole account leaves what a standing share of the fund still covers. */
    @Test
    void aStandingFundShareKeepsTheReimbursement() {
        var copy = copyOf(forward(file("Kocher")));
        var fund = new FinanceFundRepository().findByAccount(sharedAccount.id()).getFirst();
        shares.shareFund(association.id(), fund, associationSide().id(), FinanceShareLevel.MANAGER, SYSTEM_ACTOR);

        shares.unshare(sharedAccount, associationSide().id(), SYSTEM_ACTOR);
        forwarded.sweep();

        assertEquals(ReimbursementStatus.ASSIGNED, copyAgain(copy).status());
        shares.unshareFund(association.id(), fund, associationSide().id(), SYSTEM_ACTOR);
        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(copy).status());
    }

    /**
     * A forward that fails after the reimbursement was recalled from the partner keeps the recall: it is back to
     * sorting here, and the partner drops its copy.
     */
    @Test
    void aForwardFailingAfterTheRecallKeepsTheRecall() {
        var filed = forward(file("Tasche"));
        var first = copyOf(filed);
        var failing = spy(transport.transport());
        doThrow(new IllegalStateException("offline"))
                .when(failing)
                .deliver(
                        any(),
                        argThat(request ->
                                request != null && request.endpoint() == RemoteFinanceRoutes.FORWARD_REIMBURSEMENT),
                        any());
        var offline = serviceWith.apply(reimbursementRepo, forwardedOver.apply(failing));
        var session = sorterSession();
        var target = reimbursements.targets(session).partners().getFirst();

        assertThrows(
                RuntimeException.class,
                () -> offline.assign(session, origin(filed), null, null, target.partnerAccountId()));

        assertEquals(ReimbursementStatus.SUBMITTED, origin(filed).status());
        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(first).status());
        assertTrue(hasChange(youth.id(), filed.id(), ChangeAction.RECALLED));
    }

    /** A recall still waiting in the queue goes out before the reimbursement is forwarded to that partner again. */
    @Test
    void aWaitingRecallGoesBeforeTheNextForward() {
        var filed = forward(file("Gurt"));
        var first = copyOf(filed);
        reimbursementRepo.unassign(filed.id());
        reimbursementRepo.addReport(youthSide().id(), filed.id(), ReimbursementStep.RECALLED, "");

        forward(origin(filed));

        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(first).status());
        assertEquals(ReimbursementStatus.ASSIGNED, copyOf(filed).status());
        assertTrue(reimbursementRepo.pendingRecall(youthSide().id(), filed.id()).isEmpty());
    }

    /** A share lowered to reading gives back what the partner forwarded and did not approve yet. */
    @Test
    void aShareLoweredToReadingGivesItBack() {
        var filed = forward(file("Hose"));
        var copy = copyOf(filed);

        shares.share(sharedAccount, associationSide().id(), FinanceShareLevel.VIEWER, SYSTEM_ACTOR);

        assertEquals(ReimbursementStatus.WITHDRAWN, copyAgain(copy).status());
        assertEquals(ReimbursementStatus.SUBMITTED, origin(filed).status());
        assertTrue(reimbursementRepo.payeeIbanOf(copy.id()).isEmpty());
    }

    private FinanceReimbursement file(String description) {
        return reimbursements.submit(
                stationSession(filer), TestUploads.of("beleg.pdf", "application/pdf", PDF), description, 1_500, null);
    }

    private FinanceReimbursement forward(FinanceReimbursement filed) {
        return forward(filed, null);
    }

    private FinanceReimbursement forward(FinanceReimbursement filed, @Nullable Integer fundId) {
        var session = sorterSession();
        var target = reimbursements.targets(session).partners().getFirst();
        return reimbursements.assign(session, filed, null, fundId, target.partnerAccountId());
    }

    private static StationSession sorterSession() {
        return stationSession(sorter, StationPermission.FINANCE_MANAGER);
    }

    private static FinanceReimbursement origin(FinanceReimbursement filed) {
        return reimbursementRepo.findById(youth.id(), filed.id()).orElseThrow();
    }

    private static FinanceReimbursement copyOf(FinanceReimbursement filed) {
        return reimbursementRepo
                .findByOrigin(associationSide().id(), filed.id())
                .orElseThrow();
    }

    private static FinanceReimbursement copyAgain(FinanceReimbursement copy) {
        return reimbursementRepo.findById(association.id(), copy.id()).orElseThrow();
    }

    private static int pendingFor(FinanceReimbursement filed) {
        return (int) reimbursementRepo.pendingReports().stream()
                .filter(report -> report.ref() == filed.id())
                .count();
    }

    private static long viewed(FinanceReimbursement copy) {
        return new FinanceChangeRepository()
                .ofSubject(association.id(), ChangeSubject.REIMBURSEMENT, copy.id()).stream()
                        .filter(change -> change.action() == ChangeAction.VIEWED)
                        .count();
    }

    private static FederationPartner rowOf(Station at, Station partner) {
        return federationService.findPartners(at.id()).stream()
                .filter(row -> row.partnerStationId().equals(partner.uid()))
                .findFirst()
                .orElseThrow();
    }

    private static boolean hasChange(int stationId, int reimbursementId, ChangeAction action) {
        return new FinanceChangeRepository()
                .ofSubject(stationId, ChangeSubject.REIMBURSEMENT, reimbursementId).stream()
                        .map(FinanceChange::action)
                        .anyMatch(found -> found == action);
    }

    private static FederationPartner associationSide() {
        return rowOf(association, youth);
    }

    private static FederationPartner youthSide() {
        return rowOf(youth, association);
    }

    private static StationMember person(Station at, String key, String firstName) {
        var account = accountRepo.create(key + "@test.com", firstName, "Test");
        people.add(account);
        return stationMemberRepo.create(at.id(), account.id());
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
