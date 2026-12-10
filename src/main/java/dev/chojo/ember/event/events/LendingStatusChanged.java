/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import org.jspecify.annotations.Nullable;

public record LendingStatusChanged(
        int stationId,
        int targetStationId,
        int requestId,
        NotificationType type,
        String stationName,
        LendingStatus status,
        @Nullable String reason)
        implements DomainEvent {

    /** A step taken without a reason. */
    public LendingStatusChanged(
            int stationId,
            int targetStationId,
            int requestId,
            NotificationType type,
            String stationName,
            LendingStatus status) {
        this(stationId, targetStationId, requestId, type, stationName, status, null);
    }
}
