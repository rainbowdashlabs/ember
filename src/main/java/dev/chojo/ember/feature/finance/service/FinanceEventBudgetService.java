/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.finance.entity.BudgetLabel;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.EventBudget;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.entity.EventBudgetLink;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.ReimbursementEvent;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Texts;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The budgets appointments and event groups spend, the budgets procurements are ordered against, and the appointments a
 * reimbursement may name.
 *
 * <p>Whoever edits appointments chooses the budget of an appointment or event group: one of its financial year that
 * they own or read. The year is the one the appointment starts in, for a group the one its first part starts in. A part
 * of a group without a budget of its own spends the group's, as long as that budget belongs to the year the part takes
 * place in. Fees asked on the appointment take the budget's account, category and fund as their defaults.
 *
 * <p>Everybody who sees the appointment sees the budget as far as the budget plan shows it to them: the plan to its
 * owners and to whoever reads it, its use only where the plan shows the use. Whoever may choose is told that a budget
 * is chosen even where they do not see it, so they can replace it.
 *
 * <p>Whoever manages procurements orders one against a budget they own, or any budget as a finance manager, of the
 * financial year running today or a later one. Everybody who sees procurements learns that a budget is named, and its name only where they read it.
 *
 * <p>The appointment or group arrives already loaded and checked against the caller's station by
 * {@link FinanceEventBudgetGuards}.
 */
@Singleton
public class FinanceEventBudgetService {
    private static final Logger log = LoggerFactory.getLogger(FinanceEventBudgetService.class);
    private static final int EVENT_SEARCH_LIMIT = 20;
    private static final int EVENT_SEARCH_PAGE = 60;
    private static final int EVENT_SEARCH_PAGES = 5;

    private final FinanceEventBudgetRepository links;
    private final FinanceBudgetRepository budgetRepository;
    private final FinanceBudgetService budgets;
    private final FinanceCategoryRepository categories;
    private final FinanceAccessService access;
    private final StationRepository stations;
    private final EventVisibility eventVisibility;
    private final EventGroupGuards groupGuards;

    @Inject
    public FinanceEventBudgetService(
            FinanceEventBudgetRepository links,
            FinanceBudgetRepository budgetRepository,
            FinanceBudgetService budgets,
            FinanceCategoryRepository categories,
            FinanceAccessService access,
            StationRepository stations,
            EventVisibility eventVisibility,
            EventGroupGuards groupGuards) {
        this.links = links;
        this.budgetRepository = budgetRepository;
        this.budgets = budgets;
        this.categories = categories;
        this.access = access;
        this.stations = stations;
        this.eventVisibility = eventVisibility;
        this.groupGuards = groupGuards;
    }

    /**
     * The budget an appointment spends, as the caller sees it: its own, else its group's of the same financial year.
     *
     * @param session the caller, who sees the appointment
     * @param event   the appointment, of the caller's station
     * @return the budget
     */
    public EventBudget ofEvent(StationSession session, EventBudgetLink event) {
        eventVisibility.requireVisibleEvent(session, event.id());
        Integer own = event.budgetId();
        if (own != null) return viewOf(session, own, false);
        Integer group = event.groupBudgetId();
        boolean groupFits = group != null
                && budgets.findBudget(group)
                        .map(budget -> budget.year() == yearOf(event))
                        .orElse(false);
        return viewOf(session, groupFits ? group : null, groupFits);
    }

    /**
     * The budget an event group spends, as the caller sees it.
     *
     * @param session the caller, who may open the group
     * @param group   the event group, of the caller's station
     * @return the budget
     */
    public EventBudget ofGroup(StationSession session, EventBudgetLink group) {
        groupGuards.requireOpen(session, group.id());
        return viewOf(session, group.budgetId(), false);
    }

    /**
     * The budgets the caller may choose for an appointment or event group: those of its financial year they own or
     * read.
     *
     * @param session the caller, who edits appointments
     * @param owner   the appointment or event group, of the caller's station
     * @return the budgets, by name
     */
    public List<EventBudgetChoice> choicesFor(StationSession session, EventBudgetLink owner) {
        requireChooses(session);
        return choicesIn(session, yearOf(owner));
    }

    /**
     * Chooses the budget an appointment spends, or removes it.
     *
     * @param session  the caller, who edits appointments
     * @param event    the appointment, of the caller's station
     * @param budgetId the budget, of the appointment's financial year and owned or read by the caller; null for none
     * @return the budget as the caller sees it now
     */
    public EventBudget chooseForEvent(StationSession session, EventBudgetLink event, @Nullable Integer budgetId) {
        requireChooses(session);
        choose(session, event, budgetId, chosen -> links.setForEvent(event.id(), chosen));
        log.info("Appointment {} at station {} spends budget {}", event.id(), session.stationId(), budgetId);
        return ofEvent(session, event.withBudget(budgetId));
    }

    /**
     * Chooses the budget an event group spends, or removes it.
     *
     * @param session  the caller, who edits appointments
     * @param group    the event group, of the caller's station
     * @param budgetId the budget, of the group's financial year and owned or read by the caller; null for none
     * @return the budget as the caller sees it now
     */
    public EventBudget chooseForGroup(StationSession session, EventBudgetLink group, @Nullable Integer budgetId) {
        requireChooses(session);
        choose(session, group, budgetId, chosen -> links.setForGroup(group.id(), chosen));
        log.info("Event group {} at station {} spends budget {}", group.id(), session.stationId(), budgetId);
        return ofGroup(session, group.withBudget(budgetId));
    }

    /**
     * The budgets the caller may order a procurement against: those they own, with the parts below them, or any budget
     * for a finance manager, of the financial year running today and of later years. Reading a budget is not enough,
     * since what is ordered against a budget is its owners' to answer for.
     *
     * @param session the caller, who manages procurements
     * @return the budgets, by name
     */
    public List<EventBudgetChoice> procurementChoices(StationSession session) {
        int running = runningYear(session.stationId());
        var actor = access.actorOf(session);
        var owned = budgets.ownedIds(actor);
        var choosable = budgets.budgets(actor, null).stream()
                .filter(view -> owned.contains(view.budget().id()))
                .filter(view -> view.budget().year() >= running)
                .toList();
        return choicesAmong(session, choosable);
    }

    /**
     * A budget the caller may order a procurement against, as {@link #procurementChoices} offers it. Any other budget,
     * one they only read, one they do not see, or one of a year already over, is refused as not being there.
     *
     * @param session  the caller
     * @param budgetId the budget
     * @return the budget
     */
    public FinanceBudget requireProcurementChoice(StationSession session, int budgetId) {
        var actor = access.actorOf(session);
        if (!budgets.ownedIds(actor).contains(budgetId)) throw FinanceRefusal.BUDGET_NOT_HERE.raise();
        return budgets.findBudget(budgetId)
                .filter(budget -> budget.stationId() == session.stationId())
                .filter(budget -> budget.year() >= runningYear(session.stationId()))
                .orElseThrow(FinanceRefusal.BUDGET_NOT_HERE::raise);
    }

    private int runningYear(int stationId) {
        return categories
                .settings(stationId)
                .yearOf(StationFormat.today(stations.findById(stationId).orElse(null)))
                .year();
    }

    /**
     * What the budgets the caller owns or reads are called, for showing the budget a procurement is ordered against.
     *
     * @param session the caller
     * @return the labels by budget id
     */
    public Map<Integer, BudgetLabel> readableLabels(StationSession session) {
        var names = new HashMap<Integer, String>();
        categories.findByStation(session.stationId()).forEach(category -> names.put(category.id(), category.name()));
        var labels = new HashMap<Integer, BudgetLabel>();
        budgets.readable(access.actorOf(session))
                .forEach(budget -> labels.put(
                        budget.id(),
                        new BudgetLabel(
                                budget.id(),
                                budget.name(),
                                Objects.requireNonNullElse(names.get(budget.categoryId()), ""),
                                budget.year())));
        return labels;
    }

    /**
     * The budgets an actor reads, for narrowing what a reimbursement shows of its appointment's budget.
     *
     * @param actor who reads
     * @return the ids of the budgets they own or read
     */
    public Set<Integer> readableBudgetIds(FinanceActor actor) {
        return budgets.readable(actor).stream().map(FinanceBudget::id).collect(Collectors.toSet());
    }

    /**
     * The appointments the caller may name on a reimbursement: those of their station they see and that are not called
     * off, whose name holds a text, the latest first.
     *
     * @param session the caller
     * @param text    the text to look for, null or empty for any
     * @return at most twenty appointments
     */
    public List<ReimbursementEvent> eventsForReimbursement(StationSession session, @Nullable String text) {
        String searched = Texts.strip(text);
        var visible = eventVisibility.visibleEventIds(session);
        var found = new ArrayList<ReimbursementEvent>();
        for (int page = 0; page < EVENT_SEARCH_PAGES && found.size() < EVENT_SEARCH_LIMIT; page++) {
            var named = links.named(session.stationId(), searched, EVENT_SEARCH_PAGE, page * EVENT_SEARCH_PAGE);
            named.stream()
                    .filter(event ->
                            visible.map(ids -> ids.contains(event.id())).orElse(true))
                    .forEach(found::add);
            if (named.size() < EVENT_SEARCH_PAGE) break;
        }
        return found.stream().limit(EVENT_SEARCH_LIMIT).toList();
    }

    /**
     * Refuses an appointment the caller may not name on a reimbursement: one of another station or one they do not
     * see.
     *
     * @param session the caller
     * @param eventId the appointment, or null for none
     */
    public void requireNameable(StationSession session, @Nullable Integer eventId) {
        if (eventId != null) eventVisibility.requireVisibleEvent(session, eventId);
    }

    private void choose(
            StationSession session, EventBudgetLink link, @Nullable Integer budgetId, Consumer<Integer> store) {
        if (budgetId == null) {
            store.accept(null);
            return;
        }
        var budget = budgets.readable(access.actorOf(session)).stream()
                .filter(readable -> readable.id() == budgetId)
                .findFirst()
                .orElseThrow(FinanceRefusal.BUDGET_NOT_HERE::raise);
        if (budget.year() != yearOf(link)) throw FinanceRefusal.BUDGET_NOT_OF_EVENT_YEAR.raise();
        store.accept(budget.id());
    }

    private EventBudget viewOf(StationSession session, @Nullable Integer budgetId, boolean fromGroup) {
        boolean mayChoose = mayChoose(session);
        if (budgetId == null) return new EventBudget(null, null, false, false, false, mayChoose);
        var year = budgets.findBudget(budgetId).map(FinanceBudget::year).orElse(null);
        var readable = year == null ? List.<BudgetView>of() : budgets.budgets(access.actorOf(session), year);
        var view = readable.stream()
                .filter(each -> each.budget().id() == budgetId)
                .findFirst()
                .orElse(null);
        if (view == null) return new EventBudget(null, null, mayChoose, mayChoose && fromGroup, false, mayChoose);
        String categoryName = categories
                .findById(view.budget().categoryId())
                .map(FinanceCategory::name)
                .orElse("");
        var lines = new BudgetLines(budgetRepository.findByStation(session.stationId()));
        return new EventBudget(
                view, categoryName, true, fromGroup, lines.sharesCategory(view.budget(), readable), mayChoose);
    }

    private List<EventBudgetChoice> choicesIn(StationSession session, int year) {
        return choicesAmong(session, budgets.budgets(access.actorOf(session), year));
    }

    private List<EventBudgetChoice> choicesAmong(StationSession session, List<BudgetView> readable) {
        var lines = new BudgetLines(budgetRepository.findByStation(session.stationId()));
        var names = new HashMap<Integer, String>();
        categories.findByStation(session.stationId()).forEach(category -> names.put(category.id(), category.name()));
        return readable.stream()
                .map(view -> choiceOf(view, names, lines.sharesCategory(view.budget(), readable)))
                .sorted(Comparator.comparing(FinanceEventBudgetService::labelOf, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static EventBudgetChoice choiceOf(BudgetView view, Map<Integer, String> names, boolean shares) {
        var budget = view.budget();
        return new EventBudgetChoice(
                budget.id(),
                budget.name(),
                Objects.requireNonNullElse(names.get(budget.categoryId()), ""),
                view.accountName(),
                shares);
    }

    private int yearOf(EventBudgetLink link) {
        var station = stations.findById(link.stationId()).orElse(null);
        var startsAt = link.startsAt();
        LocalDate day = startsAt == null
                ? StationFormat.today(station)
                : startsAt.atZone(StationFormat.timezoneOf(station)).toLocalDate();
        return categories.settings(link.stationId()).yearOf(day).year();
    }

    private void requireChooses(StationSession session) {
        if (!mayChoose(session)) throw FinanceRefusal.EVENT_BUDGET_NOT_YOURS.raise();
    }

    private static boolean mayChoose(StationSession session) {
        return session.hasPermission(StationPermission.EVENT_EDIT);
    }

    /** How a choice is named in the list: its own name, else its category's. */
    private static String labelOf(EventBudgetChoice choice) {
        return choice.name().isBlank() ? choice.categoryName() : choice.name();
    }

    /** A station's budgets by the line from each up to the budget it is a part of. */
    private static final class BudgetLines {
        private final Map<Integer, FinanceBudget> byId = new HashMap<>();

        private BudgetLines(List<FinanceBudget> all) {
            all.forEach(budget -> byId.put(budget.id(), budget));
        }

        /**
         * Whether a budget the reader reads counts on the same money as this one: the same year and category, an
         * account and fund that overlap, and no budget above or below the other, where splitting is meant to share.
         */
        private boolean sharesCategory(FinanceBudget budget, List<BudgetView> readable) {
            return readable.stream()
                    .map(BudgetView::budget)
                    .anyMatch(other -> other.id() != budget.id()
                            && other.year() == budget.year()
                            && other.categoryId() == budget.categoryId()
                            && overlaps(other.accountId(), budget.accountId())
                            && overlaps(other.fundId(), budget.fundId())
                            && !inLine(budget, other)
                            && !inLine(other, budget));
        }

        private static boolean overlaps(@Nullable Integer one, @Nullable Integer other) {
            return one == null || other == null || one.equals(other);
        }

        /** Whether the second budget is the first or one above it. */
        private boolean inLine(FinanceBudget budget, FinanceBudget above) {
            FinanceBudget current = budget;
            for (int depth = 0; current != null && depth <= byId.size(); depth++) {
                if (current.id() == above.id()) return true;
                Integer parentId = current.parentId();
                current = parentId == null ? null : byId.get(parentId);
            }
            return false;
        }
    }
}
