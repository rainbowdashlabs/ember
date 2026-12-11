/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.EventGroupRegistrationStatusChanged;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/** Keeps the fees of an event group in line with a member's group sign-up once its change is committed. */
@Singleton
public class EventGroupDuesHandler implements DomainEventHandler<EventGroupRegistrationStatusChanged> {
    private final Provider<EventDuesService> eventDues;

    @Inject
    public EventGroupDuesHandler(Provider<EventDuesService> eventDues) {
        this.eventDues = eventDues;
    }

    @Override
    public Class<EventGroupRegistrationStatusChanged> eventType() {
        return EventGroupRegistrationStatusChanged.class;
    }

    @Override
    public void handle(EventGroupRegistrationStatusChanged event) {
        Transactions.afterCommit(
                () -> eventDues.get().followGroup(event.stationId(), event.eventGroupId(), event.memberId()));
    }
}
