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
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoiceApproved;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.event.events.MemberMarkedFormer;
import dev.chojo.ember.event.events.ReimbursementAssigned;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementAction;
import dev.chojo.ember.feature.finance.entity.ReimbursementBudgetHint;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.mail.entity.ReimbursementMailStep;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.entity.LeavingPoint;
import dev.chojo.ember.feature.members.entity.LeavingPointKind;
import dev.chojo.ember.feature.members.entity.SoleHolding;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reimbursements: filed with the station with a receipt kept as an incoming invoice, sorted onto an account and fund,
 * changed and withdrawn by the member until approved, approved, paid, returned and rejected by those handling them,
 * read by nobody else, and their status following the receipt and the assignment.
 */
class FinanceReimbursementServiceTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final List<DomainEvent> published = new ArrayList<>();
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static ReimbursementClosing closing;
    private static final FinanceEventBudgetService eventBudgets = mock(FinanceEventBudgetService.class);
    private static FinanceReimbursementService reimbursements;
    private static FinanceReimbursementGuards reimbursementGuards;
    private static FinanceInvoiceService invoices;
    private static FinanceInvoiceGuards invoiceGuards;
    private static FinanceInvoicePaymentService payments;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;

    private static Station station;
    private static Station elsewhere;
    private static final List<Account> people = new ArrayList<>();
    private static StationMember keeper;
    private static StationMember second;
    private static StationMember member;
    private static StationMember other;
    private static StationMember viewer;
    private static StationMember stranger;
    private static StationMember warden;
    private static FinanceAccount account;
    private static FinanceAccount shared;
    private static FinanceAccount loose;
    private static FinanceAccount foreign;
    private static FinanceFund youth;
    private static FinanceFund foreignFund;
    private static FinanceCategory gear;
    private static FinanceCategory dues;

    @BeforeAll
    static void setup() {
        var eventBus = new DomainEventBus(Set.of(
                recorder(ReimbursementSubmitted.class),
                recorder(ReimbursementAssigned.class),
                recorder(ReimbursementRejected.class),
                recorder(FinanceInvoiceApproved.class),
                recorder(FinanceInvoicePaid.class)));
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var reimbursementRepo = new FinanceReimbursementRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var handlers = new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService);
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        var documents = newDocumentService();
        var intake = newDocumentIntake();
        var inbox = new InvoiceInbox(
                invoiceRepo,
                accounts,
                categoryRepo,
                documents,
                new InvoiceFileReader(),
                new FinanceAddressBookRepository());
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                intake,
                stationRepo,
                inbox,
                reimbursementRepo,
                handlers,
                eventBus,
                financeChanges(),
                new FinanceBookingRepository());
        invoiceGuards = new FinanceInvoiceGuards(invoices, financeAccess());
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                payees,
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
                reimbursementRepo,
                eventBus,
                claimService(bookingService));
        closing = new ReimbursementClosing(reimbursementRepo, invoiceRepo, memberDocumentRepo, documents);
        reimbursements = new FinanceReimbursementService(
                reimbursementRepo,
                invoiceRepo,
                payments,
                access,
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                categoryRepo,
                payees,
                closing,
                intake,
                inbox,
                handlers,
                eventBus,
                financeChanges(),
                mock(ForwardedReimbursements.class),
                mock(FinancePartnerService.class),
                financeBankReads(),
                eventBudgets);
        reimbursementGuards = new FinanceReimbursementGuards(reimbursements, new FinanceReimbursementRepository());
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
        station = stationRepo.create("Finance Reimbursement Station");
        elsewhere = stationRepo.create("Finance Reimbursement Elsewhere");
        keeper = person(station, "keeper", "Rita");
        second = person(station, "second", "Sven");
        member = person(station, "member", "Rolf");
        other = person(station, "other", "Rosa");
        viewer = person(station, "viewer", "Vera");
        stranger = person(elsewhere, "stranger", "Sina");
        warden = person(station, "warden", "Willi");
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        account = account(station.id(), holder.id(), "Kasse", false, audience(keeper, second), audience(viewer));
        shared = account(
                station.id(), holder.id(), "Offen", true, audience(keeper, second), RestrictionAudience.empty());
        loose = account(
                station.id(), holder.id(), "Lose", true, RestrictionAudience.empty(), RestrictionAudience.empty());
        var foreignHolder = setup.createHolder(
                elsewhere.id(),
                new HolderDraft("Anderer", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        foreign = account(
                elsewhere.id(),
                foreignHolder.id(),
                "Fremd",
                true,
                RestrictionAudience.empty(),
                RestrictionAudience.empty());
        var funds = new FinanceFundService(
                new FinanceFundRepository(),
                accounts,
                new FinanceHolderRepository(),
                bookings,
                access,
                restrictionService,
                financeChanges());
        youth = funds.create(
                        account,
                        new FundDraft("Jugend", holder.id(), null),
                        audience(warden),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .fund();
        foreignFund = new FinanceFundRepository().findByAccount(foreign.id()).getFirst();
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        people.forEach(person -> accountRepo.delete(person.id()));
    }

    @BeforeEach
    void forgetEvents() {
        published.clear();
    }

    /**
     * The receipt becomes an incoming invoice on no account with the member as payee. Whoever sorts reimbursements
     * reads it and is told; members without a role do not, and the invoice lists leave the receipt out until it is
     * approved.
     */
    @Test
    void aReimbursementIsFiledWithTheStation() {
        var filed = file();

        assertEquals(ReimbursementStatus.SUBMITTED, filed.status());
        assertNull(filed.accountId());
        var invoice = invoiceRepo.findById(filed.invoiceId()).orElseThrow();
        assertEquals(InvoiceDirection.INCOMING, invoice.direction());
        assertEquals(InvoiceStatus.INBOX, invoice.status());
        assertEquals(member.id(), invoice.memberId());
        assertEquals(4590L, invoice.amountCents());
        assertNull(invoice.accountId());
        assertArrayEquals(PDF, reimbursements.receipt(filed).orElseThrow().data());
        var sorted = reimbursementGuards.requireReimbursement(session(keeper), filed.id());
        assertTrue(sorted.sorts());
        assertFalse(sorted.handles());
        assertTrue(reimbursements.handled(session(keeper)).stream().anyMatch(found -> found.id() == filed.id()));
        assertTrue(reimbursements.handledOf(session(keeper), member.id()).stream()
                .anyMatch(found -> found.id() == filed.id() && found.sorts()));
        assertTrue(reimbursements.handledOf(session(other), member.id()).isEmpty());
        assertFalse(invoices.invoices(session(keeper)).stream()
                .anyMatch(view -> view.invoice().id() == filed.invoiceId()));
        assertFalse(invoices.waiting(session(keeper)).stream().anyMatch(found -> found.id() == filed.invoiceId()));
        for (var reader : List.of(other, warden, stranger)) {
            assertRefused(
                    FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                    () -> reimbursementGuards.requireReimbursement(session(reader), filed.id()));
        }
        assertFalse(reimbursementGuards
                .requireReimbursement(session(member), filed.id())
                .sorts());
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof ReimbursementSubmitted submitted
                        && submitted.reimbursementId() == filed.id()));
    }

    /** A reimbursement needs a text and an amount within bounds. */
    @Test
    void submittingChecksWhatIsAskedFor() {
        assertRefused(FinanceRefusal.REIMBURSEMENT_DESCRIPTION_MISSING, () -> file(" ", 4590));
        assertRefused(FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE, () -> file("Stiefel", 0));
        assertRefused(FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH, () -> file("Stiefel", 100_000_000_000L));
    }

    /**
     * Whoever sorts reimbursements assigns one to an account of the station and a fund of it, the first fund when none
     * is named, and may assign it elsewhere until it is approved; the assignment is logged and announced. Nobody else
     * assigns, nobody assigns their own, and an account or fund elsewhere is refused.
     */
    @Test
    void aSorterAssignsAReimbursement() {
        var filed = file();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU,
                () -> reimbursements.assign(session(warden), filed, account.id(), null, null));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> reimbursements.assign(session(keeper), filed, foreign.id(), null, null));
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> reimbursements.assign(session(keeper), filed, account.id(), foreignFund.id(), null));

        var assigned = reimbursements.assign(session(keeper), filed, shared.id(), null, null);
        assertEquals(ReimbursementStatus.ASSIGNED, assigned.status());
        assertEquals(shared.id(), assigned.accountId());
        assertEquals(firstFundOf(shared), assigned.fundId());
        assertTrue(assigned.sorts());
        assertTrue(assigned.handles());
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof ReimbursementAssigned announced
                        && announced.reimbursementId() == filed.id()
                        && announced.accountId() == shared.id()));

        var moved = reimbursements.assign(session(second), assigned, account.id(), youth.id(), null);
        assertEquals(account.id(), moved.accountId());
        assertEquals(youth.id(), moved.fundId());
        assertEquals(
                account.id(), receipt(filed).accountId(), "the receipt waits in the inbox of where it is assigned");
        assertEquals(youth.id(), receipt(filed).fundId());
        assertEquals(InvoiceStatus.INBOX, receipt(filed).status());
        assertTrue(new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.REIMBURSEMENT, filed.id()).stream()
                        .map(FinanceChange::action)
                        .anyMatch(action -> action == ChangeAction.ASSIGNED));

        var own = fileAs(keeper);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> reimbursements.assign(session(keeper), own, account.id(), null, null));
        reimbursements.reject(session(second), own, "Aufgeräumt");
        reimbursements.reject(session(keeper), moved, "Aufgeräumt");
    }

    /**
     * A paid reimbursement pays for gear when linked by whoever handles it or keeps the books of its whole account, never
     * by the member who filed it, and one not paid yet is refused. Anybody else finds it not there, paid or not, so its
     * id shows nothing. Procurement readers learn only whether it is paid.
     */
    @Test
    void aPaidReimbursementPaysForGear() {
        var onYouth = assigned(account.id(), youth.id());
        var approved = reimbursements.approve(session(warden), onYouth, null, gear.id(), 4590);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_PAID,
                () -> reimbursements.requireGearLinkable(session(warden), onYouth.id()));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                () -> reimbursements.requireGearLinkable(session(other), onYouth.id()));
        reimbursements.pay(session(warden), approved, LocalDate.now(), null, null);

        assertTrue(reimbursements.gearChoices(session(warden)).stream().anyMatch(found -> found.id() == onYouth.id()));
        assertEquals(
                onYouth.id(),
                reimbursements
                        .requireGearLinkable(session(warden), onYouth.id())
                        .id());
        assertEquals(
                onYouth.id(),
                reimbursements
                        .requireGearLinkable(session(keeper), onYouth.id())
                        .id());
        assertRefused(
                FinanceRefusal.GEAR_REIMBURSEMENT_NOT_YOURS,
                () -> reimbursements.requireGearLinkable(session(member), onYouth.id()));
        for (var refused : List.of(member, other, viewer)) {
            assertTrue(reimbursements.gearChoices(session(refused)).stream()
                    .noneMatch(found -> found.id() == onYouth.id()));
        }
        for (var outsider : List.of(other, viewer, stranger)) {
            assertRefused(
                    FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                    () -> reimbursements.requireGearLinkable(session(outsider), onYouth.id()));
        }
        assertEquals(Map.of(onYouth.id(), true), reimbursements.paidStates(station.id(), Set.of(onYouth.id())));
    }

    /** The accounts and funds a sorter may assign to are every account and fund of the station not archived. */
    @Test
    void theTargetsAreTheStationsAccountsAndFunds() {
        var targets = reimbursements.targets(session(keeper)).accounts();

        var onAccount = targets.stream()
                .filter(target -> target.accountId() == account.id())
                .findFirst()
                .orElseThrow();
        assertTrue(onAccount.funds().stream().anyMatch(fund -> fund.id() == youth.id()));
        assertTrue(targets.stream().anyMatch(target -> target.accountId() == loose.id()));
        assertTrue(targets.stream().noneMatch(target -> target.accountId() == foreign.id()));
        assertRefused(FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU, () -> reimbursements.targets(session(other)));
        assertRefused(FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU, () -> reimbursements.targets(session(warden)));
    }

    /**
     * An assigned reimbursement lands with the bookkeepers of its fund; the keepers of the whole account handle it too,
     * while a viewer of the account and a member without a role read nothing of it.
     */
    @Test
    void theFundsBookkeepersHandleIt() {
        var filed = assigned(account.id(), youth.id());

        var keepers = handlers().keepers(station.id());
        assertEquals(List.of(warden.id()), keepers.landsWith(account.id(), youth.id(), member.id()));
        for (var reader : List.of(warden, keeper)) {
            var read = reimbursementGuards.requireReimbursement(session(reader), filed.id());
            assertTrue(read.handles(), reader.id() + " handles it");
        }
        assertFalse(reimbursementGuards
                .requireReimbursement(session(warden), filed.id())
                .sorts());
        for (var reader : List.of(viewer, other)) {
            assertRefused(
                    FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                    () -> reimbursementGuards.requireReimbursement(session(reader), filed.id()));
            assertRefused(
                    FinanceRefusal.INVOICE_NOT_HERE,
                    () -> invoiceGuards.requireInvoice(session(reader), filed.invoiceId()));
        }
        reimbursements.reject(session(warden), filed, "Nicht unser Topf");
    }

    /**
     * On a fund without its own bookkeepers, or whose only own bookkeeper filed it, the reimbursement lands with the
     * keepers of the whole account, never with the member who filed it.
     */
    @Test
    void aFundWithoutItsOwnBookkeepersFallsBackToTheAccount() {
        var keepers = handlers().keepers(station.id());

        assertEquals(
                Set.of(keeper.id(), second.id()),
                Set.copyOf(keepers.landsWith(account.id(), firstFundOf(account), member.id())));
        assertEquals(List.of(second.id()), keepers.landsWith(account.id(), firstFundOf(account), keeper.id()));
        assertEquals(
                Set.of(keeper.id(), second.id()),
                Set.copyOf(keepers.landsWith(account.id(), youth.id(), warden.id())),
                "the fund's only keeper filed it, so it goes to the account's keepers");
    }

    /** On an account nobody keeps the books of, whoever sorts reimbursements handles it and may reject it. */
    @Test
    void anAccountWithoutBookkeepersFallsBackToTheSorters() {
        var filed = assigned(loose.id(), null);

        assertTrue(handlers()
                .keepers(station.id())
                .landsWith(loose.id(), filed.fundId(), member.id())
                .isEmpty());
        assertTrue(reimbursementGuards
                .requireReimbursement(session(keeper), filed.id())
                .handles());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                () -> reimbursementGuards.requireReimbursement(session(other), filed.id()));
        reimbursements.reject(session(keeper), filed, "Falsches Konto");
        assertEquals(
                ReimbursementStatus.REJECTED,
                reimbursementGuards
                        .requireReimbursement(session(member), filed.id())
                        .status());
    }

    /**
     * On an account only the member who asked keeps the books of, the sorters take the reimbursement over and read
     * its receipt although they do not read the account.
     */
    @Test
    void anAccountKeptOnlyByTheMemberFallsBackToTheSorters() {
        var solo =
                account(station.id(), account.holderId(), "Solo", false, audience(member), RestrictionAudience.empty());
        var filed = assigned(solo.id(), null);

        assertTrue(reimbursements.handled(session(keeper)).stream()
                .anyMatch(found -> found.id() == filed.id() && found.handles()));
        assertEquals(
                filed.invoiceId(),
                invoiceGuards
                        .requireInvoice(session(keeper), filed.invoiceId())
                        .invoice()
                        .id());
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE, () -> invoiceGuards.requireInvoice(session(other), filed.invoiceId()));
        reimbursements.reject(session(keeper), filed, "Bitte anderes Konto");
    }

    /**
     * Each reader is offered exactly what the service lets them do: a sorter assigns and rejects one waiting, a keeper
     * of the fund approves, returns and rejects an assigned one and pays it once approved, a sorter handling an
     * account they do not keep returns and rejects but never approves, and the member changes and withdraws their own.
     */
    @Test
    void theActionsAreWhatTheServiceAllows() {
        var waiting = file();
        var onYouth = assigned(account.id(), youth.id());
        var onLoose = assigned(loose.id(), null);

        assertEquals(List.of(ReimbursementAction.ASSIGN, ReimbursementAction.REJECT), actionsOf(keeper, waiting));
        assertEquals(List.of(ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW), actionsOf(member, waiting));
        assertEquals(
                List.of(ReimbursementAction.APPROVE, ReimbursementAction.REJECT, ReimbursementAction.RETURN),
                actionsOf(warden, onYouth));
        assertEquals(
                List.of(ReimbursementAction.ASSIGN, ReimbursementAction.REJECT, ReimbursementAction.RETURN),
                actionsOf(keeper, onLoose));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> reimbursements.approve(session(keeper), onLoose, null, gear.id(), onLoose.amountCents()));

        var approved = reimbursements.approve(session(warden), onYouth, null, gear.id(), onYouth.amountCents());
        assertEquals(List.of(ReimbursementAction.REJECT, ReimbursementAction.PAY), approved.actions());
        assertTrue(actionsOf(member, approved).isEmpty());

        reimbursements.reject(session(keeper), waiting, "Kein Beleg");
        reimbursements.reject(session(keeper), onLoose, "Falsches Konto");
        reimbursements.reject(session(warden), approved, "Doppelt");
    }

    private static List<ReimbursementAction> actionsOf(StationMember reader, FinanceReimbursement reimbursement) {
        return reimbursementGuards
                .requireReimbursement(session(reader), reimbursement.id())
                .actions();
    }

    /**
     * A sorter rejects a reimbursement still waiting to be sorted, a handler an assigned one; somebody who keeps only
     * another fund does neither.
     */
    @Test
    void rejectingTakesTheRightPerson() {
        var waiting = file();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU,
                () -> reimbursements.reject(session(warden), waiting, "Nein"));
        reimbursements.reject(session(keeper), waiting, "Kein Beleg");

        var onAccount = assigned(account.id(), null);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU,
                () -> reimbursements.reject(session(warden), onAccount, "Nein"));
        reimbursements.reject(session(second), onAccount, "Doppelt");
        assertEquals(
                ReimbursementStatus.REJECTED,
                reimbursementGuards
                        .requireReimbursement(session(member), onAccount.id())
                        .status());
    }

    /**
     * A handler or a sorter takes an assigned reimbursement back to sorting: the assignment is cleared, the receipt
     * stays, and the step is logged. Somebody who neither sorts nor handles it cannot.
     */
    @Test
    void anAssignedReimbursementReturnsToSorting() {
        var filed = assigned(account.id(), null);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU,
                () -> reimbursements.returnToSorting(session(warden), filed));

        reimbursements.returnToSorting(session(second), filed);
        var returned = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.SUBMITTED, returned.status());
        assertNull(returned.accountId());
        assertNull(returned.fundId());
        assertEquals(filed.invoiceId(), returned.invoiceId());
        assertNull(receipt(filed).accountId());
        assertTrue(new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.REIMBURSEMENT, filed.id()).stream()
                        .map(FinanceChange::action)
                        .anyMatch(action -> action == ChangeAction.RETURNED));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.returnToSorting(session(keeper), returned));

        var again = reimbursements.assign(session(keeper), returned, account.id(), youth.id(), null);
        reimbursements.returnToSorting(session(warden), again);
        reimbursements.reject(session(keeper), file(), "Aufgeräumt");
    }

    /** The member changes their reimbursement while submitted and assigned, and withdraws it; the receipt goes. */
    @Test
    void theMemberChangesAndWithdrawsUntilApproved() {
        var filed = file();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_YOURS,
                () -> reimbursements.update(session(keeper), filed, "Andere", 100, null));

        var changed = reimbursements.update(session(member), filed, "Handschuhe", 1250, null);
        assertEquals("Handschuhe", changed.description());
        assertEquals(1250, changed.amountCents());
        assertEquals(1250L, receipt(filed).amountCents());

        var assigned = reimbursements.assign(session(keeper), changed, account.id(), null, null);
        var changedAgain = reimbursements.update(session(member), assigned, "Handschuhe", 1300, null);
        assertEquals(ReimbursementStatus.ASSIGNED, changedAgain.status());
        assertEquals(account.id(), changedAgain.accountId());

        int documentId = receipt(filed).documentId();
        reimbursements.withdraw(session(member), changedAgain);
        var withdrawn = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.WITHDRAWN, withdrawn.status());
        assertNull(withdrawn.invoiceId());
        assertTrue(memberDocumentRepo.findById(documentId).isEmpty());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED, () -> reimbursements.withdraw(session(member), withdrawn));
    }

    /**
     * Approving puts the receipt on the assigned account and opens it; paying pays the receipt; undoing that payment
     * brings the reimbursement back to approved, and rejecting then keeps the reason and lets the receipt go.
     */
    @Test
    void aReimbursementIsApprovedPaidAndRejected() {
        var unsorted = file();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.approve(session(keeper), unsorted, null, gear.id(), 4590));
        var filed = reimbursements.assign(session(second), unsorted, account.id(), null, null);
        assertRefused(
                FinanceRefusal.INVOICE_CATEGORY_DIRECTION,
                () -> reimbursements.approve(session(keeper), filed, null, dues.id(), 4590));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU,
                () -> reimbursements.approve(session(other), filed, null, gear.id(), 4590));

        var approved = reimbursements.approve(session(keeper), filed, null, gear.id(), 4590);
        assertEquals(ReimbursementStatus.APPROVED, approved.status());
        assertEquals(InvoiceStatus.OPEN, receipt(filed).status());
        assertEquals(account.id(), receipt(filed).accountId());
        assertEquals(firstFundOf(account), receipt(filed).fundId());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.update(session(member), approved, "Mehr", 9999, null));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.assign(session(keeper), approved, shared.id(), null, null));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.returnToSorting(session(keeper), approved));
        assertTrue(published.stream().anyMatch(event -> event instanceof FinanceInvoiceApproved));

        var booking = reimbursements.pay(session(keeper), approved, LocalDate.now(), null, null);
        assertEquals(-4590, booking.amountCents());
        assertEquals("Stiefel", booking.purpose());
        var paid = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.PAID, paid.status());
        assertEquals(booking.id(), paid.bookingId());
        assertTrue(published.stream().anyMatch(event -> event instanceof FinanceInvoicePaid));

        var receipt = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(FinanceRefusal.INVOICE_IS_RECEIPT, () -> invoices.delete(financeActor(session(keeper)), receipt));
        payments.undo(session(keeper), receipt, receipt.invoice().bookingId());
        var approvedAgain = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.APPROVED, approvedAgain.status());

        var part = reimbursements.pay(session(keeper), approvedAgain, LocalDate.now(), 1000L, null);
        var partly = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.APPROVED, partly.status());
        assertEquals(1000L, partly.paidCents());
        assertEquals(List.of(ReimbursementAction.PAY), actionsOf(keeper, partly));
        assertRefused(
                FinanceRefusal.CLAIM_HAS_PAYMENTS, () -> reimbursements.reject(session(keeper), partly, "Doppelt"));
        assertRefused(
                FinanceRefusal.CLAIM_HAS_PAYMENTS,
                () -> closing.close(
                        partly, ReimbursementOutcome.WITHDRAWN, "", Set.of(InvoiceStatus.INBOX, InvoiceStatus.OPEN)));
        payments.undo(
                session(keeper),
                invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow(),
                part.id());
        var open = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.INVOICE_IS_RECEIPT,
                () -> invoices.setCancelled(financeActor(session(keeper)), open, true));

        assertRefused(
                FinanceRefusal.REJECT_REASON_MISSING, () -> reimbursements.reject(session(keeper), approvedAgain, " "));
        reimbursements.reject(session(keeper), approvedAgain, "Doppelt eingereicht");
        var rejected = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.REJECTED, rejected.status());
        assertEquals("Doppelt eingereicht", rejected.rejectReason());
        assertNull(rejected.invoiceId());
        assertTrue(published.stream().anyMatch(event -> event instanceof ReimbursementRejected));
    }

    /**
     * The bookkeeper of a fund approves on their fund and pays it; a fund of the account they do not keep is refused,
     * and so is a fund of another account. A keeper of the whole account approves on another fund of it, which moves
     * the reimbursement there.
     */
    @Test
    void approvingStaysWithinTheAssignedAccount() {
        var onYouth = assigned(account.id(), youth.id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> reimbursements.approve(session(warden), onYouth, firstFundOf(account), gear.id(), 4590));
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> reimbursements.approve(session(keeper), onYouth, foreignFund.id(), gear.id(), 4590));
        var approved = reimbursements.approve(session(warden), onYouth, null, gear.id(), 4590);
        assertEquals(youth.id(), receipt(onYouth).fundId());
        reimbursements.pay(session(warden), approved, LocalDate.now(), null, null);
        assertEquals(
                ReimbursementStatus.PAID,
                reimbursementGuards
                        .requireReimbursement(session(member), onYouth.id())
                        .status());

        var onFirst = assigned(account.id(), null);
        var moved = reimbursements.approve(session(keeper), onFirst, youth.id(), gear.id(), 4590);
        assertEquals(youth.id(), moved.fundId());
        assertEquals(youth.id(), receipt(onFirst).fundId());
        reimbursements.reject(session(warden), moved, "Aufgeräumt");
    }

    /**
     * An approval read before the reimbursement was returned to sorting or assigned elsewhere is refused and books
     * nothing, so the reimbursement stays where it was sent.
     */
    @Test
    void approvingRefusesAnAssignmentThatChanged() {
        var stale = assigned(account.id(), null);
        reimbursements.returnToSorting(session(second), stale);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.approve(session(keeper), stale, null, gear.id(), 4590));
        assertEquals(InvoiceStatus.INBOX, receipt(stale).status());
        assertNull(receipt(stale).accountId());

        var current = reimbursementGuards.requireReimbursement(session(keeper), stale.id());
        var moved = reimbursements.assign(session(keeper), current, account.id(), youth.id(), null);
        var before = reimbursements.assign(session(second), moved, shared.id(), null, null);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.approve(session(keeper), moved, null, gear.id(), 4590));
        assertEquals(shared.id(), receipt(stale).accountId());
        assertEquals(
                ReimbursementStatus.ASSIGNED,
                reimbursementGuards
                        .requireReimbursement(session(member), stale.id())
                        .status());
        reimbursements.reject(session(keeper), before, "Aufgeräumt");
    }

    /** Assigning and approving refuse an archived account or category. */
    @Test
    void approvingRefusesWhatIsArchived() {
        var filed = assigned(shared.id(), null);
        var closed =
                account(station.id(), shared.holderId(), "Alt", false, audience(keeper), RestrictionAudience.empty());
        var old = categories.create(station.id(), new CategoryDraft(null, "Alt", CategoryDirection.EXPENSE));
        setup.setArchived(closed.id(), true, SYSTEM_ACTOR);
        categories.setArchived(old.id(), true);
        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> reimbursements.assign(session(keeper), filed, closed.id(), null, null));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_ARCHIVED,
                () -> reimbursements.approve(session(keeper), filed, null, old.id(), 4590));
        setup.setArchived(shared.id(), true, SYSTEM_ACTOR);
        try {
            assertFalse(actionsOf(keeper, filed).contains(ReimbursementAction.APPROVE));
            assertRefused(
                    FinanceRefusal.ACCOUNT_ARCHIVED,
                    () -> reimbursements.approve(session(keeper), filed, null, gear.id(), 4590));
        } finally {
            setup.setArchived(shared.id(), false, SYSTEM_ACTOR);
        }
        reimbursements.reject(session(keeper), filed, "Aufgeräumt");
    }

    /** Approval is refused when the member changed the amount after the bookkeeper looked at it. */
    @Test
    void approvingRefusesAnAmountThatChanged() {
        var filed = assigned(account.id(), null);
        reimbursements.update(session(member), filed, "Stiefel", 5000, null);

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.approve(session(keeper), filed, null, gear.id(), 4590));
        assertEquals(InvoiceStatus.INBOX, receipt(filed).status());
        reimbursements.approve(session(keeper), filed, null, gear.id(), 5000);
    }

    /** A withdrawal read before the approval, or a rejection read before the payment, is refused and keeps the receipt. */
    @Test
    void closingRefusesAReceiptThatMovedOn() {
        var filed = assigned(account.id(), null);
        reimbursements.approve(session(keeper), filed, null, gear.id(), 4590);
        assertRefused(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED, () -> reimbursements.withdraw(session(member), filed));
        assertEquals(InvoiceStatus.OPEN, receipt(filed).status());

        var approved = reimbursementGuards.requireReimbursement(session(keeper), filed.id());
        reimbursements.pay(session(second), approved, LocalDate.now(), null, null);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.reject(session(keeper), approved, "Doppelt"));
        assertEquals(InvoiceStatus.PAID, receipt(filed).status());
        assertEquals(
                ReimbursementStatus.PAID,
                reimbursementGuards
                        .requireReimbursement(session(member), filed.id())
                        .status());
    }

    /**
     * Nobody approves, pays or rejects their own reimbursement; another bookkeeper does. Its receipt moves only
     * through the reimbursement, so it is neither changed nor approved as an invoice.
     */
    @Test
    void aSecondPersonActsOnOnesOwnReimbursement() {
        var filed = reimbursements.assign(session(second), fileAs(keeper), account.id(), null, null);
        var listed = reimbursements.handled(session(keeper)).stream()
                .filter(found -> found.id() == filed.id())
                .findFirst()
                .orElseThrow();
        assertFalse(listed.handles());
        assertFalse(listed.sorts());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> reimbursements.approve(session(keeper), filed, null, gear.id(), 4590));
        assertRefused(FinanceRefusal.REIMBURSEMENT_OWN, () -> reimbursements.reject(session(keeper), filed, "Nein"));
        assertRefused(FinanceRefusal.REIMBURSEMENT_OWN, () -> reimbursements.returnToSorting(session(keeper), filed));
        var complete = receipt(filed);
        invoiceRepo
                .update(
                        complete.id(),
                        InvoiceStatus.INBOX,
                        draftOf(complete, account.id(), gear.id()),
                        complete.counterpartyName())
                .orElseThrow();
        var inbox = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(FinanceRefusal.INVOICE_IS_RECEIPT, () -> invoices.approve(financeActor(session(second)), inbox));
        assertRefused(
                FinanceRefusal.INVOICE_IS_RECEIPT,
                () -> invoices.update(
                        financeActor(session(second)), inbox, draftOf(inbox.invoice(), account.id(), gear.id())));

        var approved = reimbursements.approve(session(second), filed, null, gear.id(), 4590);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> reimbursements.pay(session(keeper), approved, LocalDate.now(), null, null));
        var open = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> payments.pay(session(keeper), open, LocalDate.now(), null, null));

        payments.pay(session(second), open, LocalDate.now(), null, null);
        var paidReceipt = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> payments.undo(
                        session(keeper), paidReceipt, paidReceipt.invoice().bookingId()));
        assertTrue(
                invoiceGuards.requireInvoice(session(keeper), filed.invoiceId()).ownReceipt());
        assertEquals(
                ReimbursementStatus.PAID,
                reimbursementGuards
                        .requireReimbursement(session(keeper), filed.id())
                        .status());
    }

    /**
     * The overview counts the reimbursements waiting to be sorted apart from the ones the caller approves or pays, the
     * ones filed first listed first.
     */
    @Test
    void theOverviewSplitsSortingFromHandling() {
        var before = reimbursements.open(session(second));
        file();
        var sorted = assigned(shared.id(), null);

        var open = reimbursements.open(session(second));
        assertEquals(before.toSort().count() + 1, open.toSort().count());
        assertEquals(before.toHandle().count() + 1, open.toHandle().count());
        assertEquals(before.toHandle().totalCents() + 4590, open.toHandle().totalCents());
        assertEquals(Math.min(5, open.toSort().count()), open.toSort().first().size());
        var filedAt = open.toSort().first().stream()
                .map(FinanceReimbursement::createdAt)
                .toList();
        assertEquals(filedAt.stream().sorted().toList(), filedAt);
        assertTrue(open.toHandle().first().stream().anyMatch(found -> found.id() == sorted.id()));
        assertEquals(0, reimbursements.open(session(other)).toSort().count());
        assertEquals(0, reimbursements.open(session(other)).toHandle().count());
        assertEquals(0, reimbursements.open(session(warden)).toSort().count());
    }

    /**
     * The lean count of the sidebar matches the overview for every reader: the sorter who also keeps the books, the
     * member who filed them, and members who neither sort nor keep books.
     */
    @Test
    void theWaitingCountMatchesTheOverview() {
        file();
        assigned(shared.id(), null);
        var approved = assigned(shared.id(), null);
        reimbursements.approve(session(second), approved, null, gear.id(), 4590);

        assertTrue(reimbursements.waitingCount(station.id(), financeActor(session(second))) >= 3);
        for (var reader : List.of(second, keeper, other, warden)) {
            var open = reimbursements.open(session(reader));
            assertEquals(
                    open.toSort().count() + open.toHandle().count(),
                    reimbursements.waitingCount(station.id(), financeActor(session(reader))));
        }
    }

    /**
     * Before a member is marked former, the finances show their open claims, their running reimbursements and the
     * accounts nobody else keeps the books of. Kinds and counts show to everybody asking; the amounts only to a reader
     * of every account they come from, and those of reimbursements not yet sorted to whoever sorts them. With finance
     * switched off nothing shows.
     */
    @Test
    void theLeavingCheckShowsWhatStaysOpen() {
        var leaver = person(station, "leaver-check", "Lea");
        var unsorted = fileAs(leaver);
        reimbursements.assign(session(keeper), fileAs(leaver), account.id(), null, null);
        billed(leaver, 1200L);
        var alone = account(
                station.id(), account.holderId(), "Nur Lea", true, audience(leaver), RestrictionAudience.empty());
        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(station.id(), StationModule.FINANCE)).thenReturn(true);
        var check = leavingCheck(modules);

        var forKeeper = check.openPoints(session(keeper), leaver.id());
        assertEquals(
                List.of(
                        new LeavingPoint(LeavingPointKind.OPEN_CLAIMS, 1, 1200L, null),
                        new LeavingPoint(LeavingPointKind.RUNNING_REIMBURSEMENTS, 2, 9180L, null),
                        new LeavingPoint(LeavingPointKind.SOLE_ACCOUNT_KEEPER, 1, null, "Nur Lea")),
                forKeeper);
        assertEquals(
                List.of(
                        new LeavingPoint(LeavingPointKind.OPEN_CLAIMS, 1, null, null),
                        new LeavingPoint(LeavingPointKind.RUNNING_REIMBURSEMENTS, 2, null, null),
                        new LeavingPoint(LeavingPointKind.SOLE_ACCOUNT_KEEPER, 1, null, "Nur Lea")),
                check.openPoints(session(other), leaver.id()));
        assertEquals(
                List.of(new SoleHolding(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, alone.id())),
                check.soleHoldings(station.id(), leaver.id()));
        assertFalse(
                check.soleHoldings(station.id(), keeper.id())
                        .contains(new SoleHolding(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, account.id())),
                "a place kept by two is kept by nobody alone");
        assertEquals(ReimbursementStatus.SUBMITTED, unsorted.status());

        when(modules.isOn(station.id(), StationModule.FINANCE)).thenReturn(false);
        assertTrue(check.openPoints(session(keeper), leaver.id()).isEmpty());
        assertTrue(check.soleHoldings(station.id(), leaver.id()).isEmpty());
    }

    /**
     * A member marked former keeps their real address on each running reimbursement, and the treasurers of the places
     * concerned hear of it: the bookkeepers of an assigned one, the sorters and finance managers for one not yet sorted
     * and for an account the member kept alone, which the notice lists. An address that is no address is not kept, and
     * a member with nothing open is no notice.
     */
    @Test
    void aLeavingMemberKeepsTheirAddressAndTheTreasurersHear() {
        var leaver = person(station, "leaver-left", "Leo");
        var unsorted = fileAs(leaver);
        var sorted = reimbursements.assign(session(keeper), fileAs(leaver), account.id(), null, null);
        var alone = account(
                station.id(), account.holderId(), "Nur Leo", true, audience(leaver), RestrictionAudience.empty());
        var notifier = mock(Notifier.class);
        var leavers = leavers(notifier);
        var reimbursementRepo = new FinanceReimbursementRepository();

        leavers.memberLeft(new MemberMarkedFormer(
                station.id(),
                leaver.id(),
                List.of(new SoleHolding(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, alone.id())),
                "leo@example.org"));

        assertEquals(
                "leo@example.org", reimbursementRepo.formerMailOf(unsorted.id()).orElseThrow());
        assertEquals(
                "leo@example.org", reimbursementRepo.formerMailOf(sorted.id()).orElseThrow());
        var audience = ArgumentCaptor.forClass(StationAudience.class);
        var data = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier).notify(audience.capture(), eq(NotificationType.FINANCE_MEMBER_LEFT), data.capture(), any());
        assertTrue(audience.getValue().memberIds().containsAll(Set.of(keeper.id(), second.id())));
        assertEquals(
                Set.of(StationPermission.FINANCE_MANAGER), audience.getValue().permissions());
        assertTrue(audience.getValue().excluded().contains(leaver.id()));
        var params = (NotificationParams.MemberLeft) data.getValue().params();
        assertNull(params.claims(), "no open claim is no count");
        assertEquals(2, params.reimbursements());
        assertEquals("Nur Leo", params.soleOf());
        assertEquals("REIMBURSEMENTS_SOLE", params.variant());

        var unmailed = person(station, "leaver-unmailed", "Uwe");
        var kept = fileAs(unmailed);
        leavers.memberLeft(new MemberMarkedFormer(station.id(), unmailed.id(), List.of(), "keine Adresse"));
        assertTrue(reimbursementRepo.formerMailOf(kept.id()).isEmpty());

        var settled = person(station, "leaver-settled", "Sara");
        leavers.memberLeft(new MemberMarkedFormer(station.id(), settled.id(), List.of(), "sara@example.org"));
        verify(notifier, times(2)).notify(any(), eq(NotificationType.FINANCE_MEMBER_LEFT), any(), any());
    }

    /**
     * A fund only the leaving member keeps counts as kept alone only while nobody keeps its whole account either; then
     * the notice goes to the finance managers, never to nobody. A fund whose account others keep is not kept alone.
     */
    @Test
    void aFundKeptAloneOnAnAccountNobodyElseKeepsReachesTheManagers() {
        var leaver = person(station, "leaver-fund", "Fiona");
        var bare = account(
                station.id(),
                account.holderId(),
                "Ohne Kassenwart",
                true,
                RestrictionAudience.empty(),
                RestrictionAudience.empty());
        var bareFund = fundService()
                .create(
                        bare,
                        new FundDraft("Zeltlager", bare.holderId(), null),
                        audience(leaver),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .fund();
        var kept = account(
                station.id(),
                account.holderId(),
                "Mit Kassenwart",
                true,
                audience(keeper),
                RestrictionAudience.empty());
        var keptFund = fundService()
                .create(
                        kept,
                        new FundDraft("Ausflug", kept.holderId(), null),
                        audience(leaver),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .fund();
        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(station.id(), StationModule.FINANCE)).thenReturn(true);

        var holdings = leavingCheck(modules).soleHoldings(station.id(), leaver.id());
        assertTrue(holdings.contains(new SoleHolding(RestrictionType.FINANCE_FUND_BOOKKEEPERS, bareFund.id())));
        assertFalse(holdings.contains(new SoleHolding(RestrictionType.FINANCE_FUND_BOOKKEEPERS, keptFund.id())));

        var notifier = mock(Notifier.class);
        leavers(notifier)
                .memberLeft(new MemberMarkedFormer(
                        station.id(),
                        leaver.id(),
                        List.of(new SoleHolding(RestrictionType.FINANCE_FUND_BOOKKEEPERS, bareFund.id())),
                        null));
        var audience = ArgumentCaptor.forClass(StationAudience.class);
        var data = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier).notify(audience.capture(), eq(NotificationType.FINANCE_MEMBER_LEFT), data.capture(), any());
        assertEquals(
                Set.of(StationPermission.FINANCE_MANAGER), audience.getValue().permissions());
        var params = (NotificationParams.MemberLeft) data.getValue().params();
        assertEquals("Zeltlager (Ohne Kassenwart)", params.soleOf());
        assertEquals("SOLE", params.variant());
    }

    /**
     * A member who left gets plain mails about their reimbursement at the address kept on it: approved and paid out keep
     * the address, turned down removes it with the mail. Without a kept address no mail goes, and an address that fails
     * the strict check is removed unmailed.
     */
    @Test
    void aFormerMemberIsMailedUntilTheReimbursementIsDone() {
        var leaver = person(station, "leaver-mailed", "Mia");
        var first = fileAs(leaver);
        var second = fileAs(leaver);
        var third = fileAs(leaver);
        var reimbursementRepo = new FinanceReimbursementRepository();
        reimbursementRepo.setFormerMail(first.id(), "mia@example.org");
        reimbursementRepo.setFormerMail(second.id(), "kaputt");
        reimbursementRepo.setFormerMail(third.id(), "mia@example.org");
        var email = mock(EmailService.class);
        var mail = new FormerClaimantMail(reimbursementRepo, email, stationRepo, memberNameResolver);

        mail.send(station.id(), first.id(), leaver.id(), ReimbursementMailStep.APPROVED, "Stiefel", "");
        verify(email)
                .sendReimbursementProgress(
                        eq("mia@example.org"),
                        any(),
                        eq(station.id()),
                        eq(station.name()),
                        eq(ReimbursementMailStep.APPROVED),
                        eq("Stiefel"),
                        eq(""),
                        any());
        assertTrue(reimbursementRepo.formerMailOf(first.id()).isPresent(), "approved is not done yet");

        mail.send(station.id(), first.id(), leaver.id(), ReimbursementMailStep.REJECTED, "Stiefel", "Kein Beleg");
        verify(email)
                .sendReimbursementProgress(
                        eq("mia@example.org"),
                        any(),
                        eq(station.id()),
                        eq(station.name()),
                        eq(ReimbursementMailStep.REJECTED),
                        eq("Stiefel"),
                        eq("Kein Beleg"),
                        any());
        assertTrue(reimbursementRepo.formerMailOf(first.id()).isEmpty());

        mail.send(station.id(), first.id(), leaver.id(), ReimbursementMailStep.PAID, "Stiefel", "");
        mail.send(station.id(), second.id(), leaver.id(), ReimbursementMailStep.PAID, "Stiefel", "");
        assertTrue(reimbursementRepo.formerMailOf(second.id()).isEmpty());
        mail.send(station.id(), third.id(), leaver.id(), ReimbursementMailStep.PAID, "Stiefel", "");
        assertTrue(
                reimbursementRepo.formerMailOf(third.id()).isPresent(),
                "paid out keeps the address for the sweep, should the payment be undone");
        verify(email, times(3)).sendReimbursementProgress(any(), any(), anyInt(), any(), any(), any(), any(), any());
    }

    /**
     * Once a day a former member's bank details go once nothing is open with them, logged for the system; a running
     * reimbursement keeps them. A mail address kept on a reimbursement that is done meanwhile goes as well.
     */
    @Test
    void theDailySweepLetsGoOfWhatIsSettled() {
        var leaver = person(station, "leaver-swept", "Sven");
        var running = fileAs(leaver);
        var book = new FinanceAddressBookRepository();
        book.saveBank(leaver.id(), "Sven Test", "DE89370400440532013000", null);
        var reimbursementRepo = new FinanceReimbursementRepository();
        reimbursementRepo.setFormerMail(running.id(), "sven@example.org");
        stationMemberRepo.setFormer(leaver.id(), true);
        var leavers = leavers(mock(Notifier.class));

        leavers.removeSettledBanks();
        leavers.forgetDoneMailAddresses();
        assertTrue(book.bankOf(leaver.id()).isPresent(), "a running reimbursement keeps the bank details");
        assertTrue(reimbursementRepo.formerMailOf(running.id()).isPresent());

        reimbursements.withdraw(session(leaver), running);
        leavers.forgetDoneMailAddresses();
        assertTrue(reimbursementRepo.formerMailOf(running.id()).isEmpty());
        assertTrue(leavers.removeSettledBanks() >= 1);
        assertTrue(book.bankOf(leaver.id()).isEmpty());
        var removal = new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.MEMBER_BANK, leaver.id()).stream()
                        .filter(change -> change.action() == ChangeAction.DELETED)
                        .findFirst()
                        .orElseThrow();
        assertEquals(ChangeActorKind.SYSTEM, removal.actorKind());
        assertEquals(
                "finance-former-members", leavers.scheduledTasks().getFirst().name());
    }

    /** An outgoing invoice to a member on the account, approved, so it is an open claim they owe. */
    private static void billed(StationMember who, long amountCents) {
        var actor = financeActor(session(keeper));
        var arrived = invoices.upload(
                actor,
                account.id(),
                null,
                invoices.requestFile(station.id(), TestUploads.of("rechnung.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.OUTGOING);
        var filled = invoices.update(
                actor,
                arrived,
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        account.id(),
                        dues.id(),
                        null,
                        who.id(),
                        null,
                        "R-" + who.id(),
                        null,
                        null,
                        amountCents,
                        null,
                        null,
                        null,
                        null));
        invoices.approve(actor, filled);
    }

    private static FinanceFundService fundService() {
        return new FinanceFundService(
                new FinanceFundRepository(),
                new FinanceAccountRepository(),
                new FinanceHolderRepository(),
                new FinanceBookingRepository(),
                financeAccess(),
                restrictionService,
                financeChanges());
    }

    private static FinanceLeavingCheck leavingCheck(ModuleAvailability modules) {
        return new FinanceLeavingCheck(
                modules,
                new FinanceClaimRepository(),
                new FinanceReimbursementRepository(),
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                handlers(),
                financeAccess());
    }

    private static FinanceLeavers leavers(Notifier notifier) {
        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(anyInt(), eq(StationModule.FINANCE))).thenReturn(true);
        return new FinanceLeavers(
                modules,
                new FinanceClaimRepository(),
                new FinanceReimbursementRepository(),
                new FinanceAddressBookRepository(),
                new FinanceAddressBookService(
                        new FinanceAddressBookRepository(),
                        financeAccess(),
                        new PaymentCodeService(),
                        financeChanges(),
                        new DomainEventBus(Set.of())),
                leavingCheck(modules),
                handlers(),
                memberNameResolver,
                notifier);
    }

    /**
     * A reimbursement names the appointment the money was laid out for. Its member reads the appointment's name;
     * whoever sorts it also reads the budget the appointment spends, as a hint where to assign it and which category
     * its money counts on. The member may take the appointment off again.
     */
    @Test
    void aReimbursementNamesItsAppointment() {
        var camp = eventRepo.create(
                station.id(),
                "Zeltlager",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                Instant.parse("2026-06-01T08:00:00Z"),
                Instant.parse("2026-06-07T08:00:00Z"),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        var budget = new FinanceBudgetRepository()
                .create(
                        station.id(),
                        new BudgetDraft(gear.id(), account.id(), null, "Lager", 2026, 10_000, 0, null, youth.id()));
        new FinanceEventBudgetRepository().setForEvent(camp.id(), budget.id());

        var filed = reimbursements.submit(
                session(member), TestUploads.of("beleg.pdf", "application/pdf", PDF), "Zelt", 1000, camp.id());

        assertEquals(camp.id(), filed.eventId());
        assertEquals("Zeltlager", filed.eventName());
        assertNull(filed.budgetHint(), "the member is not shown the budget");
        when(eventBudgets.readableBudgetIds(any()))
                .thenAnswer(
                        call -> Objects.equals(call.<FinanceActor>getArgument(0).memberId(), keeper.id())
                                ? Set.of(budget.id())
                                : Set.of());
        var hint = Objects.requireNonNull(hintOf(keeper, filed));
        assertEquals(budget.id(), hint.budgetId());
        assertEquals("Lager", hint.name());
        assertEquals(gear.id(), hint.categoryId());
        var forSorter = Objects.requireNonNull(hintOf(second, filed), "a sorter not reading the budget sees its place");
        assertNull(forSorter.budgetId());
        assertNull(forSorter.name());
        assertNull(forSorter.categoryId());
        assertEquals(account.id(), forSorter.accountId());
        assertEquals(youth.id(), forSorter.fundId());
        assertTrue(hint.counts(account.id(), youth.id()));
        assertFalse(hint.counts(account.id(), firstFundOf(account)));
        assertFalse(hint.counts(shared.id(), null));
        assertTrue(new ReimbursementBudgetHint(1, "Ganz", null, null, gear.id()).counts(shared.id(), null));

        var onYouth = reimbursements.assign(session(keeper), filed, account.id(), youth.id(), null);
        var forWarden =
                Objects.requireNonNull(hintOf(warden, onYouth), "the fund's handler sees the budget's category");
        assertNull(forWarden.budgetId());
        assertNull(forWarden.accountId(), "a handler who does not sort is not shown where the budget is kept");
        assertEquals(gear.id(), forWarden.categoryId(), "the budget counts the warden's fund");
        var onAccount = reimbursements.assign(session(keeper), onYouth, account.id(), firstFundOf(account), null);
        var forSecond = Objects.requireNonNull(hintOf(second, onAccount));
        assertNull(forSecond.categoryId(), "the budget does not count the account's first fund");
        assertNull(hintOf(viewer, onAccount), "a reader who neither sorts nor handles sees no budget");
        doReturn(Set.of()).when(eventBudgets).readableBudgetIds(any());

        var changed = reimbursements.update(session(member), onAccount, "Zelt", 1000, null);
        assertNull(changed.eventId());
        assertNull(changed.eventName());
        reimbursements.withdraw(session(member), changed);
    }

    private static @Nullable ReimbursementBudgetHint hintOf(StationMember reader, FinanceReimbursement reimbursement) {
        return reimbursements.handled(session(reader)).stream()
                .filter(found -> found.id() == reimbursement.id())
                .findFirst()
                .map(FinanceReimbursement::budgetHint)
                .orElse(null);
    }

    private static FinanceReimbursement file() {
        return fileAs(member);
    }

    private static FinanceReimbursement fileAs(StationMember who) {
        return reimbursements.submit(
                session(who), TestUploads.of("beleg.pdf", "application/pdf", PDF), "Stiefel", 4590, null);
    }

    private static FinanceReimbursement file(String description, long amountCents) {
        return reimbursements.submit(
                session(member), TestUploads.of("beleg.pdf", "application/pdf", PDF), description, amountCents, null);
    }

    /** A reimbursement of the member, assigned by a sorter. */
    private static FinanceReimbursement assigned(int accountId, Integer fundId) {
        return reimbursements.assign(session(keeper), file(), accountId, fundId, null);
    }

    private static int firstFundOf(FinanceAccount of) {
        return new FinanceFundRepository().findByAccount(of.id()).getFirst().id();
    }

    private static ReimbursementHandlers handlers() {
        return new ReimbursementHandlers(
                new FinanceAccountRepository(), new FinanceFundRepository(), restrictionService);
    }

    private static FinanceInvoice receipt(FinanceReimbursement reimbursement) {
        return invoiceRepo.findById(reimbursement.invoiceId()).orElseThrow();
    }

    private static InvoiceDraft draftOf(FinanceInvoice invoice, Integer accountId, Integer categoryId) {
        return new InvoiceDraft(
                invoice.direction(),
                accountId,
                categoryId,
                null,
                invoice.memberId(),
                null,
                invoice.invoiceNumber(),
                invoice.invoiceDate(),
                invoice.dueDate(),
                invoice.amountCents(),
                invoice.vatRatePermille(),
                invoice.vatCents(),
                invoice.note());
    }

    private static StationMember person(Station at, String key, String firstName) {
        var person = accountRepo.create("reimburse-" + key + "@test.com", firstName, "Test");
        people.add(person);
        return stationMemberRepo.create(at.id(), person.id());
    }

    private static FinanceAccount account(
            int stationId,
            int holderId,
            String name,
            boolean open,
            RestrictionAudience bookkeepers,
            RestrictionAudience viewers) {
        return setup.createAccount(
                        stationId,
                        new AccountDraft(holderId, name, AccountKind.CASH, null, null, null, open),
                        bookkeepers,
                        viewers,
                        SYSTEM_ACTOR)
                .account();
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience audience(StationMember... who) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                List.of(who).stream().map(StationMember::id).toList(),
                RestrictionMode.AND);
    }

    private static <T extends DomainEvent> DomainEventHandler<T> recorder(Class<T> type) {
        return new DomainEventHandler<>() {
            @Override
            public Class<T> eventType() {
                return type;
            }

            @Override
            public void handle(T event) {
                published.add(event);
            }
        };
    }
}
