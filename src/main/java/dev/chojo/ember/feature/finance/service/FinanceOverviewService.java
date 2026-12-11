/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceOverview;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewAccount;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewBudget;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewCategory;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewDues;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewInvoices;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinancePublicBudget;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A station's finances at a glance: for a member on the finance page, and for anybody on the station's public
 * pages where the station opens its budgets to the public.
 *
 * <p>Every part of the member's overview follows the same rules as the page it summarises: accounts, their sums
 * and their invoices are shown to the account's readers, missing dues to the readers of their plan's account,
 * and budgets as the budget plan shows them. The finance
 * management permission adds two things, both as on those pages: the inbox, which managers sort, and every
 * budget's plan. The use of a budget stays with the readers of accounts, unless the station opens
 * its budgets to every member: a budget kept for an account with that account's readers, a budget of the whole
 * station with everybody who reads at least one account. The public budgets show the running budgets of their own with amounts,
 * use and period, never bookings, owners or accounts.
 */
@Singleton
public class FinanceOverviewService {
    private static final int NEXT_INVOICES = 5;
    private static final int FIRST_DUES = 5;

    private final FinanceAccessService access;
    private final FinanceBookingService bookingService;
    private final FinanceBudgetService budgets;
    private final FinanceInvoiceService invoices;
    private final FinanceReimbursementService reimbursements;
    private final FinanceDuesService dues;
    private final FinanceAddressBookService addressBook;
    private final FinanceBookingRepository bookings;
    private final FinanceCategoryRepository categories;
    private final ModuleAvailability modules;
    private final StationRepository stations;

    @Inject
    public FinanceOverviewService(
            FinanceAccessService access,
            FinanceBookingService bookingService,
            FinanceBudgetService budgets,
            FinanceInvoiceService invoices,
            FinanceReimbursementService reimbursements,
            FinanceDuesService dues,
            FinanceAddressBookService addressBook,
            FinanceBookingRepository bookings,
            FinanceCategoryRepository categories,
            ModuleAvailability modules,
            StationRepository stations) {
        this.access = access;
        this.bookingService = bookingService;
        this.budgets = budgets;
        this.invoices = invoices;
        this.reimbursements = reimbursements;
        this.dues = dues;
        this.addressBook = addressBook;
        this.bookings = bookings;
        this.categories = categories;
        this.modules = modules;
        this.stations = stations;
    }

    /**
     * The caller's overview of their station's finances.
     *
     * @param session the caller
     * @return the overview; a caller reading no account gets no accounts, invoices of accounts or category sums
     */
    public FinanceOverview overview(StationSession session) {
        int stationId = session.stationId();
        var today = StationFormat.today(stations.findById(stationId).orElse(null));
        var year = categories.settings(stationId).yearOf(today);
        var readable = access.readable(session);
        var categoryById = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(stationId).forEach(category -> categoryById.put(category.id(), category));
        var open = reimbursements.open(session);
        return new FinanceOverview(
                year.year(),
                year.start(),
                year.end(),
                readable.stream().map(account -> accountOf(account, year)).toList(),
                invoicesOf(invoices.waiting(session)),
                open.toSort(),
                open.toHandle(),
                duesOf(dues.missing(session)),
                categoriesOf(readable, year, categoryById),
                headBudgets(budgets.budgets(access.actorOf(session), year.year()), year.year()).stream()
                        .map(view -> budgetOf(view, categoryById))
                        .toList(),
                addressBook.ownBank(session).isPresent());
    }

    /**
     * The budgets a station shows on its public pages.
     *
     * @param stationId the station, already known to keep public pages
     * @return the running budgets of their own, empty unless the station runs its finances and opens its
     *     budgets to the public
     */
    public List<FinancePublicBudget> publicBudgets(int stationId) {
        if (!modules.isOn(stationId, StationModule.FINANCE)) return List.of();
        if (categories.settings(stationId).budgetVisibility() != BudgetVisibility.PUBLIC) return List.of();
        var categoryById = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(stationId).forEach(category -> categoryById.put(category.id(), category));
        return budgets.runningFrames(stationId).stream()
                .map(running -> new FinancePublicBudget(
                        nameOf(categoryById.get(running.budget().categoryId())),
                        running.budget().name(),
                        running.spending(),
                        running.income(),
                        running.year().start(),
                        running.year().end()))
                .toList();
    }

    /**
     * The budgets of the financial year running today at the top of what the reader sees: those of their own, and
     * those whose parent the reader does not see, which an owner of a part meets.
     */
    private static List<BudgetView> headBudgets(List<BudgetView> visible, int year) {
        var ids = new HashSet<Integer>();
        visible.forEach(view -> ids.add(view.budget().id()));
        return visible.stream()
                .filter(view -> view.budget().year() == year)
                .filter(view -> {
                    Integer parentId = view.budget().parentId();
                    return parentId == null || !ids.contains(parentId);
                })
                .toList();
    }

    private static String nameOf(@Nullable FinanceCategory category) {
        return category == null ? "" : category.name();
    }

    private FinanceOverviewAccount accountOf(ReadableAccount readable, FinancialYear year) {
        var summary = bookingService.summary(readable, year.year());
        var account = readable.account();
        return new FinanceOverviewAccount(
                account.id(),
                account.name(),
                account.kind(),
                account.archived(),
                readable.access(),
                summary.balanceCents(),
                summary.incomeCents(),
                summary.expenseCents());
    }

    /**
     * The dues whose least amount is not yet paid, the ones due first ahead, as far as the caller reads their plans'
     * accounts. What a member chose to pay above the least is not counted as missing.
     */
    private static FinanceOverviewDues duesOf(List<FinanceDuesEntry> open) {
        var missing = open.stream().filter(entry -> entry.missingCents() > 0).toList();
        var first = missing.stream()
                .sorted(Comparator.comparing(FinanceDuesEntry::dueOn)
                        .thenComparing(entry -> entry.memberName().toLowerCase(Locale.ROOT)))
                .limit(FIRST_DUES)
                .toList();
        long left = missing.stream().mapToLong(FinanceDuesEntry::missingCents).sum();
        return new FinanceOverviewDues(missing.size(), left, first);
    }

    private static FinanceOverviewInvoices invoicesOf(List<FinanceInvoice> waiting) {
        long payable = 0;
        long receivable = 0;
        for (var invoice : waiting) {
            long amount = invoice.openCents();
            if (invoice.direction() == InvoiceDirection.INCOMING) payable += amount;
            else receivable += amount;
        }
        var next = waiting.stream()
                .limit(NEXT_INVOICES)
                .map(invoice -> new FinanceOverviewInvoice(
                        invoice.id(),
                        invoice.direction(),
                        invoice.status(),
                        invoice.counterpartyName(),
                        invoice.dueDate(),
                        invoice.amountCents(),
                        invoice.accountId()))
                .toList();
        return new FinanceOverviewInvoices(waiting.size(), payable, receivable, next);
    }

    private List<FinanceOverviewCategory> categoriesOf(
            List<ReadableAccount> readable, FinancialYear year, Map<Integer, FinanceCategory> categoryById) {
        var accountIds =
                readable.stream().map(account -> account.account().id()).toList();
        return bookings.totalsByCategory(accountIds, year.start(), year.end()).stream()
                .map(total -> {
                    var category = categoryById.get(total.categoryId());
                    return new FinanceOverviewCategory(
                            total.categoryId(),
                            category == null ? null : category.parentId(),
                            category == null ? "" : category.name(),
                            total.incomeCents(),
                            total.expenseCents());
                })
                .toList();
    }

    private static FinanceOverviewBudget budgetOf(BudgetView view, Map<Integer, FinanceCategory> categoryById) {
        var budget = view.budget();
        var category = categoryById.get(budget.categoryId());
        return new FinanceOverviewBudget(
                budget.id(),
                budget.categoryId(),
                nameOf(category),
                budget.name(),
                view.accountName(),
                view.spending(),
                view.income(),
                view.year().start(),
                view.year().end());
    }
}
