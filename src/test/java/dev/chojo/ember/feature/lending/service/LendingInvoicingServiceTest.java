/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
import dev.chojo.ember.feature.finance.service.FinanceFundService;
import dev.chojo.ember.feature.finance.service.FinanceReceiptTemplates;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.lending.repository.LendingInvoicingRepository;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingChange;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Where the invoices of loans are booked: only someone who keeps the books of a fund points them at it, the category
 * takes income, the holder of the fund decides on VAT, and stopping the invoices needs no bookkeeping.
 */
class LendingInvoicingServiceTest extends RepositoryTestBase {
    private static final FinanceAccountRepository financeAccounts = new FinanceAccountRepository();
    private static final FinanceFundRepository fundRepo = new FinanceFundRepository();
    private static final FinanceHolderRepository holderRepo = new FinanceHolderRepository();
    private static final FinanceCategoryRepository categoryRepo = new FinanceCategoryRepository();
    private static FinanceSetupService setup;
    private static FinanceFundService funds;
    private static FinanceCategoryService categories;
    private static LendingInvoicingService service;

    private static Station station;
    private static Station other;
    private static Account keeperAccount;
    private static Account managerAccount;
    private static Account foreignAccount;
    private static Account fundKeeperAccount;
    private static StationMember keeper;
    private static StationMember manager;
    private static StationMember foreignKeeper;
    private static StationMember fundKeeper;
    private static FinanceHolder association;
    private static FinanceHolder youth;
    private static FinanceCategory rent;
    private static FinanceCategory repairs;

    @BeforeAll
    static void setup() {
        var access =
                new FinanceAccessService(financeAccounts, fundRepo, restrictionService, new FinanceBudgetRepository());
        var bookingRepo = new FinanceBookingRepository();
        setup = new FinanceSetupService(
                holderRepo,
                financeAccounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        funds = new FinanceFundService(
                fundRepo, financeAccounts, holderRepo, bookingRepo, access, restrictionService, financeChanges());
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        service = new LendingInvoicingService(
                new LendingInvoicingRepository(), access, financeAccounts, fundRepo, categoryRepo, holderRepo);
        station = stationRepo.create("Lending Invoicing Station");
        other = stationRepo.create("Lending Invoicing Other");
        keeperAccount = accountRepo.create("invoicing-keeper@test.com", "Kurt", "Keeper");
        managerAccount = accountRepo.create("invoicing-manager@test.com", "Mona", "Manager");
        foreignAccount = accountRepo.create("invoicing-foreign@test.com", "Fritz", "Foreign");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        manager = stationMemberRepo.create(station.id(), managerAccount.id());
        foreignKeeper = stationMemberRepo.create(other.id(), foreignAccount.id());
        fundKeeperAccount = accountRepo.create("invoicing-fund-keeper@test.com", "Frida", "Fund");
        fundKeeper = stationMemberRepo.create(station.id(), fundKeeperAccount.id());
        association = setup.createHolder(station.id(), holder("Förderverein", true), SYSTEM_ACTOR);
        youth = setup.createHolder(station.id(), holder("Jugendfeuerwehr", false), SYSTEM_ACTOR);
        rent = categories.create(station.id(), new CategoryDraft(null, "Vermietung", CategoryDirection.INCOME));
        repairs = categories.create(station.id(), new CategoryDraft(null, "Reparaturen", CategoryDirection.EXPENSE));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(other.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(managerAccount.id());
        accountRepo.delete(foreignAccount.id());
        accountRepo.delete(fundKeeperAccount.id());
    }

    /**
     * The keeper of an account points the invoices at a fund of it; the view names account, fund, category and the
     * fund's holder, and offers the funds the keeper books on and the income categories only.
     */
    @Test
    void theKeeperOfAFundPointsTheInvoicesAtIt() {
        var giro = newAccount(station, association, "Giro Vermietung", keeper);
        var youthFund = funds.create(
                        giro, new FundDraft("Jugend Vermietung", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();

        var view = service.set(stationSession(keeper), new InvoicingChange(giro.id(), youthFund.id(), rent.id()));

        var setting = view.setting();
        assertEquals(giro.id(), setting.accountId());
        assertEquals(youthFund.id(), setting.fundId());
        assertEquals(rent.id(), setting.categoryId());
        assertEquals("Jugendfeuerwehr", setting.holderName());
        assertFalse(setting.vatLiable());
        assertTrue(setting.keptByYou());
        assertTrue(view.funds().stream().anyMatch(choice -> choice.fundId() == youthFund.id()));
        assertTrue(view.categories().stream().anyMatch(choice -> choice.id() == rent.id()));
        assertFalse(view.categories().stream().anyMatch(choice -> choice.id() == repairs.id()));
        assertEquals(youth.id(), service.holderOf(station.id()).orElseThrow().id());
    }

    /** A fund left out means the account's first fund, whose holder is the account's. */
    @Test
    void aFundLeftOutMeansTheFirst() {
        var giro = newAccount(station, association, "Giro Erster", keeper);

        var setting = service.set(stationSession(keeper), new InvoicingChange(giro.id(), null, rent.id()))
                .setting();

        assertEquals(fundRepo.findByAccount(giro.id()).getFirst().id(), setting.fundId());
        assertTrue(setting.vatLiable());
    }

    /**
     * Someone who manages lending without keeping the books of the fund cannot point the invoices at it, and sees the
     * setting without being able to issue from it; stopping the invoices needs no bookkeeping.
     */
    @Test
    void onlyTheKeeperPointsTheInvoicesButAnyManagerStopsThem() {
        var giro = newAccount(station, association, "Giro Fremd", keeper);
        service.set(stationSession(keeper), new InvoicingChange(giro.id(), null, rent.id()));

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> service.set(stationSession(manager), new InvoicingChange(giro.id(), null, rent.id())));
        var seen = service.view(stationSession(manager));
        assertFalse(seen.setting().keptByYou());
        assertTrue(seen.funds().isEmpty());
        assertTrue(seen.categories().isEmpty());
        assertNull(seen.setting().accountName());
        assertNull(seen.setting().fundName());
        assertNull(seen.setting().categoryName());
        assertEquals("Förderverein", seen.setting().holderName());

        assertNull(service.clear(stationSession(manager)).setting());
        assertTrue(service.invoicing(station.id()).isEmpty());
    }

    /**
     * Someone who keeps the books of one fund only is offered that fund and points the invoices at it; another fund of
     * the same account stays closed to them.
     */
    @Test
    void theKeeperOfOneFundPointsTheInvoicesAtThatFundOnly() {
        var giro = newAccount(station, association, "Giro Topf", keeper);
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var own = funds.create(
                        giro, new FundDraft("Jugend Topf", youth.id(), null), only(fundKeeper), nobody(), SYSTEM_ACTOR)
                .fund();

        var offered = service.view(stationSession(fundKeeper)).funds();
        assertEquals(
                List.of(own.id()),
                offered.stream().map(choice -> choice.fundId()).toList());
        var setting = service.set(stationSession(fundKeeper), new InvoicingChange(giro.id(), own.id(), rent.id()))
                .setting();
        assertEquals(own.id(), setting.fundId());
        assertEquals("Jugend Topf", setting.fundName());
        assertTrue(setting.keptByYou());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> service.set(stationSession(fundKeeper), new InvoicingChange(giro.id(), first.id(), rent.id())));
    }

    /** An archived account or fund takes no invoices, and a fund of another account is not part of the one named. */
    @Test
    void archivedAccountsAndFundsAndForeignFundsAreRefused() {
        var giro = newAccount(station, association, "Giro Archiv", keeper);
        var spare = funds.create(giro, new FundDraft("Altes Lager", youth.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        funds.setArchived(spare, true, SYSTEM_ACTOR);
        var cash = newAccount(station, association, "Kasse Archiv", keeper);
        var cashFund = fundRepo.findByAccount(cash.id()).getFirst();

        assertRefused(
                FinanceRefusal.FUND_ARCHIVED,
                () -> service.set(stationSession(keeper), new InvoicingChange(giro.id(), spare.id(), rent.id())));
        assertRefused(
                FinanceRefusal.FUND_NOT_HERE,
                () -> service.set(stationSession(keeper), new InvoicingChange(giro.id(), cashFund.id(), rent.id())));
        setup.setArchived(cash.id(), true, SYSTEM_ACTOR);
        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> service.set(stationSession(keeper), new InvoicingChange(cash.id(), null, rent.id())));
    }

    /** A category for spending, or one of another station, is refused. */
    @Test
    void theCategoryTakesIncomeOfThisStation() {
        var giro = newAccount(station, association, "Giro Kategorie", keeper);
        var foreignHolder = setup.createHolder(other.id(), holder("Anderer Verein", false), SYSTEM_ACTOR);
        var foreignCategory = categories.create(other.id(), new CategoryDraft(null, "Miete", CategoryDirection.INCOME));
        newAccount(other, foreignHolder, "Giro Anderswo", foreignKeeper);

        assertRefused(
                FederationRefusal.LENDING_INVOICING_CATEGORY_NOT_INCOME,
                () -> service.set(stationSession(keeper), new InvoicingChange(giro.id(), null, repairs.id())));
        assertRefused(
                FederationRefusal.LENDING_INVOICING_CATEGORY_NOT_INCOME,
                () -> service.set(stationSession(keeper), new InvoicingChange(giro.id(), null, foreignCategory.id())));
    }

    /** The account of another station is refused as not here. */
    @Test
    void anAccountOfAnotherStationIsNotHere() {
        var foreignHolder = setup.createHolder(other.id(), holder("Fremder Verein", false), SYSTEM_ACTOR);
        var foreign = newAccount(other, foreignHolder, "Giro Fremde Wache", foreignKeeper);

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> service.set(stationSession(keeper), new InvoicingChange(foreign.id(), null, rent.id())));
    }

    private static FinanceAccount newAccount(Station at, FinanceHolder holder, String name, StationMember keptBy) {
        return setup.createAccount(
                        at.id(),
                        new AccountDraft(holder.id(), name, AccountKind.BANK, null, null, null, false),
                        only(keptBy),
                        nobody(),
                        SYSTEM_ACTOR)
                .account();
    }

    private static HolderDraft holder(String name, boolean vatLiable) {
        return new HolderDraft(name, null, null, null, null, null, null, null, null, null, null, vatLiable);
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
                RestrictionMode.OR);
    }
}
