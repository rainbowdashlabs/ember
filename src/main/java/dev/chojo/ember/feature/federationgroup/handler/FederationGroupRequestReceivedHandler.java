/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FederationGroupRequestReceived;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Notifies whoever manages a station's federation that a station asked to join a group it manages. */
@Singleton
public class FederationGroupRequestReceivedHandler implements DomainEventHandler<FederationGroupRequestReceived> {
    private final Notifier notifier;

    @Inject
    public FederationGroupRequestReceivedHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<FederationGroupRequestReceived> eventType() {
        return FederationGroupRequestReceived.class;
    }

    @Override
    public void handle(FederationGroupRequestReceived event) {
        notifier.notify(
                StationAudience.holders(event.stationId(), StationPermission.STATION_FEDERATION),
                NotificationType.FEDERATION_GROUP_REQUEST_RECEIVED,
                NotificationData.of(
                        new NotificationParams.FederationGroupRequestReceived(
                                event.groupName(), event.requestingStationName()),
                        NotificationLinks.federationGroup(event.groupUid())),
                Delivery.EVERY_TIME);
    }
}
