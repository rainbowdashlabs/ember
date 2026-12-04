/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * What a member may run among the events of their station: every event where they hold the station-wide
 * right, otherwise the events of the categories they manage. Read once per request and asked per event.
 *
 * @param editsEvery       whether the member edits every event
 * @param handlesEverySignUp whether the member handles the sign-ups of every event
 * @param categoryIds      the categories the member manages
 */
public record EventReach(boolean editsEvery, boolean handlesEverySignUp, Set<Integer> categoryIds) {

    public EventReach {
        categoryIds = Set.copyOf(categoryIds);
    }

    /**
     * Whether the member manages an event or event group filed under a category.
     *
     * @param categoryId the category as it takes effect, or null for none
     * @return whether the member edits every event or manages that category
     */
    public boolean mayManage(@Nullable Integer categoryId) {
        return editsEvery || manages(categoryId);
    }

    /**
     * Whether the member handles the sign-ups of an event or event group filed under a category.
     *
     * @param categoryId the category as it takes effect, or null for none
     * @return whether the member handles every sign-up or manages that category
     */
    public boolean mayHandleSignUps(@Nullable Integer categoryId) {
        return handlesEverySignUp || manages(categoryId);
    }

    /**
     * Whether the member may file an event or event group under a category. Somebody who edits every event
     * files under any category of the station or none; a category manager only under one they manage.
     *
     * @param categoryId the category, or null for none
     * @return whether the filing is the member's to make
     */
    public boolean mayFile(@Nullable Integer categoryId) {
        return mayManage(categoryId);
    }

    /**
     * Whether the member creates events at all.
     *
     * @return whether the member edits every event or manages at least one category
     */
    public boolean createsEvents() {
        return editsEvery || !categoryIds.isEmpty();
    }

    private boolean manages(@Nullable Integer categoryId) {
        return categoryId != null && categoryIds.contains(categoryId);
    }
}
