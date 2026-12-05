/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.EventSignUpsChanged;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Brings the payment requests of an appointment in line once places a question gave or took back, or places on
 * dates the appointment left, are stored.
 */
@Singleton
public class EventDuesSignUpsHandler implements DomainEventHandler<EventSignUpsChanged> {
    private final EventDuesService eventDues;

    @Inject
    public EventDuesSignUpsHandler(EventDuesService eventDues) {
        this.eventDues = eventDues;
    }

    @Override
    public Class<EventSignUpsChanged> eventType() {
        return EventSignUpsChanged.class;
    }

    @Override
    public void handle(EventSignUpsChanged event) {
        Transactions.afterCommit(() -> event.signUps()
                .forEach(signUp ->
                        eventDues.follow(event.stationId(), event.eventId(), signUp.memberId(), signUp.date())));
    }
}
