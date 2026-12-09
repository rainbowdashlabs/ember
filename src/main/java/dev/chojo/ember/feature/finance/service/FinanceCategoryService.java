/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.CategoryRules;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A station's finance categories and when its financial year starts.
 *
 * <p>Categories go one level deep: a top-level category may have categories below it, and those may
 * not have any of their own. A category with categories below it is never moved below another one, and
 * it is not removed while they are there. A category below another one stays there while parts of a
 * budget kept for the category above use it, so no part ends up outside its budget. Every change takes the
 * station's category lock first, so two changes at the same time cannot together build a second level or a second
 * category of one name.
 */
@Singleton
public class FinanceCategoryService {
    private final FinanceCategoryRepository categories;
    private final FinanceBudgetRepository budgets;
    private final FinanceBookingRepository bookings;
    private final FinanceInvoiceRepository invoices;
    private final FinanceDuesRepository dues;
    private final StationRepository stations;
    private final ProfileFieldRepository profileFields;
    private final FinanceChangeLog changes;

    @Inject
    public FinanceCategoryService(
            FinanceCategoryRepository categories,
            FinanceBudgetRepository budgets,
            FinanceBookingRepository bookings,
            FinanceInvoiceRepository invoices,
            FinanceDuesRepository dues,
            StationRepository stations,
            ProfileFieldRepository profileFields,
            FinanceChangeLog changes) {
        this.categories = categories;
        this.budgets = budgets;
        this.bookings = bookings;
        this.invoices = invoices;
        this.dues = dues;
        this.stations = stations;
        this.profileFields = profileFields;
        this.changes = changes;
    }

    /**
     * The financial year today falls in at a station, in the station's own time zone.
     *
     * @param stationId the station
     * @param settings  its settings
     * @return the current financial year
     */
    public FinancialYear currentYear(int stationId, FinanceSettings settings) {
        return settings.yearOf(StationFormat.today(stations.findById(stationId).orElse(null)));
    }

    /**
     * How a station keeps its finances.
     *
     * @param stationId the station
     * @return its settings, the defaults when it never changed them
     */
    public FinanceSettings settings(int stationId) {
        return categories.settings(stationId);
    }

    /**
     * Sets the month a station's financial year starts in and who sees its budgets. The month stays once
     * anything is booked, because bookings are numbered by their financial year.
     *
     * @param stationId        the station
     * @param yearStartMonth   the month, 1 for January
     * @param budgetVisibility who sees the budgets, unchanged when null
     * @return the stored settings
     */
    public FinanceSettings saveSettings(
            int stationId, int yearStartMonth, @Nullable BudgetVisibility budgetVisibility) {
        return saveSettings(stationId, yearStartMonth, budgetVisibility, null);
    }

    /**
     * Sets the month a station's financial year starts in, who sees its budgets and which profile fields a
     * member's postal address is read from. The month stays once anything is booked, because bookings are
     * numbered by their financial year.
     *
     * @param stationId        the station
     * @param yearStartMonth   the month, 1 for January
     * @param budgetVisibility who sees the budgets, unchanged when null
     * @param addressFieldIds  the station's profile fields holding the address, one line each in this order,
     *                         unchanged when null
     * @return the stored settings
     */
    public FinanceSettings saveSettings(
            int stationId,
            int yearStartMonth,
            @Nullable BudgetVisibility budgetVisibility,
            @Nullable List<Integer> addressFieldIds) {
        if (yearStartMonth < 1 || yearStartMonth > 12) throw FinanceRefusal.YEAR_START_MONTH_INVALID.raise();
        var current = settings(stationId);
        if (yearStartMonth != current.yearStartMonth() && bookings.stationHasBookings(stationId)) {
            throw FinanceRefusal.YEAR_START_LOCKED.raise();
        }
        var visibility = Objects.requireNonNullElse(budgetVisibility, current.budgetVisibility());
        var fields = addressFieldIds == null ? current.addressFieldIds() : addressFields(stationId, addressFieldIds);
        var settings = new FinanceSettings(yearStartMonth, visibility, fields);
        Transactions.run(() -> categories.saveSettings(stationId, settings));
        return settings;
    }

    /** Refuses a profile field for addresses that is not one of the station's text fields. */
    private List<Integer> addressFields(int stationId, List<Integer> fieldIds) {
        var distinct = fieldIds.stream().distinct().toList();
        for (int fieldId : distinct) {
            boolean ofStation = profileFields
                    .findById(fieldId)
                    .filter(field -> field.stationId() == stationId)
                    .filter(field -> field.fieldType() == FieldType.TEXT)
                    .isPresent();
            if (!ofStation) throw FinanceRefusal.ADDRESS_FIELD_NOT_HERE.raise();
        }
        return distinct;
    }

    /**
     * Every category of a station, parents before their children.
     *
     * @param stationId the station
     * @return the categories, archived ones included
     */
    public List<FinanceCategory> categories(int stationId) {
        return categories.findByStation(stationId);
    }

    /**
     * One category, for the route to check its station.
     *
     * @param id the category
     * @return the category, empty when there is none of that id
     */
    public Optional<FinanceCategory> findCategory(int id) {
        return categories.findById(id);
    }

    /**
     * Adds a category.
     *
     * @param stationId the station keeping it
     * @param draft     the values entered
     * @return the stored category
     */
    public FinanceCategory create(int stationId, CategoryDraft draft) {
        return Transactions.call(() -> {
            categories.lockStation(stationId);
            return categories.create(stationId, checked(stationId, null, draft));
        });
    }

    /**
     * Changes a category. Its direction keeps every side its budgets plan: a category budgets plan income on
     * keeps taking money in.
     *
     * @param category the category, already known to be at the caller's station
     * @param draft    the values entered
     * @param actor    who changes it
     * @return the stored category
     */
    public FinanceCategory update(FinanceCategory category, CategoryDraft draft, ChangeActor actor) {
        return Transactions.call(() -> {
            categories.lockStation(category.stationId());
            budgets.lockStation(category.stationId());
            var checked = checked(category.stationId(), category.id(), draft);
            if (checked.parentId() != null && categories.hasChildren(category.id())) {
                throw FinanceRefusal.CATEGORY_TOO_DEEP.raise();
            }
            Integer oldParent = category.parentId();
            if (oldParent != null
                    && !oldParent.equals(checked.parentId())
                    && budgets.partsHangOn(category.id(), oldParent)) {
                throw FinanceRefusal.CATEGORY_USED_BY_PARTS.raise();
            }
            boolean dropsSpending = checked.direction() == CategoryDirection.INCOME
                    && budgets.plansOn(category.id(), BudgetSide.Kind.SPENDING);
            boolean dropsIncome = checked.direction() == CategoryDirection.EXPENSE
                    && budgets.plansOn(category.id(), BudgetSide.Kind.INCOME);
            if (dropsSpending || dropsIncome) throw FinanceRefusal.CATEGORY_SIDE_USED_BY_BUDGETS.raise();
            var changed =
                    categories.update(category.id(), checked).orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
            changes.change(
                    actor,
                    ChangeEntry.of(
                            category.stationId(),
                            ChangeSubject.CATEGORY,
                            category.id(),
                            ChangeAction.CHANGED,
                            changed.name()),
                    categoryFields(category),
                    categoryFields(changed));
            return changed;
        });
    }

    private static Map<String, Object> categoryFields(FinanceCategory category) {
        return Map.of(
                "name", category.name(),
                "direction", category.direction().name(),
                "donation", category.donation(),
                "receiptKind", category.receiptKind().name());
    }

    /**
     * Archives a category or offers it again. A category a dues plan with open dues books on stays offered, since
     * archiving it would stop every payment on that plan.
     *
     * @param categoryId the category, already known to be at the caller's station
     * @param archived   whether it is archived from now on
     * @return the category
     */
    public FinanceCategory setArchived(int categoryId, boolean archived) {
        if (archived && dues.categoryHasOpenDues(categoryId)) throw FinanceRefusal.CATEGORY_USED_BY_DUES.raise();
        categories.setArchived(categoryId, archived);
        return categories.findById(categoryId).orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
    }

    /**
     * Removes a category with its budgets. One with categories below it, bookings, invoices or dues plans stays.
     *
     * @param category the category, already known to be at the caller's station
     */
    public void delete(FinanceCategory category) {
        Transactions.run(() -> {
            categories.lockStation(category.stationId());
            if (categories.hasChildren(category.id())) throw FinanceRefusal.CATEGORY_HAS_CHILDREN.raise();
            if (bookings.categoryUsed(category.id())) throw FinanceRefusal.CATEGORY_IN_USE.raise();
            if (invoices.categoryUsed(category.id())) throw FinanceRefusal.CATEGORY_USED_BY_INVOICES.raise();
            if (dues.categoryUsed(category.id())) throw FinanceRefusal.CATEGORY_USED_BY_DUES.raise();
            categories.delete(category.id(), category.stationId());
        });
    }

    private CategoryDraft checked(int stationId, @Nullable Integer selfId, CategoryDraft draft) {
        String name = Texts.strip(draft.name());
        if (name.isEmpty()) throw FinanceRefusal.CATEGORY_NAME_MISSING.raise();
        CategoryDirection direction = draft.direction();
        if (direction == null) throw FinanceRefusal.CATEGORY_DIRECTION_MISSING.raise();
        Integer parentId = draft.parentId();
        if (parentId != null) {
            var parent = categories
                    .findById(parentId)
                    .filter(found -> found.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.CATEGORY_PARENT_NOT_HERE::raise);
            if (parent.parentId() != null || parentId.equals(selfId)) {
                throw FinanceRefusal.CATEGORY_TOO_DEEP.raise();
            }
        }
        if (categories.nameTaken(stationId, parentId, name, selfId)) throw FinanceRefusal.CATEGORY_NAME_TAKEN.raise();
        if (draft.donation() && direction == CategoryDirection.EXPENSE) {
            throw FinanceRefusal.CATEGORY_DONATION_EXPENSE.raise();
        }
        var receiptKind = draft.donation()
                ? Objects.requireNonNullElse(draft.receiptKind(), ReceiptKind.DONATION)
                : ReceiptKind.DONATION;
        return new CategoryDraft(parentId, name, direction, draft.donation(), receiptKind);
    }

    /**
     * Refuses a category that cannot take money going a way: one of another station, one going the other way with the
     * caller's own refusal (a category taking both ways always fits), and an archived one unless it is the one kept.
     *
     * @param stationId      the station
     * @param categoryId     the category
     * @param wanted         the way the money goes
     * @param keepArchived   the category kept from before, which stays usable though archived, or null
     * @param wrongDirection the refusal for a category going the other way
     * @return the category
     */
    public FinanceCategory requireUsable(
            int stationId,
            int categoryId,
            CategoryDirection wanted,
            @Nullable Integer keepArchived,
            FinanceRefusal wrongDirection) {
        return requireUsable(categories, stationId, categoryId, wanted, keepArchived, wrongDirection);
    }

    /**
     * Refuses a category that cannot take money going a way, read through the categories a service reaches itself:
     * one of another station, one going the other way with the caller's own refusal (a category taking both ways
     * always fits), and an archived one unless it is the one kept.
     *
     * @param categories     the categories
     * @param stationId      the station
     * @param categoryId     the category
     * @param wanted         the way the money goes
     * @param keepArchived   the category kept from before, which stays usable though archived, or null
     * @param wrongDirection the refusal for a category going the other way
     * @return the category
     */
    public static FinanceCategory requireUsable(
            FinanceCategoryRepository categories,
            int stationId,
            int categoryId,
            CategoryDirection wanted,
            @Nullable Integer keepArchived,
            FinanceRefusal wrongDirection) {
        var category = requireOfStation(categories, stationId, categoryId);
        if (!CategoryRules.fits(category.direction(), wanted)) throw wrongDirection.raise();
        if (!CategoryRules.open(category.id(), category.archived(), keepArchived)) {
            throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
        }
        return category;
    }

    /**
     * Refuses a category of another station or none at all.
     *
     * @param categories the categories
     * @param stationId  the station
     * @param categoryId the category
     * @return the category
     */
    public static FinanceCategory requireOfStation(
            FinanceCategoryRepository categories, int stationId, int categoryId) {
        return categories
                .findById(categoryId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
    }
}
