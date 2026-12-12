/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * One member group looking after one profile field of its station.
 *
 * <p>Whoever is in the group reads the field's answers of every member the field is asked of, and with
 * {@link FieldCareAccess#EDIT} writes them, without reading anything else of those profiles.
 *
 * @param fieldId the field looked after
 * @param groupId the group looking after it
 * @param access  how far the group reaches
 */
public record FieldCare(int fieldId, int groupId, FieldCareAccess access) {

    /**
     * Creates a row mapping for database result set conversion.
     */
    public static RowMapping<FieldCare> map() {
        return row -> new FieldCare(
                row.getInt("field_id"), row.getInt("group_id"), row.getEnum("access", FieldCareAccess.class));
    }
}
