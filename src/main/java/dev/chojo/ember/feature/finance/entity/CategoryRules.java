/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/** Whether a category takes money going one way: one taking both ways always does, an archived one only as kept. */
public final class CategoryRules {
    private CategoryRules() {}

    /**
     * Whether a category takes money going a way.
     *
     * @param direction the category's direction
     * @param wanted    the way the money goes
     * @return true for the same way or a category taking both ways
     */
    public static boolean fits(CategoryDirection direction, CategoryDirection wanted) {
        return direction == CategoryDirection.BOTH || wanted == CategoryDirection.BOTH || direction == wanted;
    }

    /**
     * Whether an archived category may still be used: only where it is the one already kept.
     *
     * @param categoryId   the category
     * @param archived     whether it is archived
     * @param keepArchived the category kept from before, which stays usable though archived, or null
     * @return true unless it is archived and not the one kept
     */
    public static boolean open(int categoryId, boolean archived, @Nullable Integer keepArchived) {
        return !archived || Integer.valueOf(categoryId).equals(keepArchived);
    }

    /**
     * Whether a category may be used for money going a way.
     *
     * @param category     the category
     * @param wanted       the way the money goes
     * @param keepArchived the category kept from before, or null
     * @return true when it fits the way and is open
     */
    public static boolean usable(FinanceCategory category, CategoryDirection wanted, @Nullable Integer keepArchived) {
        return fits(category.direction(), wanted) && open(category.id(), category.archived(), keepArchived);
    }
}
