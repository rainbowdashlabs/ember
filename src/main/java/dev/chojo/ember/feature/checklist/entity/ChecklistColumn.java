/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.checklist.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * One ordered yes/no question on a checklist.
 *
 * @param id          the column identifier
 * @param checklistId the owning checklist
 * @param position    display position (unique within a checklist)
 * @param label       the short column label
 * @param description optional long-form description shown on hover or in editors
 * @param duesPlanId  the dues plan whose payments tick the column, or null for a column ticked by hand
 * @param feeTieCleared whether the column lost its tie to a dues plan as the checklist moved to another date
 */
public record ChecklistColumn(
        int id,
        int checklistId,
        int position,
        String label,
        String description,
        @Nullable Integer duesPlanId,
        boolean feeTieCleared) {

    public static RowMapping<ChecklistColumn> map() {
        return row -> new ChecklistColumn(
                row.getInt("id"),
                row.getInt("checklist_id"),
                row.getInt("position"),
                row.getString("label"),
                row.getString("description"),
                row.getObject("dues_plan_id", Integer.class),
                row.getBoolean("fee_tie_cleared"));
    }

    /**
     * Whether the payments of a dues plan tick the column rather than a person.
     *
     * @return true for a column tied to a plan
     */
    public boolean tied() {
        return duesPlanId != null;
    }
}
