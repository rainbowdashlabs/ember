/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FederationGroupHostChanged;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Notifies whoever manages a station's federation that another station hosts a group of the station now. */
@Singleton
public class FederationGroupHostChangedHandler implements DomainEventHandler<FederationGroupHostChanged> {
    private final Notifier notifier;

    @Inject
    public FederationGroupHostChangedHandler(Notifier notifier) {
        this.notifier = notifier;
    }

    @Override
    public Class<FederationGroupHostChanged> eventType() {
        return FederationGroupHostChanged.class;
    }

    @Override
    public void handle(FederationGroupHostChanged event) {
        notifier.notify(
                StationAudience.holders(event.stationId(), StationPermission.STATION_FEDERATION),
                NotificationType.FEDERATION_GROUP_HOST_CHANGED,
                NotificationData.of(
                        new NotificationParams.FederationGroupHostChanged(event.groupName(), event.hostStationName()),
                        NotificationLinks.federationGroup(event.groupUid())),
                Delivery.EVERY_TIME);
    }
}
