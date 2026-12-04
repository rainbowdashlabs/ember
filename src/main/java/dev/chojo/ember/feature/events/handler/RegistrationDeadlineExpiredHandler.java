/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.RegistrationDeadlineExpired;
import dev.chojo.ember.feature.events.service.EventRunners;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Notifies the event managers that sign-up for an appointment, one date of a series or an event group
 * closed with answers still waiting for them.
 */
@Singleton
public class RegistrationDeadlineExpiredHandler implements DomainEventHandler<RegistrationDeadlineExpired> {
    private final Notifier notifier;
    private final EventRunners runners;

    @Inject
    public RegistrationDeadlineExpiredHandler(Notifier notifier, EventRunners runners) {
        this.notifier = notifier;
        this.runners = runners;
    }

    @Override
    public Class<RegistrationDeadlineExpired> eventType() {
        return RegistrationDeadlineExpired.class;
    }

    @Override
    public void handle(RegistrationDeadlineExpired event) {
        var data = NotificationData.of(
                new NotificationParams.RegistrationDeadlineExpired(event.name(), event.pendingCount(), event.date()),
                event.link());
        notifier.notify(runnersOf(event), NotificationType.REGISTRATION_DEADLINE_EXPIRED, data, Delivery.EVERY_TIME);
    }

    /** Whoever runs every event, with the managers of the category of the appointment or event group that closed. */
    private StationAudience runnersOf(RegistrationDeadlineExpired event) {
        Integer eventId = event.eventId();
        if (eventId != null) return runners.ofEvent(event.stationId(), eventId);
        Integer eventGroupId = event.eventGroupId();
        if (eventGroupId != null) return runners.ofEventGroup(event.stationId(), eventGroupId);
        return StationAudience.holders(event.stationId(), StationPermission.EVENT_MANAGER);
    }
}
