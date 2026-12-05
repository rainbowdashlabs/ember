/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.EventDateMoved;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Moves the payment requests of a one-off appointment along with it to its new day.
 */
@Singleton
public class EventDuesDateMovedHandler implements DomainEventHandler<EventDateMoved> {
    private final EventDuesService eventDues;

    @Inject
    public EventDuesDateMovedHandler(EventDuesService eventDues) {
        this.eventDues = eventDues;
    }

    @Override
    public Class<EventDateMoved> eventType() {
        return EventDateMoved.class;
    }

    @Override
    public void handle(EventDateMoved event) {
        Transactions.afterCommit(() -> eventDues.moveDate(event.eventId(), event.from(), event.to()));
    }
}
