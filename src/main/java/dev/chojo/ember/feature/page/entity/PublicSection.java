/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.entity;

/**
 * A page of a station's public site that Ember builds itself rather than one the station writes.
 *
 * <p>These sit in the station's page list beside its own pages. They cannot be edited, but they can be moved, given
 * a name of their own, and, except for the seal, shown or hidden. The order of the constants is where they stand
 * after the station's own pages as long as nobody has moved them.
 */
public enum PublicSection {
    BLOG,
    CALENDAR,
    KNOWLEDGE_BASE,
    RENTAL,
    WAITING_LIST,
    SEAL;

    /**
     * Where a section that was never moved stands: after every page a station could have.
     */
    private static final int AFTER_THE_PAGES = 1_000_000;

    /**
     * Whether the section can be hidden. The seal cannot: it is the place a reader checks a sealed document against.
     */
    public boolean hideable() {
        return this != SEAL;
    }

    /**
     * The place of a section nobody has moved.
     */
    public int defaultSortOrder() {
        return AFTER_THE_PAGES + ordinal();
    }
}
