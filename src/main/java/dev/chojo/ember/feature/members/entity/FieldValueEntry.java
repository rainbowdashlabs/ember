/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import org.jspecify.annotations.Nullable;

/**
 * One answer to store.
 *
 * @param fieldId the field it answers
 * @param value   the answer as its JSON document, or null to clear it
 * @param origin  whose field it is
 */
public record FieldValueEntry(int fieldId, @Nullable String value, FieldOrigin origin) {

    /** An entry that names no origin is the station's own, which is what every caller but the profile is. */
    public FieldValueEntry(int fieldId, @Nullable String value) {
        this(fieldId, value, FieldOrigin.STATION);
    }
}
