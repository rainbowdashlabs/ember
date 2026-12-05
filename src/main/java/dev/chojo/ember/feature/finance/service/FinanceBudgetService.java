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
import dev.chojo.ember.feature.finance.entity.BudgetPeriod;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * The budgets a station sets aside, and the parts they are split into.
 *
 * <p>Every budget can be split into parts, and every part is a budget that can be split again. A part
 * stays within its parent: its category is the parent's or one of that category's children, and a parent
 * kept for one account passes that account on. While a part runs, its amount is set aside from the parent;
 * after it ended, the parent has it free again. The parent of a budget is chosen when it is set aside and
 * never changes, so no budget can end up below itself.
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
 * <p>How much of a budget's running period is used and left is shown, as sums, to every member allowed to read
 * the budget plan once the station opens its budgets to members or the public. Otherwise it is shown only to
 * readers of at least one account, and for a budget kept for one account only to the readers of that account. Which
 * bookings make up that use is shown only to the readers of their accounts. How a booking is counted
 * against a budget is set out in {@code BudgetUsage}.
 */
@Singleton
public class FinanceBudgetService {
    private final FinanceBudgetRepository budgets;
    private final FinanceCategoryRepository categories;
    private final FinanceAccountRepository accounts;
    private final FinanceBookingRepository bookings;
    private final FinanceAccessService access;
    private final RestrictionService restrictions;
    private final StationRepository stations;

    @Inject
    public FinanceBudgetService(
            FinanceBudgetRepository budgets,
            FinanceCategoryRepository categories,
            FinanceAccountRepository accounts,
            FinanceBookingRepository bookings,
            FinanceAccessService access,
            RestrictionService restrictions,
            StationRepository stations) {
        this.budgets = budgets;
        this.categories = categories;
        this.accounts = accounts;
        this.bookings = bookings;
        this.access = access;
        this.restrictions = restrictions;
        this.stations = stations;
    }

    /**
     * The budgets the caller may read, each with what it holds and used today and what the caller may do
     * with it.
     *
     * @param session the caller
     * @return the budgets, the earliest first
     */
    public List<BudgetView> budgets(StationSession session) {
        return budgetsAs(readerOf(session));
    }

    /**
     * The budgets a reader may read, a member of the station or the people of a partner station, each with what it
     * holds and used today and what the reader may do with it. The people of a partner station never get the
     * owners, since those name the station's own members, groups and tags.
     *
     * @param reader who reads
     * @return the budgets, the earliest first
     */
    public List<BudgetView> budgetsAs(BudgetReader reader) {
        int stationId = reader.stationId();
        var tree = new Tree(budgets.findByStation(stationId));
        var today = todayAt(stationId);
        boolean manager = reader.manager();
        var owned = reader.owned();
        var visible = visibleTo(reader, tree);
        var owners = budgets.ownersAt(stationId);
        var accountNames = new HashMap<Integer, String>();
        accounts.findByStation(stationId).forEach(account -> accountNames.put(account.id(), account.name()));
        var shown = tree.all().stream()
                .filter(budget -> visible.contains(budget.id()))
                .toList();
        var used = usedToday(stationId, tree, shown, today);
        var showsUse = usageShownTo(reader);
        return shown.stream()
                .map(budget -> viewOf(
                        budget,
                        accountNames,
                        reader.partner() ? Map.of() : owners,
                        tree,
                        today,
                        used,
                        showsUse.test(budget),
                        manager,
                        owned))
                .toList();
    }

    /**
     * Which budgets the caller sees the use of. A station that opens its budgets to its members shows the use
     * of every budget to every member allowed to read the plan. Otherwise the use sums up the money of
     * accounts, so it stays with their readers: the use of a budget kept for one account with that account's
     * readers, the use of a budget of the whole station with everybody who reads at least one account. Seeing a
     * budget as a finance manager or as an owner shows its plan, not the money.
     */
    private Predicate<FinanceBudget> usageShownTo(BudgetReader reader) {
        if (!reader.partner()
                && reader.readsPlan()
                && categories.settings(reader.stationId()).budgetVisibility().openToMembers()) {
            return budget -> true;
        }
        var readable = reader.readableAccounts();
        if (readable.isEmpty()) return budget -> false;
        return budget -> budget.accountId() == null || readable.contains(budget.accountId());
    }

    /**
     * The budgets of a station that run today and are no part of another, with what they hold and used, for a
     * station that opens its budgets to the public. Nothing about who owns them or which accounts they are for
     * is included.
     *
     * @param stationId the station, already known to show its budgets in public
     * @return the budgets, the earliest first
     */
    public List<RunningBudget> runningFrames(int stationId) {
        var tree = new Tree(budgets.findByStation(stationId));
        var today = todayAt(stationId);
        var frames = tree.all().stream()
                .filter(budget -> budget.parentId() == null)
                .filter(budget -> budget.periodOn(today).isPresent())
                .toList();
        var used = usedToday(stationId, tree, frames, today);
        return frames.stream()
                .map(budget -> {
                    var period = budget.periodOn(today).orElseThrow();
                    long reserved = reservedOn(budget, tree, today);
                    long spent = used.getOrDefault(budget.id(), 0L);
                    return new RunningBudget(budget, period, reserved, spent, budget.amountCents() - reserved - spent);
                })
                .toList();
    }

    /**
     * A budget running today, with what it holds and used.
     *
     * @param budget        the budget
     * @param period        the period running today
     * @param reservedCents what its parts running today set aside from it
     * @param usedCents     what the bookings counted against it took in the period: spending for an expense budget,
     *                      income for an income budget, each net of what went the other way
     * @param leftCents     its amount less what its parts set aside and what it used, below zero when used beyond
     */
    public record RunningBudget(
            FinanceBudget budget, BudgetPeriod period, long reservedCents, long usedCents, long leftCents) {}

    private LocalDate todayAt(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    /**
     * What some budgets used in their periods running today, counting every booking of the station once against
     * the budget it belongs to. Only the days those periods reach are read.
     */
    private Map<Integer, Long> usedToday(int stationId, Tree tree, List<FinanceBudget> asked, LocalDate today) {
        var span = BudgetUsage.spanOf(asked, today).orElse(null);
        if (span == null) return Map.of();
        var byId = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(stationId).forEach(category -> byId.put(category.id(), category));
        var counted = bookings.findCountable(stationId, span.start(), span.end());
        return new BudgetUsage(tree.all(), byId).usedOn(counted, today);
    }

    private static long reservedOn(FinanceBudget budget, Tree tree, LocalDate today) {
        return tree.partsOf(budget.id()).stream()
                .filter(part -> part.periodOn(today).isPresent())
                .mapToLong(FinanceBudget::amountCents)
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
     * Sets a budget aside: one of its own by a finance manager, or a part of another by a finance manager or
     * an owner of that budget or one above it.
     *
     * @param session the caller
     * @param draft   the budget entered
     * @return the stored budget
     */
    public FinanceBudget create(StationSession session, BudgetDraft draft) {
        return createAs(readerOf(session), draft);
    }

    /**
     * Sets a budget aside as a reader: its own by a finance manager, a part by an owner of a budget at or above it,
     * a member of the station or the people of a partner station the budget is given to.
     *
     * @param reader who sets it aside
     * @param draft  the budget entered; the owners of a part a partner station sets aside are left empty
     * @return the stored budget
     */
    public FinanceBudget createAs(BudgetReader reader, BudgetDraft draft) {
        int stationId = reader.stationId();
        Integer parentId = draft.parentId();
        return Transactions.call(() -> {
            budgets.lockStation(stationId);
            var tree = new Tree(budgets.findByStation(stationId));
            FinanceBudget parent = parentId == null
                    ? null
                    : tree.find(parentId).orElseThrow(FinanceRefusal.BUDGET_PARENT_NOT_HERE::raise);
            boolean manager = reader.manager();
            if (!manager) {
                if (parent == null) throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
                requireOwnsAtOrAbove(reader, tree, parent, FinanceRefusal.BUDGET_PARENT_NOT_HERE);
            }
            var checked = checked(stationId, draft, parent);
            var owners = reader.partner()
                    ? RestrictionAudience.empty()
                    : ownersOf(stationId, draft.owners(), RestrictionAudience.empty());
            if (!manager) {
                var splitFrom = Objects.requireNonNull(parent, "an owner splits a budget");
                requireReadableAccount(reader, checked.accountId(), splitFrom.accountId());
                requireRoomIn(splitFrom, tree, null, checked);
            }
            var created = budgets.create(stationId, checked);
            restrictions.setAudience(RestrictionType.FINANCE_BUDGET_OWNERS, created.id(), owners);
            return created;
        });
    }

    /**
     * Changes a budget: by a finance manager, or by an owner of a budget above it. Its parent stays; a budget
     * split into parts keeps its category and account, so its parts stay within it.
     *
     * @param session the caller
     * @param budget  the budget, already known to be at the caller's station
     * @param draft   the values entered
     * @return the stored budget
     */
    public FinanceBudget update(StationSession session, FinanceBudget budget, BudgetDraft draft) {
        return updateAs(readerOf(session), budget, draft);
    }

    /**
     * Changes a budget as a reader: any by a finance manager, a part by an owner of a budget above it. The owners
     * of a part stay as they are when a partner station changes it.
     *
     * @param reader who changes it
     * @param budget the budget, already known to be at the reader's station
     * @param draft  the values entered
     * @return the stored budget
     */
    public FinanceBudget updateAs(BudgetReader reader, FinanceBudget budget, BudgetDraft draft) {
        return Transactions.call(() -> {
            budgets.lockStation(budget.stationId());
            var tree = new Tree(budgets.findByStation(budget.stationId()));
            boolean manager = reader.manager();
            var parent = tree.parentOf(budget).orElse(null);
            if (!manager) requireMayChange(reader, tree, budget, parent);
            var checked = checked(budget.stationId(), draft, parent);
            var kept = restrictions.audienceOf(RestrictionType.FINANCE_BUDGET_OWNERS, budget.id());
            var owners = reader.partner() ? kept : ownersOf(budget.stationId(), draft.owners(), kept);
            boolean moves = checked.categoryId() != budget.categoryId()
                    || !Objects.equals(checked.accountId(), budget.accountId());
            if (moves && tree.hasParts(budget.id())) throw FinanceRefusal.BUDGET_HAS_PARTS.raise();
            if (!manager) {
                var splitFrom = Objects.requireNonNull(parent, "an owner changes a part");
                if (!Objects.equals(checked.accountId(), budget.accountId())) {
                    requireReadableAccount(reader, checked.accountId(), splitFrom.accountId());
                }
                requireRoomIn(splitFrom, tree, budget.id(), checked);
                requirePartsStillFit(budget, checked, tree);
            }
            var updated = budgets.update(budget.id(), checked).orElseThrow(FinanceRefusal.BUDGET_NOT_HERE::raise);
            restrictions.setAudience(RestrictionType.FINANCE_BUDGET_OWNERS, budget.id(), owners);
            return updated;
        });
    }

    /**
     * Removes a budget with its parts: by a finance manager, or by an owner of a budget above it.
     *
     * @param session the caller
     * @param budget  the budget, already known to be at the caller's station
     */
    public void delete(StationSession session, FinanceBudget budget) {
        deleteAs(readerOf(session), budget);
    }

    /**
     * Removes a budget with its parts as a reader: any by a finance manager, a part by an owner of a budget above
     * it.
     *
     * @param reader who removes it
     * @param budget the budget, already known to be at the reader's station
     */
    public void deleteAs(BudgetReader reader, FinanceBudget budget) {
        Transactions.run(() -> {
            budgets.lockStation(budget.stationId());
            if (!reader.manager()) {
                var tree = new Tree(budgets.findByStation(budget.stationId()));
                requireMayChange(reader, tree, budget, tree.parentOf(budget).orElse(null));
            }
            budgets.delete(budget.id(), budget.stationId());
        });
    }

    private static boolean isManager(StationSession session) {
        return session.hasPermission(StationPermission.FINANCE_MANAGER);
    }

    private BudgetReader readerOf(StationSession session) {
        var readable = new HashSet<Integer>();
        access.readable(session)
                .forEach(account -> readable.add(account.account().id()));
        return new BudgetReader(
                session.stationId(),
                isManager(session),
                budgets.ownedBy(session.stationId(), session.member().id()),
                readable,
                false,
                session.hasPermission(StationPermission.FINANCE_BUDGET_READ));
    }

    /**
     * Who reads and works on a station's budgets.
     *
     * @param stationId        the station keeping the budgets
     * @param manager          whether they set up the station's finances; never for a partner station
     * @param owned            the budgets they own: a member's own, or those given to a partner station
     * @param readableAccounts the accounts they read: a member's, or those shared with a partner station
     * @param partner          whether they are the people of a partner station, who see only the budgets of
     *                         shared accounts and those given to them
     * @param readsPlan        whether they may read the plan where the station opens it to its members
     */
    public record BudgetReader(
            int stationId,
            boolean manager,
            Set<Integer> owned,
            Set<Integer> readableAccounts,
            boolean partner,
            boolean readsPlan) {

        /**
         * The people of a partner station.
         *
         * @param stationId      the station keeping the budgets
         * @param given          the budgets given to the partner station
         * @param sharedAccounts the accounts shared with it
         * @return the reader
         */
        public static BudgetReader partner(int stationId, Set<Integer> given, Set<Integer> sharedAccounts) {
            return new BudgetReader(stationId, false, Set.copyOf(given), Set.copyOf(sharedAccounts), true, false);
        }
    }

    /**
     * The budgets a reader sees. A member sees them as the station opens them, all of them only where they may
     * read the plan; the people of a partner station see the budgets of the accounts shared with it, with
     * everything below them, and the budgets given to it.
     */
    private Set<Integer> visibleTo(BudgetReader reader, Tree tree) {
        var visible = new HashSet<Integer>();
        if (reader.partner()) {
            tree.all().stream()
                    .filter(budget -> budget.accountId() != null
                            && reader.readableAccounts().contains(budget.accountId()))
                    .forEach(budget -> visible.addAll(tree.subtreeOf(budget.id())));
        } else if (reader.manager()
                || (reader.readsPlan()
                        && categories
                                .settings(reader.stationId())
                                .budgetVisibility()
                                .openToMembers())) {
            tree.all().forEach(budget -> visible.add(budget.id()));
        } else {
            readableByAccount(reader, tree.all()).forEach(budget -> visible.add(budget.id()));
        }
        reader.owned().forEach(id -> visible.addAll(tree.subtreeOf(id)));
        return visible;
    }

    /**
     * Refuses a caller who owns neither the budget nor one above it. A budget the caller cannot see at all is
     * answered as not being there, so its id reveals nothing.
     */
    private void requireOwnsAtOrAbove(BudgetReader reader, Tree tree, FinanceBudget budget, FinanceRefusal unseen) {
        var owned = reader.owned();
        boolean owns = tree.lineOf(budget).stream().anyMatch(line -> owned.contains(line.id()));
        if (owns) return;
        if (!visibleTo(reader, tree).contains(budget.id())) throw unseen.raise();
        throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
    }

    private void requireMayChange(
            BudgetReader reader, Tree tree, FinanceBudget budget, @Nullable FinanceBudget parent) {
        var owned = reader.owned();
        if (parent != null && tree.lineOf(parent).stream().anyMatch(line -> owned.contains(line.id()))) return;
        if (!visibleTo(reader, tree).contains(budget.id())) throw FinanceRefusal.BUDGET_NOT_HERE.raise();
        throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
    }

    /**
     * Refuses an owner who puts a part on an account they do not read. The account a part takes over from its
     * budget is no choice of theirs and shows them nothing new, so it is always allowed.
     */
    private static void requireReadableAccount(
            BudgetReader reader, @Nullable Integer accountId, @Nullable Integer inherited) {
        if (accountId == null || accountId.equals(inherited)) return;
        if (!reader.readableAccounts().contains(accountId)) throw FinanceRefusal.BUDGET_ACCOUNT_NOT_YOURS.raise();
    }

    /** Refuses a change that leaves the budget's own parts setting aside more than it then holds. */
    private static void requirePartsStillFit(FinanceBudget budget, BudgetDraft changed, Tree tree) {
        var start = Objects.requireNonNull(changed.startsOn(), "a checked draft has a start");
        var reshaped = new FinanceBudget(
                budget.id(),
                budget.stationId(),
                changed.categoryId(),
                changed.accountId(),
                budget.parentId(),
                "",
                changed.amountCents(),
                start,
                changed.endsOn(),
                changed.repeatInterval());
        var parts = tree.partsOf(budget.id());
        for (var part : parts) {
            var others = parts.stream().filter(other -> other.id() != part.id()).toList();
            requireRoom(reshaped, others, part);
        }
    }

    /**
     * Refuses a part that would at some day, together with its siblings, set aside more than its parent holds.
     */
    private static void requireRoomIn(FinanceBudget parent, Tree tree, @Nullable Integer replacedId, BudgetDraft part) {
        var start = Objects.requireNonNull(part.startsOn(), "a checked draft has a start");
        var candidate = new FinanceBudget(
                replacedId == null ? -1 : replacedId,
                parent.stationId(),
                part.categoryId(),
                part.accountId(),
                parent.id(),
                "",
                part.amountCents(),
                start,
                part.endsOn(),
                part.repeatInterval());
        var siblings = tree.partsOf(parent.id()).stream()
                .filter(sibling -> !Integer.valueOf(sibling.id()).equals(replacedId))
                .toList();
        requireRoom(parent, siblings, candidate);
    }

    /**
     * Refuses parts that would at some day take more than their parent holds. What the parts take only
     * changes where one of them or the parent starts, so the largest sum is reached on one of those days.
     */
    private static void requireRoom(FinanceBudget parent, List<FinanceBudget> siblings, FinanceBudget part) {
        var days = new TreeSet<LocalDate>();
        days.add(part.startsOn());
        days.add(parent.startsOn());
        siblings.forEach(sibling -> days.add(sibling.startsOn()));
        for (var day : days) {
            var running = parent.periodOn(day).orElse(null);
            if (running == null || part.periodOn(day).isEmpty()) continue;
            long taken = part.amountCents()
                    + siblings.stream()
                            .filter(sibling -> sibling.periodOn(day).isPresent())
                            .mapToLong(FinanceBudget::amountCents)
                            .sum();
            if (taken > parent.amountCents()) throw FinanceRefusal.BUDGET_PARTS_EXCEED.raise();
        }
    }

    private RestrictionAudience ownersOf(int stationId, @Nullable RestrictionAudience given, RestrictionAudience kept) {
        var owners = given == null ? kept : given.distinct();
        if (!restrictions.ofStation(stationId, owners)) throw FinanceRefusal.BUDGET_OWNERS_ELSEWHERE.raise();
        return owners;
    }

    private BudgetDraft checked(int stationId, BudgetDraft draft, @Nullable FinanceBudget parent) {
        if (draft.amountCents() < 0) throw FinanceRefusal.BUDGET_AMOUNT_NEGATIVE.raise();
        LocalDate startsOn = draft.startsOn();
        LocalDate endsOn = draft.endsOn();
        if (startsOn == null
                || (draft.repeatInterval() == null && endsOn == null)
                || (endsOn != null && endsOn.isBefore(startsOn))) {
            throw FinanceRefusal.BUDGET_PERIOD_INVALID.raise();
        }
        var category = categories
                .findById(draft.categoryId())
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
        Integer accountId = draft.accountId();
        if (accountId != null) {
            accounts.findById(accountId)
                    .filter(account -> account.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.BUDGET_ACCOUNT_NOT_HERE::raise);
        }
        if (parent != null && !fitsInto(category, accountId, parent)) {
            throw FinanceRefusal.BUDGET_PART_OUTSIDE_FRAME.raise();
        }
        String name = Objects.requireNonNullElse(draft.name(), "").strip();
        return new BudgetDraft(
                category.id(),
                accountId,
                parent == null ? null : parent.id(),
                name,
                draft.amountCents(),
                startsOn,
                endsOn,
                draft.repeatInterval(),
                draft.owners());
    }

    private static boolean fitsInto(FinanceCategory category, @Nullable Integer accountId, FinanceBudget parent) {
        boolean sameCategory = category.id() == parent.categoryId();
        boolean childCategory = Integer.valueOf(parent.categoryId()).equals(category.parentId());
        Integer parentAccount = parent.accountId();
        boolean accountFits = parentAccount == null || parentAccount.equals(accountId);
        return (sameCategory || childCategory) && accountFits;
    }

    private static List<FinanceBudget> readableByAccount(BudgetReader reader, List<FinanceBudget> all) {
        var readable = reader.readableAccounts();
        if (readable.isEmpty()) return List.of();
        return all.stream()
                .filter(budget -> budget.accountId() == null || readable.contains(budget.accountId()))
                .toList();
    }

    private BudgetView viewOf(
            FinanceBudget budget,
            Map<Integer, String> accountNames,
            Map<Integer, RestrictionAudience> ownersById,
            Tree tree,
            LocalDate today,
            Map<Integer, Long> used,
            boolean showsUse,
            boolean manager,
            Set<Integer> owned) {
        boolean ownsHere = tree.lineOf(budget).stream().anyMatch(line -> owned.contains(line.id()));
        boolean ownsAbove = tree.parentOf(budget)
                .map(parent -> tree.lineOf(parent).stream().anyMatch(line -> owned.contains(line.id())))
                .orElse(false);
        var owners = manager || ownsHere
                ? ownersById.getOrDefault(budget.id(), RestrictionAudience.empty())
                : RestrictionAudience.empty();
        var period = budget.periodOn(today).orElse(null);
        long reserved = period == null ? 0 : reservedOn(budget, tree, today);
        long free = period == null ? 0 : budget.amountCents() - reserved;
        Long spent = !showsUse ? null : period == null ? 0L : used.getOrDefault(budget.id(), 0L);
        Long left = spent == null ? null : period == null ? 0L : free - spent;
        Integer accountId = budget.accountId();
        String accountName = accountId == null ? null : accountNames.get(accountId);
        return new BudgetView(
                budget,
                accountName,
                period,
                reserved,
                free,
                spent,
                left,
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
            var ids = new HashSet<Integer>();
            var open = new ArrayDeque<Integer>();
            open.add(id);
            while (!open.isEmpty()) {
                int next = open.poll();
                if (ids.add(next)) partsOf(next).forEach(part -> open.add(part.id()));
            }
            return ids;
        }
    }
}
