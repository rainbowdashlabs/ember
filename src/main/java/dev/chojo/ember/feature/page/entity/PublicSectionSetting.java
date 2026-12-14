/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * What a station set for one of its built-in public pages.
 *
 * @param section      the built-in page
 * @param title        its own name, null for the default
 * @param sortOrder    its place among the top-level pages, null while it was never moved
 * @param restoreValue the value its switch goes back to when it is shown again, null for the plain default
 */
public record PublicSectionSetting(
        PublicSection section,
        @Nullable String title,
        @Nullable Integer sortOrder,
        @Nullable String restoreValue) {

    public static final String COLUMNS = "section, title, sort_order, restore_value";

    /**
     * Nothing set: the default name, never moved.
     */
    public static PublicSectionSetting unset(PublicSection section) {
        return new PublicSectionSetting(section, null, null, null);
    }

    /**
     * The place this section stands in the order of the top-level pages.
     */
    public int effectiveSortOrder() {
        return sortOrder != null ? sortOrder : section.defaultSortOrder();
    }

    public static RowMapping<PublicSectionSetting> map() {
        return row -> new PublicSectionSetting(
                row.getEnum("section", PublicSection.class),
                row.getString("title"),
                row.getObject("sort_order") != null ? row.getInt("sort_order") : null,
                row.getString("restore_value"));
    }
}
