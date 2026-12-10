/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceOverview;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.notifications.entity.Audience;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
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
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The finance overview follows the reading rules of what it sums up, budgets show their use, and the public
 * budget block answers only for a station that opens its budgets to the public.
 */
class FinanceOverviewServiceTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final LocalDate DAY =
            LocalDate.now().getDayOfYear() > 3 ? LocalDate.now().minusDays(2) : LocalDate.now();

    private static FinanceOverviewService overview;
    private static FinanceBudgetService budgets;
    private static FinanceBookingService bookings;
    private static FinanceSetupService setup;
    private static FinanceInvoiceService invoices;
    private static FinanceInvoiceGuards invoiceGuards;
    private static FinanceCategoryService categories;
    private static FinanceAddressBookService addressBook;
    private static FinanceDuesService duesService;

    private static Station station;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account managerAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember manager;
    private static FinanceAccount kept;
    private static FinanceAccount seen;
    private static FinanceCategory gear;
    private static FinanceCategory dues;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var invoiceRepo = new FinanceInvoiceRepository();
        var addressRepo = new FinanceAddressBookRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(addressRepo, stationMemberRepo, memberNameResolver);
        bookings = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        budgets = new FinanceBudgetService(
                new FinanceBudgetRepository(),
                categoryRepo,
                accounts,
                bookingRepo,
                access,
                restrictionService,
                stationRepo,
                financeChanges());
        var overviewDocuments = newDocumentService();
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                overviewDocuments,
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(
                        invoiceRepo,
                        accounts,
                        categoryRepo,
                        overviewDocuments,
                        new InvoiceFileReader(),
                        new FinanceAddressBookRepository()),
                new FinanceReimbursementRepository(),
                new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService),
                new DomainEventBus(Set.of()),
                financeChanges(),
                new FinanceBookingRepository());
        invoiceGuards = new FinanceInvoiceGuards(invoices, financeAccess());
        addressBook = new FinanceAddressBookService(
                addressRepo, access, new PaymentCodeService(), financeChanges(), new DomainEventBus(Set.of()));
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        duesService = new FinanceDuesService(
                new FinanceDuesRepository(),
                invoiceRepo,
                access,
                accounts,
                new FinanceHolderRepository(),
                categoryRepo,
                bookings,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                new DomainEventBus(Set.of()));
        overview = new FinanceOverviewService(
                access,
                bookings,
                budgets,
                invoices,
                openReimbursements(),
                duesService,
                addressBook,
                bookingRepo,
                categoryRepo,
                new ModuleAvailability(stationRepo, clusterRepo),
                stationRepo);
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());

        station = stationRepo.create("Finance Overview Station");
        keeperAccount = accountRepo.create("overview-keeper@test.com", "Karl", "Keeper");
        viewerAccount = accountRepo.create("overview-viewer@test.com", "Vera", "Viewer");
        managerAccount = accountRepo.create("overview-manager@test.com", "Mona", "Manager");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        manager = stationMemberRepo.create(station.id(), managerAccount.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        kept = setup.createAccount(station.id(), draft(holder.id(), "Kasse"), only(keeper), nobody(), SYSTEM_ACTOR)
                .account();
        seen = setup.createAccount(station.id(), draft(holder.id(), "Giro"), only(keeper), only(viewer), SYSTEM_ACTOR)
                .account();
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));

        var keeperSession = stationSession(keeper);
        book(keeperSession, kept, -15_000, gear);
        book(keeperSession, seen, -2_000, gear);
        book(keeperSession, seen, 5_000, dues);
        bookings.transfer(keeperSession, new TransferDraft(kept.id(), seen.id(), DAY, 1_000, "Einzahlung"));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(managerAccount.id());
    }

    /**
     * Missing dues show to the readers of their plan's account, the ones due first ahead; what a member chose to pay
     * above the least they owe is not missing.
     */
    @Test
    void missingDuesShowToTheReadersOfTheirPlansAccount() {
        var keeperSession = stationSession(keeper);
        duesService.create(
                keeperSession,
                kept.id(),
                new DuesPlanDraft(dues.id(), "Kasse 2026", 2026, 3000L, LocalDate.of(2026, 6, 30), List.of()),
                only(viewer));
        duesService.create(
                keeperSession,
                seen.id(),
                new DuesPlanDraft(dues.id(), "Giro 2026", 2026, 6000L, LocalDate.of(2026, 3, 31), List.of()),
                only(viewer));

        var keeperRead = overview.overview(keeperSession).missingDues();
        var viewerRead = overview.overview(stationSession(viewer)).missingDues();

        assertEquals(2, keeperRead.count());
        assertEquals(9_000, keeperRead.leftCents());
        assertEquals(
                List.of("Giro 2026", "Kasse 2026"),
                keeperRead.first().stream().map(entry -> entry.planName()).toList());
        assertEquals(1, viewerRead.count());
        assertEquals(6_000, viewerRead.leftCents());
        assertEquals(0, overview.overview(managerSession()).missingDues().count());

        var free = duesService.create(
                keeperSession,
                kept.id(),
                new DuesPlanDraft(dues.id(), "Frei 2026", 2026, 1000L, LocalDate.of(2026, 9, 30), List.of(), true),
                only(viewer));
        var chosen = duesService.entries(keeperSession, free).getFirst();
        duesService.setOwnAmount(stationSession(viewer), chosen, 2500L);
        assertEquals(10_000, overview.overview(keeperSession).missingDues().leftCents());
    }

    /** A viewer sees the accounts they read and the category sums of those accounts only. */
    @Test
    void aViewerSeesTheirAccountsOnly() {
        var read = overview.overview(stationSession(viewer));

        assertEquals(
                List.of(seen.id()), read.accounts().stream().map(a -> a.id()).toList());
        var giro = read.accounts().getFirst();
        assertEquals(5_000, giro.incomeCents());
        assertEquals(2_000, giro.expenseCents());
        assertEquals(4_000, giro.balanceCents());
        var gearSum = categorySum(read, gear);
        assertEquals(2_000, gearSum.expenseCents());
        assertEquals(5_000, categorySum(read, dues).incomeCents());

        var keeperRead = overview.overview(stationSession(keeper));
        assertEquals(2, keeperRead.accounts().size());
        assertEquals(17_000, categorySum(keeperRead, gear).expenseCents());
    }

    /** Holding the finance permission without a role on an account shows no account and no sums. */
    @Test
    void aManagerWithoutARoleSeesNoAccounts() {
        var read = overview.overview(stationSession(manager, StationPermission.FINANCE_MANAGER));

        assertTrue(read.accounts().isEmpty());
        assertTrue(read.categories().isEmpty());
        assertTrue(read.openInvoices().next().stream().allMatch(invoice -> invoice.accountId() == null));
    }

    /** Invoices in the inbox show for those who sort it; open ones for the readers of their account. */
    @Test
    void inboxInvoicesShowOnlyForSorters() {
        var keeperSession = stationSession(keeper);
        var inbox = upload(keeperSession);
        var onSeen = upload(keeperSession);
        var open = invoices.approve(
                financeActor(keeperSession),
                invoices.update(financeActor(keeperSession), onSeen, invoice(seen.id(), 3_000L, DAY.plusDays(10))));
        var onKept = upload(keeperSession);
        invoices.approve(
                financeActor(keeperSession),
                invoices.update(financeActor(keeperSession), onKept, invoice(kept.id(), 4_000L, DAY.plusDays(5))));

        var viewerIds = invoiceIds(overview.overview(stationSession(viewer)));
        assertEquals(List.of(open.invoice().id()), viewerIds);

        var keeperRead = overview.overview(keeperSession).openInvoices();
        assertEquals(3, keeperRead.count());
        assertEquals(7_000, keeperRead.payableCents());
        assertEquals(onKept.invoice().id(), keeperRead.next().getFirst().id());
        assertEquals(inbox.invoice().id(), keeperRead.next().getLast().id());

        var managerIds = invoiceIds(overview.overview(stationSession(manager, StationPermission.FINANCE_MANAGER)));
        assertEquals(List.of(inbox.invoice().id()), managerIds);
        assertTrue(invoiceIds(overview.overview(stationSession(viewer))).stream()
                .noneMatch(id -> id == inbox.invoice().id()));

        invoices.delete(financeActor(keeperSession), inbox);
        invoices.delete(financeActor(keeperSession), open);
        invoices.delete(
                financeActor(keeperSession),
                invoiceGuards.requireInvoice(keeperSession, onKept.invoice().id()));
    }

    /**
     * The use of a budget kept for an account stays with the account's readers: neither a finance manager
     * without a role on it nor an owner who does not read the account sees it. The use of a budget of the whole
     * station goes to everybody who reads an account, never to a finance manager without any role, unless the
     * station opens its budgets to every member.
     */
    @Test
    void theUseOfAnAccountBudgetStaysWithItsReaders() {
        var accountFrame = budgets.create(
                financeActor(managerSession()),
                new BudgetDraft(gear.id(), kept.id(), null, null, DAY.getYear(), 10_000, 0, only(viewer)));
        var stationFrame = budgets.create(financeActor(managerSession()), yearly(null, 30_000));
        try {
            var managerView = viewOf(budgets.budgets(financeActor(managerSession()), null), accountFrame.id());
            assertNull(managerView.spending().usedCents());
            assertNull(managerView.spending().leftCents());
            var ownerView = viewOf(budgets.budgets(financeActor(stationSession(viewer)), null), accountFrame.id());
            assertNull(ownerView.spending().usedCents());
            assertEquals(
                    15_000L,
                    viewOf(budgets.budgets(financeActor(stationSession(keeper)), null), accountFrame.id())
                            .spending()
                            .usedCents());
            assertEquals(
                    2_000L,
                    viewOf(budgets.budgets(financeActor(stationSession(viewer)), null), stationFrame.id())
                            .spending()
                            .usedCents());
            assertNull(viewOf(budgets.budgets(financeActor(managerSession()), null), stationFrame.id())
                    .spending()
                    .usedCents());
            assertTrue(overview.overview(managerSession()).budgets().stream()
                    .allMatch(budget -> budget.spending().usedCents() == null
                            && budget.income().usedCents() == null));

            var ownerOverview = overview.overview(stationSession(viewer)).budgets().stream()
                    .filter(budget -> budget.id() == accountFrame.id())
                    .findFirst()
                    .orElseThrow();
            assertNull(ownerOverview.spending().usedCents());

            categories.saveSettings(station.id(), 1, BudgetVisibility.MEMBERS);
            assertEquals(
                    2_000L,
                    viewOf(budgets.budgets(financeActor(managerSession()), null), stationFrame.id())
                            .spending()
                            .usedCents());
            assertEquals(
                    15_000L,
                    viewOf(budgets.budgets(financeActor(managerSession()), null), accountFrame.id())
                            .spending()
                            .usedCents());
        } finally {
            categories.saveSettings(station.id(), 1, BudgetVisibility.ACCOUNT_READERS);
            budgets.delete(financeActor(managerSession()), accountFrame);
            budgets.delete(financeActor(managerSession()), stationFrame);
        }
    }

    /**
     * A budget's use adds what its parts took, at any depth, to what was booked on it directly, so it shows how far
     * its whole plan has come; each part shows its own share.
     */
    @Test
    void aBudgetsUseIncludesItsParts() {
        var camp = stationRepo.create("Finance Parts Station");
        try {
            var keeperHere = stationMemberRepo.create(camp.id(), keeperAccount.id());
            var keeperThere = stationSession(keeperHere);
            var managerThere = stationSession(
                    stationMemberRepo.create(camp.id(), managerAccount.id()),
                    StationPermission.expand(Set.of(StationPermission.FINANCE_MANAGER))
                            .toArray(StationPermission[]::new));
            var holder = setup.createHolder(
                    camp.id(),
                    new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                    SYSTEM_ACTOR);
            var account = setup.createAccount(
                            camp.id(), draft(holder.id(), "Lager"), only(keeperHere), nobody(), SYSTEM_ACTOR)
                    .account();
            var youth = categories.create(camp.id(), new CategoryDraft(null, "Jugend", CategoryDirection.EXPENSE));
            var tents = categories.create(camp.id(), new CategoryDraft(youth.id(), "Zelte", CategoryDirection.EXPENSE));
            var readable = new ReadableAccount(account, AccountAccess.BOOKKEEPER);
            bookings.create(
                    keeperThere, readable, new BookingDraft(DAY, -1_000, youth.id(), null, null, "Händler", null));
            bookings.create(
                    keeperThere, readable, new BookingDraft(DAY, -300, tents.id(), null, null, "Händler", null));
            int year = DAY.getYear();
            var frame = budgets.create(
                    financeActor(managerThere),
                    new BudgetDraft(youth.id(), account.id(), null, null, year, 5_000, 0, null));
            var part = budgets.create(
                    financeActor(managerThere),
                    new BudgetDraft(youth.id(), account.id(), frame.id(), null, null, 2_000, 0, null));
            var tentsPart = budgets.create(
                    financeActor(managerThere),
                    new BudgetDraft(tents.id(), account.id(), part.id(), null, null, 500, 0, null));

            var views = budgets.budgets(financeActor(keeperThere), year);

            assertEquals(300L, viewOf(views, tentsPart.id()).spending().usedCents());
            assertEquals(1_300L, viewOf(views, part.id()).spending().usedCents());
            var frameSide = viewOf(views, frame.id()).spending();
            assertEquals(1_300L, frameSide.usedCents());
            assertEquals(3_700L, frameSide.leftCents());
            assertEquals(3_000L, frameSide.freeCents());
        } finally {
            stationRepo.delete(camp.id());
        }
    }

    /** The owner of only a part, below a budget they do not see, finds that part in their overview. */
    @Test
    void anOwnerOfAPartFindsItInTheOverview() {
        var frame = budgets.create(financeActor(managerSession()), yearly(kept.id(), 10_000));
        var part = budgets.create(
                financeActor(managerSession()),
                new BudgetDraft(gear.id(), kept.id(), frame.id(), "Stiefel", DAY.getYear(), 2_000, 0, only(viewer)));
        try {
            var listed = overview.overview(stationSession(viewer)).budgets().stream()
                    .map(budget -> budget.id())
                    .toList();
            assertTrue(listed.contains(part.id()));
            assertFalse(listed.contains(frame.id()));
        } finally {
            budgets.delete(financeActor(managerSession()), frame);
        }
    }

    /** A budget shows what its bookings used and what is left, which goes below zero when overspent. */
    @Test
    void aBudgetShowsItsUseAndMayBeOverspent() {
        var frame = budgets.create(financeActor(managerSession()), yearly(kept.id(), 10_000));

        var view = budgets.budgets(financeActor(stationSession(keeper)), null).stream()
                .filter(budget -> budget.budget().id() == frame.id())
                .findFirst()
                .orElseThrow();
        assertEquals(15_000L, view.spending().usedCents());
        assertEquals(-5_000L, view.spending().leftCents());

        var listed = overview.overview(stationSession(keeper)).budgets().stream()
                .filter(budget -> budget.id() == frame.id())
                .findFirst()
                .orElseThrow();
        assertEquals(-5_000L, listed.spending().leftCents());
        assertEquals("Ausrüstung", listed.categoryName());
        assertTrue(overview.overview(stationSession(viewer)).budgets().stream()
                .noneMatch(budget -> budget.id() == frame.id()));
        var lastYear = budgets.create(
                financeActor(managerSession()),
                new BudgetDraft(gear.id(), kept.id(), null, null, DAY.getYear() - 1, 10_000, 0, null));
        assertTrue(overview.overview(stationSession(keeper)).budgets().stream()
                .noneMatch(budget -> budget.id() == lastYear.id()));
        budgets.delete(financeActor(managerSession()), frame);
        budgets.delete(financeActor(managerSession()), lastYear);
    }

    /** The public budget block answers only while the station runs its finances and opens its budgets to the public. */
    @Test
    void publicBudgetsAnswerOnlyWhenPublic() {
        var frame = budgets.create(financeActor(managerSession()), yearly(null, 20_000));
        var lastYear = budgets.create(
                financeActor(managerSession()),
                new BudgetDraft(gear.id(), null, null, null, DAY.getYear() - 1, 21_000, 0, null));
        try {
            categories.saveSettings(station.id(), 1, BudgetVisibility.MEMBERS);
            assertTrue(overview.publicBudgets(station.id()).isEmpty());

            categories.saveSettings(station.id(), 1, BudgetVisibility.PUBLIC);
            var shown = overview.publicBudgets(station.id()).stream()
                    .filter(budget -> budget.spending().plannedCents() == 20_000)
                    .findFirst()
                    .orElseThrow();
            assertEquals("Ausrüstung", shown.categoryName());
            assertEquals(17_000L, shown.spending().usedCents());
            assertEquals(3_000L, shown.spending().leftCents());
            assertNull(shown.spending().orderedCents(), "a public page leaves out what is ordered");
            assertTrue(overview.publicBudgets(station.id()).stream()
                    .noneMatch(budget -> budget.spending().plannedCents() == 21_000));

            stationRepo.setModuleDisabled(station.id(), StationModule.FINANCE, true);
            assertTrue(overview.publicBudgets(station.id()).isEmpty());
        } finally {
            stationRepo.setModuleDisabled(station.id(), StationModule.FINANCE, false);
            categories.saveSettings(station.id(), 1, BudgetVisibility.ACCOUNT_READERS);
            budgets.delete(financeActor(managerSession()), frame);
            budgets.delete(financeActor(managerSession()), lastYear);
        }
    }

    /**
     * A station whose financial year starts in September counts a booking against the budget of the year that
     * booking falls in: one of the current year's first day counts, one of the day before does not.
     */
    @Test
    void aBudgetCountsTheBookingsOfItsFinancialYear() {
        var september = stationRepo.create("Finance September Station");
        try {
            categories.saveSettings(september.id(), 9, BudgetVisibility.ACCOUNT_READERS);
            var holder = setup.createHolder(
                    september.id(),
                    new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                    SYSTEM_ACTOR);
            var keeperHere = stationMemberRepo.create(september.id(), keeperAccount.id());
            var account = setup.createAccount(
                            september.id(), draft(holder.id(), "Kasse"), only(keeperHere), nobody(), SYSTEM_ACTOR)
                    .account();
            var category =
                    categories.create(september.id(), new CategoryDraft(null, "Material", CategoryDirection.EXPENSE));
            var settings = categories.settings(september.id());
            var year = settings.yearOf(LocalDate.now());
            var keeperThere = stationSession(keeperHere);
            var readable = new ReadableAccount(account, AccountAccess.BOOKKEEPER);
            bookings.create(
                    keeperThere,
                    readable,
                    new BookingDraft(year.start(), -700, category.id(), null, null, "Händler", null));
            bookings.create(
                    keeperThere,
                    readable,
                    new BookingDraft(year.start().minusDays(1), -300, category.id(), null, null, "Händler", null));
            var managerThere = stationSession(
                    stationMemberRepo.create(september.id(), managerAccount.id()),
                    StationPermission.expand(Set.of(StationPermission.FINANCE_MANAGER))
                            .toArray(StationPermission[]::new));
            var budget = budgets.create(
                    financeActor(managerThere),
                    new BudgetDraft(category.id(), account.id(), null, null, year.year(), 2_000, 0, null));

            var view = budgets.budgets(financeActor(keeperThere), year.year()).getFirst();

            assertEquals(budget.id(), view.budget().id());
            assertEquals(year.start(), view.year().start());
            assertEquals(LocalDate.of(year.year(), 9, 1), view.year().start());
            assertEquals(700L, view.spending().usedCents());
        } finally {
            stationRepo.delete(september.id());
        }
    }

    /** The overview shows whether the member gave their own bank details. */
    @Test
    void ownBankDetailsAreFlagged() {
        var session = stationSession(viewer);
        assertFalse(overview.overview(session).ownBank());
        addressBook.saveOwnBank(session, "Vera Viewer", "DE89370400440532013000", null);
        assertTrue(overview.overview(session).ownBank());
        addressBook.deleteOwnBank(session);
    }

    /** The open reimbursements, which the reimbursement tests cover, left empty here. */
    private static FinanceReimbursementService openReimbursements() {
        var reimbursements = mock(FinanceReimbursementService.class);
        var none = new FinanceOverview.FinanceOverviewReimbursements(0, 0, List.of());
        when(reimbursements.open(any())).thenReturn(new FinanceReimbursementService.OpenReimbursements(none, none));
        return reimbursements;
    }

    private static FinanceOverview.FinanceOverviewCategory categorySum(FinanceOverview read, FinanceCategory category) {
        return read.categories().stream()
                .filter(total -> total.categoryId() == category.id())
                .findFirst()
                .orElseThrow();
    }

    /**
     * The inbox counts for whoever sorts it, an incoming invoice due within three days for the keeper of its account,
     * and the keepers are notified of that invoice once per due day.
     */
    @Test
    void dueInvoicesAreCountedAndNotifiedOnce() {
        var keeperSession = stationSession(keeper);
        var claims = new FinanceClaimRepository();
        var dueBy = LocalDate.now(ZoneOffset.UTC).plusDays(3);
        int before = claims.countWaitingInvoices(station.id(), true, Set.of(kept.id()), Set.of(), dueBy);
        int beforeViewer = claims.countWaitingInvoices(station.id(), false, Set.of(), Set.of(), dueBy);
        var inbox = upload(keeperSession);
        var due = invoices.approve(
                financeActor(keeperSession),
                invoices.update(
                        financeActor(keeperSession),
                        upload(keeperSession),
                        invoice(kept.id(), 2_500L, LocalDate.now(ZoneOffset.UTC).plusDays(2))));

        assertEquals(before + 2, claims.countWaitingInvoices(station.id(), true, Set.of(kept.id()), Set.of(), dueBy));
        assertEquals(beforeViewer, claims.countWaitingInvoices(station.id(), false, Set.of(), Set.of(), dueBy));

        var notifier = mock(Notifier.class);
        var notices = new FinanceDueNotices(
                claims,
                new ReimbursementHandlers(
                        new FinanceAccountRepository(), new FinanceFundRepository(), restrictionService),
                stationRepo,
                notifier,
                new ModuleAvailability(stationRepo, clusterRepo));
        var now = Instant.now();
        assertTrue(notices.sweep(now) >= 1);
        verify(notifier)
                .notify(
                        any(),
                        eq(NotificationType.FINANCE_INVOICE_DUE),
                        argThat(data -> data.link() != null
                                && Integer.valueOf(due.invoice().id())
                                        .equals(data.link().routeParams().get("id"))),
                        eq(Delivery.EVERY_TIME));
        assertEquals(0, notices.sweep(now));

        invoices.delete(financeActor(keeperSession), inbox);
        invoices.delete(financeActor(keeperSession), due);
    }

    /**
     * Due notices go to the bookkeepers of an invoice's fund and of its whole account, or without the invoice's name to
     * the finance managers where nobody keeps either; an outgoing invoice is notified after its due day and a changed
     * due day notifies again. Cancelled invoices and the receipts of reimbursements are neither notified nor counted,
     * the invoices of a fund count for its keepers, and the own open amounts count dues only.
     */
    @Test
    void dueNoticesReachTheKeepersAndLeaveOutWhatIsNotToPay() {
        var here = stationRepo.create("Finance Due Notice Station");
        try {
            var holder = setup.createHolder(
                    here.id(),
                    new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                    SYSTEM_ACTOR);
            var accountKeeper = stationMemberRepo.create(here.id(), keeperAccount.id());
            var fundKeeper = stationMemberRepo.create(here.id(), viewerAccount.id());
            var debtor = stationMemberRepo.create(here.id(), managerAccount.id());
            var cash = setup.createAccount(
                            here.id(), draft(holder.id(), "Kasse"), only(accountKeeper), nobody(), SYSTEM_ACTOR)
                    .account();
            var giro = setup.createAccount(
                            here.id(), draft(holder.id(), "Giro"), only(accountKeeper), nobody(), SYSTEM_ACTOR)
                    .account();
            var camp = new FinanceFundRepository().create(cash.id(), holder.id(), "Zeltlager", 0);
            restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, camp.id(), only(fundKeeper));
            var spending = categories.create(here.id(), new CategoryDraft(null, "Material", CategoryDirection.EXPENSE));
            var income = categories.create(here.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
            var keeperHere = stationSession(accountKeeper);
            var today = LocalDate.now(ZoneOffset.UTC);

            var onFund = approved(
                    keeperHere,
                    due(InvoiceDirection.INCOMING, cash.id(), spending.id(), camp.id(), today.plusDays(2), null));
            var unkept = approved(
                    keeperHere,
                    due(InvoiceDirection.INCOMING, giro.id(), spending.id(), null, today.plusDays(2), null));
            var outgoing = approved(
                    keeperHere,
                    due(InvoiceDirection.OUTGOING, cash.id(), income.id(), null, today.minusDays(2), debtor.id()));
            var cancelled = invoices.setCancelled(
                    financeActor(keeperHere),
                    approved(
                            keeperHere,
                            due(InvoiceDirection.INCOMING, cash.id(), spending.id(), null, today.plusDays(1), null)),
                    true);
            var receipt = approved(
                    keeperHere,
                    due(InvoiceDirection.INCOMING, cash.id(), spending.id(), null, today.plusDays(1), null));
            new FinanceReimbursementRepository()
                    .create(here.id(), debtor.id(), receipt.invoice().id(), "Stiefel", 2_500L, null);
            var draftForDebtor = invoices.update(
                    financeActor(keeperHere),
                    upload(keeperHere),
                    due(InvoiceDirection.OUTGOING, cash.id(), income.id(), null, today.minusDays(1), debtor.id()));
            restrictionService.setAudience(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, giro.id(), nobody());

            var claims = new FinanceClaimRepository();
            var dueBy = today.plusDays(3);
            assertEquals(1, claims.countWaitingInvoices(here.id(), false, Set.of(cash.id()), Set.of(), dueBy));
            assertEquals(1, claims.countWaitingInvoices(here.id(), false, Set.of(), Set.of(camp.id()), dueBy));
            assertEquals(2, claims.countWaitingInvoices(here.id(), true, Set.of(), Set.of(camp.id()), dueBy));
            assertEquals(0, claims.countOwedBy(here.id(), List.of(debtor.id())));
            duesService.create(
                    keeperHere,
                    cash.id(),
                    new DuesPlanDraft(income.id(), "Beitrag", today.getYear(), 3000L, today.plusDays(10), List.of()),
                    only(debtor));
            assertEquals(1, claims.countOwedBy(here.id(), List.of(debtor.id())));

            var notifier = mock(Notifier.class);
            var notices = dueNotices(notifier);
            var now = Instant.now();
            notices.sweep(now);

            var toFund = noticeOf(notifier, onFund.invoice().id());
            assertEquals(StationAudience.members(Set.of(accountKeeper.id(), fundKeeper.id())), toFund.audience());
            var fundParams = (NotificationParams.InvoiceDue) toFund.data().params();
            assertFalse(Objects.requireNonNullElse(fundParams.name(), "").isBlank());
            assertTrue(fundParams.incoming());
            var managers = StationAudience.holders(here.id(), StationPermission.FINANCE_MANAGER);
            var toManagersList = noticesTo(notifier, managers);
            assertEquals(1, toManagersList.size());
            var toManagers = toManagersList.getFirst();
            assertEquals(NotificationLinks.financeInvoices(), toManagers.data().link());
            assertTrue(noticesOf(notifier, unkept.invoice().id()).isEmpty());
            assertEquals("", ((NotificationParams.InvoiceDue) toManagers.data().params()).name());
            var asked = noticeOf(notifier, outgoing.invoice().id());
            assertFalse(((NotificationParams.InvoiceDue) asked.data().params()).incoming());
            for (int left : List.of(
                    cancelled.invoice().id(),
                    receipt.invoice().id(),
                    draftForDebtor.invoice().id())) {
                assertTrue(noticesOf(notifier, left).isEmpty());
            }

            invoices.update(
                    financeActor(keeperHere),
                    invoiceGuards.requireInvoice(keeperHere, onFund.invoice().id()),
                    due(InvoiceDirection.INCOMING, cash.id(), spending.id(), camp.id(), today.plusDays(1), null));
            var again = mock(Notifier.class);
            dueNotices(again).sweep(now);
            assertEquals(1, noticesOf(again, onFund.invoice().id()).size());
            assertTrue(noticesTo(again, managers).isEmpty());
        } finally {
            stationRepo.delete(here.id());
        }
    }

    private static InvoiceView approved(StationSession session, InvoiceDraft draft) {
        return invoices.approve(financeActor(session), invoices.update(financeActor(session), upload(session), draft));
    }

    private static InvoiceDraft due(
            InvoiceDirection direction,
            int accountId,
            int categoryId,
            @Nullable Integer fundId,
            LocalDate dueOn,
            @Nullable Integer memberId) {
        return new InvoiceDraft(
                direction,
                accountId,
                categoryId,
                null,
                memberId,
                memberId == null ? "Lieferant" : null,
                "4711",
                null,
                dueOn,
                2_500L,
                null,
                null,
                null,
                fundId);
    }

    private static FinanceDueNotices dueNotices(Notifier notifier) {
        return new FinanceDueNotices(
                new FinanceClaimRepository(),
                new ReimbursementHandlers(
                        new FinanceAccountRepository(), new FinanceFundRepository(), restrictionService),
                stationRepo,
                notifier,
                new ModuleAvailability(stationRepo, clusterRepo));
    }

    /** One due notice sent for an invoice. */
    private record Notice(Audience audience, NotificationData data) {}

    private static Notice noticeOf(Notifier notifier, int invoiceId) {
        var found = noticesOf(notifier, invoiceId);
        assertEquals(1, found.size());
        return found.getFirst();
    }

    private static List<Notice> noticesOf(Notifier notifier, int invoiceId) {
        return allNotices(notifier).stream()
                .filter(notice -> Integer.valueOf(invoiceId)
                        .equals(notice.data().link().routeParams().get("id")))
                .toList();
    }

    private static List<Notice> noticesTo(Notifier notifier, Audience audience) {
        return allNotices(notifier).stream()
                .filter(notice -> notice.audience().equals(audience))
                .toList();
    }

    private static List<Notice> allNotices(Notifier notifier) {
        var audiences = ArgumentCaptor.forClass(Audience.class);
        var data = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier, atLeast(0))
                .notify(
                        audiences.capture(),
                        eq(NotificationType.FINANCE_INVOICE_DUE),
                        data.capture(),
                        eq(Delivery.EVERY_TIME));
        var notices = new ArrayList<Notice>();
        for (int i = 0; i < data.getAllValues().size(); i++) {
            notices.add(new Notice(
                    audiences.getAllValues().get(i), data.getAllValues().get(i)));
        }
        return notices;
    }

    private static List<Integer> invoiceIds(FinanceOverview read) {
        return read.openInvoices().next().stream().map(invoice -> invoice.id()).toList();
    }

    private static void book(StationSession session, FinanceAccount account, long cents, FinanceCategory category) {
        bookings.create(
                session,
                new ReadableAccount(account, AccountAccess.BOOKKEEPER),
                new BookingDraft(DAY, cents, category.id(), null, null, "Händler", null));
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

    private static InvoiceDraft invoice(int accountId, long amount, LocalDate due) {
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                accountId,
                gear.id(),
                null,
                null,
                "Lieferant",
                "4711",
                null,
                due,
                amount,
                null,
                null,
                null);
    }

    private static BudgetDraft yearly(Integer accountId, long amount) {
        return new BudgetDraft(gear.id(), accountId, null, null, DAY.getYear(), amount, 0, null);
    }

    /** A finance manager with what the permission grants along with it, as a signed-in session holds it. */
    private static StationSession managerSession() {
        return stationSession(
                manager,
                StationPermission.expand(Set.of(StationPermission.FINANCE_MANAGER))
                        .toArray(StationPermission[]::new));
    }

    private static AccountDraft draft(int holderId, String name) {
        return new AccountDraft(holderId, name, AccountKind.CASH, null, null, null, false);
    }

    private static RestrictionAudience nobody() {
        return RestrictionAudience.empty();
    }

    private static RestrictionAudience only(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.AND);
    }

    private static BudgetView viewOf(List<BudgetView> views, int id) {
        return views.stream()
                .filter(view -> view.budget().id() == id)
                .findFirst()
                .orElseThrow();
    }
}
