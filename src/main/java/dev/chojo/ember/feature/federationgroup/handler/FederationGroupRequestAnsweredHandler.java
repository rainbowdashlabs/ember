/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FederationGroupRequestAnswered;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Notifies whoever manages a station's federation how the group it asked to join answered. */
@Singleton
public class FederationGroupRequestAnsweredHandler implements DomainEventHandler<FederationGroupRequestAnswered> {
    private final Notifier notifier;

    @Inject
    public FederationGroupRequestAnsweredHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<FederationGroupRequestAnswered> eventType() {
        return FederationGroupRequestAnswered.class;
    }

    @Override
    public void handle(FederationGroupRequestAnswered event) {
        notifier.notify(
                StationAudience.holders(event.stationId(), StationPermission.STATION_FEDERATION),
                event.accepted()
                        ? NotificationType.FEDERATION_GROUP_REQUEST_ACCEPTED
                        : NotificationType.FEDERATION_GROUP_REQUEST_DECLINED,
                NotificationData.of(
                        new NotificationParams.FederationGroupNotice(event.groupName()),
                        event.accepted()
                                ? NotificationLinks.federationGroup(event.groupUid())
                                : NotificationLinks.federationGroups()),
                Delivery.EVERY_TIME);
    }
}
