/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryRules;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The budgets a station plans per financial year, and the parts they are split into. A budget plans spending,
 * income or both: spending partly covered by income leaves the station to carry the difference.
 *
 * <p>Every budget can be split into parts, and every part is a budget that can be split again. A part
 * stays within its parent: its year is the parent's, its category is the parent's or one of that category's
 * children, and a parent kept for one account passes that account on. A part's spending is set aside from the
 * parent's spending and its income from the parent's income. The parent of a budget is chosen when it is set
 * aside and never changes, so no budget can end up below itself. A year's plan can start as a copy of the
 * previous year's.
 *
 * <p>Finance managers set budgets aside and change any of them. A budget can have owners, who look after
 * everything below it: they split it into parts, shift money between the parts, change and remove them and
 * name their owners, without ever changing the budget they own or going beyond what it holds. Owners always
 * see their budgets and everything below them, whatever else they may read.
 *
 * <p>Who else reads budgets is the station's choice. By default a budget of one account is read by whoever
 * reads that account, and a budget of the whole station by everybody who reads at least one account. A
 * station that opens its budgets shows all of them to every member allowed to read the budget plan.
 *
 * <p>How much of a budget, its parts included, is used and left within its year is shown, as sums, to every member
 * allowed to read the budget plan once the station opens its budgets to members or the public. Otherwise it is
 * shown only to readers of at least one account, and for a budget kept for one account only to the readers of that
 * account. Which bookings make up that use is shown only to the readers of their accounts. How a booking is
 * counted against a budget is set out in {@code BudgetUsage}. Beside the use stands what procurements ordered against
 * the budget and is not paid yet, shown alike and taken off what is left; a public page leaves it out.
 */
@Singleton
public class FinanceBudgetService {
    private static final int FIRST_PLANNABLE_YEAR = 2000;
    private static final int YEARS_AHEAD = 10;

    private final FinanceBudgetRepository budgets;
    private final FinanceCategoryRepository categories;
    private final FinanceAccountRepository accounts;
    private final FinanceBookingRepository bookings;
    private final FinanceAccessService access;
    private final RestrictionService restrictions;
    private final StationRepository stations;
    private final FinanceChangeLog changes;

    @Inject
    public FinanceBudgetService(
            FinanceBudgetRepository budgets,
            FinanceCategoryRepository categories,
            FinanceAccountRepository accounts,
            FinanceBookingRepository bookings,
            FinanceAccessService access,
            RestrictionService restrictions,
            StationRepository stations,
            FinanceChangeLog changes) {
        this.budgets = budgets;
        this.categories = categories;
        this.accounts = accounts;
        this.bookings = bookings;
        this.access = access;
        this.restrictions = restrictions;
        this.stations = stations;
        this.changes = changes;
    }

    /**
     * The budgets an actor may read, a member of the station or the people of a partner station, each with what it
     * holds and used in its year and what the actor may do with it. Only the bookings of the years asked for are
     * read. The people of a partner station never get the owners, since those name the station's own members, groups
     * and tags.
     *
     * @param actor who reads
     * @param year  the financial year, null for every year
     * @return the budgets, the earliest year first
     */
    public List<BudgetView> budgets(FinanceActor actor, @Nullable Integer year) {
        int stationId = actor.stationId();
        var tree = new Tree(budgets.findByStation(stationId));
        var settings = categories.settings(stationId);
        boolean manager = actor.manager();
        var owned = actor.ownedBudgets();
        var visible = visibleTo(actor, tree);
        var hidden = hiddenFrom(actor, tree);
        var owners = budgets.ownersAt(stationId);
        var accountNames = new HashMap<Integer, String>();
        accounts.findByStation(stationId).forEach(account -> accountNames.put(account.id(), account.name()));
        var fundNames = access.distinguishingFundNames(stationId);
        var shown = tree.all().stream()
                .filter(budget -> visible.contains(budget.id()))
                .filter(budget -> year == null || budget.year() == year)
                .toList();
        var counted = usedIn(stationId, tree, shown, settings);
        var used = counted.used();
        var ordered = budgets.orderedByBudget(stationId);
        var showsUse = usageShownTo(actor, tree, counted.places(), hidden);
        return shown.stream()
                .map(budget -> viewOf(
                        budget,
                        accountNames,
                        fundNames,
                        actor.partner() ? Map.of() : owners,
                        tree,
                        settings,
                        used,
                        ordered,
                        showsUse.test(budget),
                        manager,
                        owned,
                        hidden))
                .toList();
    }

    /**
     * The budget money booked on a category, an account and one fund of it on a day would count against, by the rule
     * the plan counts bookings with. Where the caller may not read that budget, the nearest one above it they read is
     * named instead, since the money counts towards it too. An invoice shows it next to its category.
     *
     * @param session    the caller
     * @param accountId  the account
     * @param fundId     the fund of the account the money is booked on, or null for the account's first fund
     * @param categoryId the category
     * @param day        the day the money is or would be booked, which decides the financial year
     * @return the budget with its name and year, empty when none fits or the caller may not read it
     */
    public Optional<BudgetMatch> budgetFor(
            StationSession session, int accountId, @Nullable Integer fundId, int categoryId, LocalDate day) {
        int stationId = session.stationId();
        var settings = categories.settings(stationId);
        int year = settings.yearOf(day).year();
        var byId = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(stationId).forEach(category -> byId.put(category.id(), category));
        var tree = new Tree(budgets.findByStation(stationId));
        var readable = visibleTo(access.actorOf(session), tree);
        if (fundId != null) access.requireFundOf(accountId, fundId);
        Integer bookedOn = fundId != null ? fundId : access.firstFundOf(accountId);
        return new BudgetUsage(tree.all(), byId)
                .budgetOf(categoryId, accountId, bookedOn, year)
                .flatMap(budget -> nearestReadable(tree, budget, readable))
                .map(budget -> new BudgetMatch(
                        budget.id(),
                        budget.name(),
                        Optional.ofNullable(byId.get(budget.categoryId()))
                                .map(FinanceCategory::name)
                                .orElse(""),
                        year));
    }

    /**
     * The budget itself where the reader reads it, else the nearest one above it they read: money taken by a part
     * also counts towards the budgets above it.
     */
    private static Optional<FinanceBudget> nearestReadable(Tree tree, FinanceBudget budget, Set<Integer> readable) {
        Optional<FinanceBudget> current = Optional.of(budget);
        for (int depth = 0; current.isPresent() && depth <= tree.all().size(); depth++) {
            if (readable.contains(current.get().id())) return current;
            current = tree.parentOf(current.get());
        }
        return Optional.empty();
    }

    /**
     * A budget some money counts against.
     *
     * @param budgetId     the budget
     * @param name         its own name, or null where it goes by its category
     * @param categoryName the name of its category
     * @param year         its financial year
     */
    public record BudgetMatch(int budgetId, @Nullable String name, String categoryName, int year) {}

    /**
     * The budgets an actor may read, without what they hold, for a caller that only needs to know which they are.
     *
     * @param actor who reads
     * @return the budgets, the earliest year first
     */
    public List<FinanceBudget> readable(FinanceActor actor) {
        var tree = new Tree(budgets.findByStation(actor.stationId()));
        var visible = visibleTo(actor, tree);
        return tree.all().stream()
                .filter(budget -> visible.contains(budget.id()))
                .toList();
    }

    /**
     * The budgets an actor answers for, which others may charge only through them: every budget of the station for a
     * finance manager, otherwise the budgets they own with every part below them.
     *
     * @param actor who charges
     * @return the ids of those budgets
     */
    public Set<Integer> ownedIds(FinanceActor actor) {
        var tree = new Tree(budgets.findByStation(actor.stationId()));
        var owned = new HashSet<Integer>();
        if (actor.manager()) {
            tree.all().forEach(budget -> owned.add(budget.id()));
            return owned;
        }
        actor.ownedBudgets().forEach(id -> owned.addAll(tree.subtreeOf(id)));
        return owned;
    }

    /**
     * Which budgets the caller sees the use of. A station that opens its budgets to its members shows the use of every
     * budget to every member allowed to read the plan. Otherwise the use sums up money booked on accounts and funds,
     * so it stays with whoever reads all of them: the use of a budget shows only where the caller reads every account,
     * or the fund on it, that a booking counted by the budget or by a part below it lies on, and for a budget kept for
     * one account only to that account's readers. Everybody else sees the plan with the use withheld. Seeing a budget
     * as a finance manager or as an owner shows its plan, not the money. Parts hidden from a partner station count
     * neither way.
     */
    private Predicate<FinanceBudget> usageShownTo(
            FinanceActor actor, Tree tree, Map<Integer, Set<BudgetUsage.Place>> places, Set<Integer> hidden) {
        if (!actor.partner()
                && actor.readsPlan()
                && categories.settings(actor.stationId()).budgetVisibility().openToMembers()) {
            return budget -> true;
        }
        var reach = actor.reach();
        return budget -> {
            if (budget.accountId() != null && !readsMoneyOf(actor, budget)) return false;
            return tree.subtreeOf(budget.id(), hidden).stream()
                    .flatMap(id -> places.getOrDefault(id, Set.of()).stream())
                    .allMatch(place -> reach.reads(place.accountId(), place.fundId()));
        };
    }

    /**
     * The budgets of a station in the financial year running today that are no part of another, with what they
     * hold and used, for a station that opens its budgets to the public. Nothing about who owns them or which
     * accounts they are for is included.
     *
     * @param stationId the station, already known to show its budgets in public
     * @return the budgets, the earliest first
     */
    public List<RunningBudget> runningFrames(int stationId) {
        var tree = new Tree(budgets.findByStation(stationId));
        var settings = categories.settings(stationId);
        var year = settings.yearOf(todayAt(stationId));
        var frames = tree.all().stream()
                .filter(budget -> budget.parentId() == null && budget.year() == year.year())
                .toList();
        var used = usedIn(stationId, tree, frames, settings).used();
        return frames.stream()
                .map(budget -> new RunningBudget(
                        budget,
                        year,
                        sideOf(budget, tree, used, null, true, BudgetSide.Kind.SPENDING, Set.of()),
                        sideOf(budget, tree, used, null, true, BudgetSide.Kind.INCOME, Set.of())))
                .toList();
    }

    /**
     * A budget of the financial year running today, with what it holds and used.
     *
     * @param budget   the budget
     * @param year     its financial year
     * @param spending its spending side
     * @param income   its income side
     */
    public record RunningBudget(FinanceBudget budget, FinancialYear year, BudgetSide spending, BudgetSide income) {}

    /**
     * What some budgets used in their years, counting every booking of the station once against the budget it
     * belongs to. Only the days those years reach are read.
     */
    private BudgetUsage.Counted usedIn(int stationId, Tree tree, List<FinanceBudget> asked, FinanceSettings settings) {
        var span = BudgetUsage.spanOf(asked, settings).orElse(null);
        if (span == null) return BudgetUsage.Counted.NONE;
        var byId = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(stationId).forEach(category -> byId.put(category.id(), category));
        var counted = bookings.findCountable(stationId, span.start(), span.end());
        return new BudgetUsage(tree.all(), byId).counted(counted);
    }

    /**
     * One side of a budget: what it plans, what its parts set aside, and where shown what the bookings of the budget
     * and of every part below it took and what procurements ordered against them, so a budget shows how far its whole
     * plan has come. Parts the reader may not see add their plan as further parts, and their use is left out. What is
     * ordered counts on the spending side and is left out where no orders are given, as on a public page.
     */
    private static BudgetSide sideOf(
            FinanceBudget budget,
            Tree tree,
            Map<Integer, BudgetUsage.Use> used,
            @Nullable Map<Integer, Long> ordered,
            boolean showsUse,
            BudgetSide.Kind side,
            Set<Integer> hidden) {
        long planned = budget.plannedOn(side);
        long reserved = tree.partsOf(budget.id()).stream()
                .mapToLong(part -> part.plannedOn(side))
                .sum();
        long others = tree.partsOf(budget.id()).stream()
                .filter(part -> hidden.contains(part.id()))
                .mapToLong(part -> part.plannedOn(side))
                .sum();
        long free = planned - reserved;
        Long spent = showsUse
                ? tree.subtreeOf(budget.id(), hidden).stream()
                        .mapToLong(id ->
                                used.getOrDefault(id, BudgetUsage.Use.NONE).on(side))
                        .sum()
                : null;
        Long orderedOnSide = orderedOn(budget, tree, ordered, showsUse, side, hidden);
        Long left = spent == null ? null : planned - spent - Objects.requireNonNullElse(orderedOnSide, 0L);
        return new BudgetSide(planned, reserved, free, spent, left, others, orderedOnSide);
    }

    /** What procurements ordered against a budget and the parts below it, on its spending side where its use shows. */
    private static @Nullable Long orderedOn(
            FinanceBudget budget,
            Tree tree,
            @Nullable Map<Integer, Long> ordered,
            boolean showsUse,
            BudgetSide.Kind side,
            Set<Integer> hidden) {
        if (ordered == null || !showsUse) return null;
        if (side != BudgetSide.Kind.SPENDING) return 0L;
        return tree.subtreeOf(budget.id(), hidden).stream()
                .mapToLong(id -> ordered.getOrDefault(id, 0L))
                .sum();
    }

    /**
     * One budget, for the route to check its station.
     *
     * @param id the budget
     * @return the budget, empty when there is none of that id
     */
    public Optional<FinanceBudget> findBudget(int id) {
        return budgets.findById(id);
    }

    /**
     * Sets a budget aside: its own by a finance manager, a part by an owner of a budget at or above it, a member of
     * the station or the people of a partner station the budget is given to.
     *
     * @param actor who sets it aside
     * @param draft the budget entered; the owners of a part a partner station sets aside are left empty
     * @return the stored budget
     */
    public FinanceBudget create(FinanceActor actor, BudgetDraft draft) {
        int stationId = actor.stationId();
        Integer parentId = draft.parentId();
        return Transactions.call(() -> {
            budgets.lockStation(stationId);
            var tree = new Tree(budgets.findByStation(stationId));
            FinanceBudget parent = parentId == null
                    ? null
                    : tree.find(parentId).orElseThrow(FinanceRefusal.BUDGET_PARENT_NOT_HERE::raise);
            boolean manager = actor.manager();
            if (!manager) {
                if (parent == null) throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
                requireOwnsAtOrAbove(actor, tree, parent, FinanceRefusal.BUDGET_PARENT_NOT_HERE);
            }
            var checked = checked(stationId, draft, parent);
            var owners = actor.partner()
                    ? RestrictionAudience.empty()
                    : ownersOf(stationId, draft.owners(), RestrictionAudience.empty());
            if (!manager) {
                var splitFrom = Objects.requireNonNull(parent, "an owner splits a budget");
                requireReadableAccount(actor, checked.accountId(), splitFrom.accountId());
                requireRoomIn(splitFrom, tree, null, checked);
            }
            var created = budgets.create(stationId, checked);
            restrictions.setAudience(RestrictionType.FINANCE_BUDGET_OWNERS, created.id(), owners);
            changes.record(
                    actor.changedBy(),
                    budgetEntry(created, ChangeAction.CREATED).fields(null, budgetFields(created)));
            return created;
        });
    }

    /**
     * Changes a budget: any by a finance manager, a part by an owner of a budget above it. The owners
     * of a part stay as they are when a partner station changes it.
     *
     * @param actor  who changes it
     * @param budget the budget, already known to be at the actor's station
     * @param draft  the values entered
     * @return the stored budget
     */
    public FinanceBudget update(FinanceActor actor, FinanceBudget budget, BudgetDraft draft) {
        return Transactions.call(() -> {
            budgets.lockStation(budget.stationId());
            var tree = new Tree(budgets.findByStation(budget.stationId()));
            boolean manager = actor.manager();
            var parent = tree.parentOf(budget).orElse(null);
            if (!manager) requireMayChange(actor, tree, budget, parent);
            Integer fallback = actor.partner() ? budget.fundId() : parent == null ? null : parent.fundId();
            var checked = checked(budget.stationId(), draft, parent, budget.fundId(), fallback);
            var kept = restrictions.audienceOf(RestrictionType.FINANCE_BUDGET_OWNERS, budget.id());
            var owners = actor.partner() ? kept : ownersOf(budget.stationId(), draft.owners(), kept);
            boolean moves = checked.categoryId() != budget.categoryId()
                    || !Objects.equals(checked.accountId(), budget.accountId())
                    || !Objects.equals(checked.fundId(), budget.fundId())
                    || !Objects.equals(checked.year(), budget.year());
            if (moves && tree.hasParts(budget.id())) throw FinanceRefusal.BUDGET_HAS_PARTS.raise();
            if (!manager) {
                var splitFrom = Objects.requireNonNull(parent, "an owner changes a part");
                if (!Objects.equals(checked.accountId(), budget.accountId())) {
                    requireReadableAccount(actor, checked.accountId(), splitFrom.accountId());
                }
                requireRoomIn(splitFrom, tree, budget.id(), checked);
                requirePartsStillFit(budget, checked, tree);
            }
            var updated = budgets.update(budget.id(), checked).orElseThrow(FinanceRefusal.BUDGET_NOT_HERE::raise);
            restrictions.setAudience(RestrictionType.FINANCE_BUDGET_OWNERS, budget.id(), owners);
            changes.change(
                    actor.changedBy(),
                    budgetEntry(updated, ChangeAction.CHANGED),
                    budgetFields(budget),
                    budgetFields(updated));
            return updated;
        });
    }

    /**
     * Removes a budget with its parts: any by a finance manager, a part by an owner of a budget above
     * it.
     *
     * @param actor  who removes it
     * @param budget the budget, already known to be at the actor's station
     */
    public void delete(FinanceActor actor, FinanceBudget budget) {
        Transactions.run(() -> {
            budgets.lockStation(budget.stationId());
            if (!actor.manager()) {
                var tree = new Tree(budgets.findByStation(budget.stationId()));
                requireMayChange(actor, tree, budget, tree.parentOf(budget).orElse(null));
            }
            budgets.delete(budget.id(), budget.stationId());
            changes.record(
                    actor.changedBy(), budgetEntry(budget, ChangeAction.DELETED).fields(budgetFields(budget), null));
        });
    }

    private static ChangeEntry budgetEntry(FinanceBudget budget, ChangeAction action) {
        String label = budget.name().isBlank() ? "#" + budget.id() + " (" + budget.year() + ")" : budget.name();
        return ChangeEntry.of(budget.stationId(), ChangeSubject.BUDGET, budget.id(), action, label)
                .on(budget.accountId(), budget.fundId())
                .onBudget(action == ChangeAction.DELETED ? null : budget.id());
    }

    private static Map<String, Object> budgetFields(FinanceBudget budget) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("name", budget.name());
        fields.put("year", budget.year());
        fields.put("spendingCents", budget.spendingCents());
        fields.put("incomeCents", budget.incomeCents());
        return fields;
    }

    /**
     * Takes the previous financial year's budgets into a year that has none yet, as the starting point of its plan:
     * every budget with its parts, category, account, name, amounts and owners. A budget on an archived category or
     * account stays behind with everything below it, and whom a budget is given to at partner stations is not
     * taken along; both are decided for each year anew. The amounts were checked against their categories when
     * they were saved, and a category keeps every side its budgets plan, so the copies need no check of their own.
     *
     * @param session the caller, who sets up the station's finances
     * @param year    the financial year to fill
     * @return the budgets set aside, parents before their parts; none when the previous year has none
     */
    public List<FinanceBudget> copyPreviousYear(StationSession session, int year) {
        if (!isManager(session)) throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
        int stationId = session.stationId();
        requirePlannableYear(stationId, year);
        return Transactions.call(() -> {
            budgets.lockStation(stationId);
            var all = budgets.findByStation(stationId);
            if (all.stream().anyMatch(budget -> budget.year() == year)) {
                throw FinanceRefusal.BUDGET_YEAR_NOT_EMPTY.raise();
            }
            var owners = budgets.ownersAt(stationId);
            var retired = retiredAt(stationId);
            var copies = new HashMap<Integer, Integer>();
            var created = new ArrayList<FinanceBudget>();
            all.stream()
                    .filter(budget -> budget.year() == year - 1)
                    .sorted(Comparator.comparingInt(FinanceBudget::id))
                    .filter(budget -> !retired.test(budget))
                    .filter(budget -> budget.parentId() == null || copies.containsKey(budget.parentId()))
                    .forEach(budget -> {
                        Integer parentId = budget.parentId();
                        var copy = budgets.create(
                                stationId,
                                new BudgetDraft(
                                        budget.categoryId(),
                                        budget.accountId(),
                                        parentId == null ? null : copies.get(parentId),
                                        budget.name(),
                                        year,
                                        budget.spendingCents(),
                                        budget.incomeCents(),
                                        null,
                                        budget.fundId()));
                        restrictions.setAudience(
                                RestrictionType.FINANCE_BUDGET_OWNERS,
                                copy.id(),
                                owners.getOrDefault(budget.id(), RestrictionAudience.empty()));
                        copies.put(budget.id(), copy.id());
                        created.add(copy);
                    });
            return created;
        });
    }

    /** Whether a budget is on an archived category or account, which a new year leaves behind. */
    private Predicate<FinanceBudget> retiredAt(int stationId) {
        var archivedCategories = new HashSet<Integer>();
        categories.findByStation(stationId).stream()
                .filter(FinanceCategory::archived)
                .forEach(category -> archivedCategories.add(category.id()));
        var archivedAccounts = new HashSet<Integer>();
        accounts.findByStation(stationId).stream()
                .filter(FinanceAccount::archived)
                .forEach(account -> archivedAccounts.add(account.id()));
        return budget -> archivedCategories.contains(budget.categoryId())
                || (budget.accountId() != null && archivedAccounts.contains(budget.accountId()));
    }

    /**
     * Refuses a year before 2000 or more than ten years after the financial year running at the station.
     *
     * @param stationId the station
     * @param year      the financial year
     */
    public void requirePlannableYear(int stationId, int year) {
        int current = categories.settings(stationId).yearOf(todayAt(stationId)).year();
        if (year < FIRST_PLANNABLE_YEAR || year > current + YEARS_AHEAD) {
            throw FinanceRefusal.BUDGET_YEAR_INVALID.raise();
        }
    }

    private LocalDate todayAt(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    private static boolean isManager(StationSession session) {
        return session.hasPermission(StationPermission.FINANCE_MANAGER);
    }

    /**
     * Whether an actor sees a budget by the money they reach: a budget of the whole station once they reach anything,
     * one of an account they read, or one kept for a fund they read.
     */
    private static boolean seesByMoney(FinanceActor actor, FinanceBudget budget) {
        if (budget.accountId() == null)
            return !actor.accounts().isEmpty() || !actor.funds().isEmpty();
        return readsMoneyOf(actor, budget);
    }

    /**
     * Whether an actor reads the money of a budget kept for an account: they read the account, or the fund the budget
     * is kept for.
     */
    private static boolean readsMoneyOf(FinanceActor actor, FinanceBudget budget) {
        int accountId = Objects.requireNonNull(budget.accountId(), "a budget kept for an account");
        Integer fundId = budget.fundId();
        return actor.accountIds().contains(accountId)
                || (fundId != null && actor.fundIds().contains(fundId));
    }

    /**
     * The budgets an actor sees. A member sees them as the station opens them, all of them only where they may
     * read the plan; the people of a partner station see the budgets of the accounts shared with it, with
     * everything below them, and the budgets given to it with the parts below them that lie on what they read or on
     * no account, never a part kept on an account they do not read.
     */
    private Set<Integer> visibleTo(FinanceActor actor, Tree tree) {
        var visible = new HashSet<Integer>();
        if (actor.partner()) {
            tree.all().stream()
                    .filter(budget -> budget.accountId() != null && readsMoneyOf(actor, budget))
                    .forEach(budget -> visible.addAll(tree.subtreeOf(budget.id())));
        } else if (actor.manager()
                || (actor.readsPlan()
                        && categories
                                .settings(actor.stationId())
                                .budgetVisibility()
                                .openToMembers())) {
            tree.all().forEach(budget -> visible.add(budget.id()));
        } else {
            readableByAccount(actor, tree.all()).forEach(budget -> visible.add(budget.id()));
        }
        var hidden = hiddenFrom(actor, tree);
        actor.ownedBudgets().forEach(id -> visible.addAll(tree.subtreeOf(id, hidden)));
        return visible;
    }

    /**
     * The parts below the budgets given to a partner station that it does not see: those kept on an account other
     * than their given budget's, which the partner does not read. Only a given budget on no account can have such
     * parts, since a part stays on its budget's account; everything below a hidden part is hidden with it. A member of
     * the station has none.
     */
    private Set<Integer> hiddenFrom(FinanceActor actor, Tree tree) {
        if (!actor.partner()) return Set.of();
        var hidden = new HashSet<Integer>();
        for (int givenId : actor.ownedBudgets()) {
            var given = tree.find(givenId).orElse(null);
            if (given == null) continue;
            for (int partId : tree.subtreeOf(givenId)) {
                var part = tree.find(partId).orElseThrow();
                if (partId != givenId
                        && !actor.ownedBudgets().contains(partId)
                        && part.accountId() != null
                        && !Objects.equals(part.accountId(), given.accountId())
                        && !readsMoneyOf(actor, part)) {
                    hidden.add(partId);
                }
            }
        }
        return hidden;
    }

    /**
     * Refuses a caller who owns neither the budget nor one above it. A budget the caller cannot see at all is
     * answered as not being there, so its id reveals nothing.
     */
    private void requireOwnsAtOrAbove(FinanceActor actor, Tree tree, FinanceBudget budget, FinanceRefusal unseen) {
        if (!visibleTo(actor, tree).contains(budget.id())) throw unseen.raise();
        var owned = actor.ownedBudgets();
        boolean owns = tree.lineOf(budget).stream().anyMatch(line -> owned.contains(line.id()));
        if (owns) return;
        throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
    }

    private void requireMayChange(FinanceActor actor, Tree tree, FinanceBudget budget, @Nullable FinanceBudget parent) {
        if (!visibleTo(actor, tree).contains(budget.id())) throw FinanceRefusal.BUDGET_NOT_HERE.raise();
        var owned = actor.ownedBudgets();
        if (parent != null && tree.lineOf(parent).stream().anyMatch(line -> owned.contains(line.id()))) return;
        throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
    }

    /**
     * Refuses an owner who puts a part on an account they do not read. The account a part takes over from its
     * budget is no choice of theirs and shows them nothing new, so it is always allowed.
     */
    private static void requireReadableAccount(
            FinanceActor actor, @Nullable Integer accountId, @Nullable Integer inherited) {
        if (accountId == null || accountId.equals(inherited)) return;
        if (!actor.accountIds().contains(accountId)) throw FinanceRefusal.BUDGET_ACCOUNT_NOT_YOURS.raise();
    }

    /** Refuses a change that leaves the budget's own parts setting aside more than it then plans on a side. */
    private static void requirePartsStillFit(FinanceBudget budget, BudgetDraft changed, Tree tree) {
        var parts = tree.partsOf(budget.id());
        for (var side : BudgetSide.Kind.values()) {
            long taken = parts.stream().mapToLong(part -> part.plannedOn(side)).sum();
            if (taken > plannedOn(changed, side)) throw FinanceRefusal.BUDGET_PARTS_EXCEED.raise();
        }
    }

    /** Refuses a part that would, together with its siblings, set aside more than its parent plans on a side. */
    private static void requireRoomIn(FinanceBudget parent, Tree tree, @Nullable Integer replacedId, BudgetDraft part) {
        var siblings = tree.partsOf(parent.id()).stream()
                .filter(sibling -> !Integer.valueOf(sibling.id()).equals(replacedId))
                .toList();
        for (var side : BudgetSide.Kind.values()) {
            long taken = plannedOn(part, side)
                    + siblings.stream()
                            .mapToLong(sibling -> sibling.plannedOn(side))
                            .sum();
            if (taken > parent.plannedOn(side)) throw FinanceRefusal.BUDGET_PARTS_EXCEED.raise();
        }
    }

    private static long plannedOn(BudgetDraft draft, BudgetSide.Kind side) {
        return side == BudgetSide.Kind.SPENDING ? draft.spendingCents() : draft.incomeCents();
    }

    private RestrictionAudience ownersOf(int stationId, @Nullable RestrictionAudience given, RestrictionAudience kept) {
        var owners = given == null ? kept : given.distinct();
        if (!restrictions.ofStation(stationId, owners)) throw FinanceRefusal.BUDGET_OWNERS_ELSEWHERE.raise();
        return owners;
    }

    private BudgetDraft checked(int stationId, BudgetDraft draft, @Nullable FinanceBudget parent) {
        return checked(stationId, draft, parent, null, parent == null ? null : parent.fundId());
    }

    /**
     * Checks a budget as entered.
     *
     * @param stationId the station
     * @param draft     the budget entered
     * @param parent    the frame it is a part of, or null
     * @param kept      the fund the budget is kept for so far, which may stay although archived, or null
     * @param fallback  the fund taken where the draft names none: the frame's, or for a partner's change the budget's own
     */
    private BudgetDraft checked(
            int stationId,
            BudgetDraft draft,
            @Nullable FinanceBudget parent,
            @Nullable Integer kept,
            @Nullable Integer fallback) {
        if (draft.spendingCents() < 0 || draft.incomeCents() < 0) throw FinanceRefusal.BUDGET_AMOUNT_NEGATIVE.raise();
        if (draft.spendingCents() == 0 && draft.incomeCents() == 0) throw FinanceRefusal.BUDGET_AMOUNT_EMPTY.raise();
        Integer year = parent == null ? draft.year() : Integer.valueOf(parent.year());
        if (year == null) throw FinanceRefusal.BUDGET_YEAR_INVALID.raise();
        requirePlannableYear(stationId, year);
        var category = FinanceCategoryService.requireOfStation(categories, stationId, draft.categoryId());
        boolean spendsWrongWay =
                draft.spendingCents() > 0 && !CategoryRules.usable(category, CategoryDirection.EXPENSE, category.id());
        boolean receivesWrongWay =
                draft.incomeCents() > 0 && !CategoryRules.usable(category, CategoryDirection.INCOME, category.id());
        if (spendsWrongWay || receivesWrongWay) throw FinanceRefusal.BUDGET_SIDE_NOT_FOR_CATEGORY.raise();
        Integer accountId = draft.accountId();
        if (accountId != null) {
            accounts.findById(accountId)
                    .filter(account -> account.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.BUDGET_ACCOUNT_NOT_HERE::raise);
        }
        Integer named = draft.fundId() != null ? draft.fundId() : fallback;
        if (parent != null && !fitsInto(category, accountId, named, parent)) {
            throw FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME.raise();
        }
        Integer fundId = fundOf(accountId, named, kept);
        String name = Texts.strip(draft.name());
        return new BudgetDraft(
                category.id(),
                accountId,
                parent == null ? null : parent.id(),
                name,
                year,
                draft.spendingCents(),
                draft.incomeCents(),
                draft.owners(),
                fundId);
    }

    /**
     * The fund a budget is kept for: none without an account, else the fund named or the account's first fund. A fund
     * of another account is refused, and an archived one only stays where the budget already had it.
     */
    private @Nullable Integer fundOf(@Nullable Integer accountId, @Nullable Integer named, @Nullable Integer kept) {
        if (accountId == null) {
            if (named != null) throw FinanceRefusal.FUND_NOT_HERE.raise();
            return null;
        }
        if (named == null || !named.equals(kept)) return access.fundOf(accountId, named);
        access.requireFundOf(accountId, named);
        return named;
    }

    private static boolean fitsInto(
            FinanceCategory category, @Nullable Integer accountId, @Nullable Integer fundId, FinanceBudget parent) {
        boolean sameCategory = category.id() == parent.categoryId();
        boolean childCategory = Integer.valueOf(parent.categoryId()).equals(category.parentId());
        Integer parentAccount = parent.accountId();
        boolean accountFits = parentAccount == null || parentAccount.equals(accountId);
        Integer parentFund = parent.fundId();
        boolean fundFits = parentFund == null || parentFund.equals(fundId);
        return (sameCategory || childCategory) && accountFits && fundFits;
    }

    private static List<FinanceBudget> readableByAccount(FinanceActor actor, List<FinanceBudget> all) {
        return all.stream().filter(budget -> seesByMoney(actor, budget)).toList();
    }

    private BudgetView viewOf(
            FinanceBudget budget,
            Map<Integer, String> accountNames,
            Map<Integer, String> fundNames,
            Map<Integer, RestrictionAudience> ownersById,
            Tree tree,
            FinanceSettings settings,
            Map<Integer, BudgetUsage.Use> used,
            Map<Integer, Long> ordered,
            boolean showsUse,
            boolean manager,
            Set<Integer> owned,
            Set<Integer> hidden) {
        boolean ownsHere = tree.lineOf(budget).stream().anyMatch(line -> owned.contains(line.id()));
        boolean ownsAbove = tree.parentOf(budget)
                .map(parent -> tree.lineOf(parent).stream().anyMatch(line -> owned.contains(line.id())))
                .orElse(false);
        var owners = manager || ownsHere
                ? ownersById.getOrDefault(budget.id(), RestrictionAudience.empty())
                : RestrictionAudience.empty();
        Integer accountId = budget.accountId();
        String accountName = accountId == null ? null : accountNames.get(accountId);
        Integer fundId = budget.fundId();
        if (accountName != null && fundId != null && fundNames.containsKey(fundId)) {
            accountName = FinanceFund.labelOn(accountName, fundNames.get(fundId));
        }
        return new BudgetView(
                budget,
                accountName,
                budget.yearIn(settings),
                sideOf(budget, tree, used, ordered, showsUse, BudgetSide.Kind.SPENDING, hidden),
                sideOf(budget, tree, used, ordered, showsUse, BudgetSide.Kind.INCOME, hidden),
                owners,
                manager || ownsAbove,
                manager || ownsHere);
    }

    /** A station's budgets as the tree their parents make. */
    private static final class Tree {
        private final List<FinanceBudget> all;
        private final Map<Integer, FinanceBudget> byId = new HashMap<>();
        private final Map<Integer, List<FinanceBudget>> parts = new HashMap<>();

        private Tree(List<FinanceBudget> all) {
            this.all = all;
            for (var budget : all) {
                byId.put(budget.id(), budget);
                Integer parentId = budget.parentId();
                if (parentId != null)
                    parts.computeIfAbsent(parentId, id -> new ArrayList<>()).add(budget);
            }
        }

        private List<FinanceBudget> all() {
            return all;
        }

        private Optional<FinanceBudget> find(int id) {
            return Optional.ofNullable(byId.get(id));
        }

        private Optional<FinanceBudget> parentOf(FinanceBudget budget) {
            Integer parentId = budget.parentId();
            return parentId == null ? Optional.empty() : find(parentId);
        }

        private List<FinanceBudget> partsOf(int id) {
            return parts.getOrDefault(id, List.of());
        }

        private boolean hasParts(int id) {
            return !partsOf(id).isEmpty();
        }

        /** The budget and every budget above it, the budget itself first. */
        private List<FinanceBudget> lineOf(FinanceBudget budget) {
            var line = new ArrayList<FinanceBudget>();
            FinanceBudget current = budget;
            while (current != null) {
                line.add(current);
                current = parentOf(current).orElse(null);
            }
            return line;
        }

        /** The ids of a budget and every budget below it. */
        private Set<Integer> subtreeOf(int id) {
            return subtreeOf(id, Set.of());
        }

        /** A budget and everything below it, leaving out some parts with everything below them. */
        private Set<Integer> subtreeOf(int id, Set<Integer> without) {
            var ids = new HashSet<Integer>();
            var open = new ArrayDeque<Integer>();
            open.add(id);
            while (!open.isEmpty()) {
                int next = open.poll();
                if (without.contains(next) && next != id) continue;
                if (ids.add(next)) partsOf(next).forEach(part -> open.add(part.id()));
            }
            return ids;
        }
    }
}
