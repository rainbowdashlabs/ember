/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A new answer to a read-only profile field, suggested by the member or their guardian, which only reaches
 * the answer once somebody who writes that field approves it.
 *
 * @param id          the suggestion
 * @param fieldId     the station profile field
 * @param memberId    the member whose answer is to change
 * @param value       the suggested answer, as the profile form sends one
 * @param note        what the suggester wrote for the people deciding, or null
 * @param suggestedBy the member who suggested it, null once that member is gone
 * @param suggestedAt when it was suggested
 * @param decidedBy   the member who decided, null while open and for a withdrawal
 * @param decidedAt   when it was decided, null while open
 * @param outcome     how it ended, null while open
 * @param reason      why it was denied, where somebody said
 */
public record FieldSuggestion(
        int id,
        int fieldId,
        int memberId,
        String value,
        @Nullable String note,
        @Nullable Integer suggestedBy,
        Instant suggestedAt,
        @Nullable Integer decidedBy,
        @Nullable Instant decidedAt,
        @Nullable FieldSuggestionOutcome outcome,
        @Nullable String reason) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "id, field_id, member_id, value, note, suggested_by, suggested_at,"
            + " decided_by, decided_at, outcome, reason";

    public static RowMapping<FieldSuggestion> map() {
        return row -> new FieldSuggestion(
                row.getInt("id"),
                row.getInt("field_id"),
                row.getInt("member_id"),
                row.getString("value"),
                row.getString("note"),
                row.getObject("suggested_by", Integer.class),
                row.get("suggested_at", INSTANT_TIMESTAMP),
                row.getObject("decided_by", Integer.class),
                row.get("decided_at", INSTANT_TIMESTAMP),
                row.getString("outcome") == null ? null : row.getEnum("outcome", FieldSuggestionOutcome.class),
                row.getString("reason"));
    }
}
