/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import org.jspecify.annotations.Nullable;

/**
 * Somebody approved or denied a suggested answer to a read-only profile field. The member and whoever suggested it
 * learn how it ended.
 *
 * @param stationId   the member's station
 * @param memberId    the member whose answer it is
 * @param fieldId     the station field
 * @param suggestedBy the member who suggested it, or null once they are gone
 * @param approved    whether the answer took the suggested value
 * @param reason      why it was denied, where the decider said
 */
public record FieldSuggestionDecided(
        int stationId,
        int memberId,
        int fieldId,
        @Nullable Integer suggestedBy,
        boolean approved,
        @Nullable String reason)
        implements DomainEvent {}
