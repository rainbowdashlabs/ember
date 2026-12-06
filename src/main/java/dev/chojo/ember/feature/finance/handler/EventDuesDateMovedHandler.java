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
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Moves the payment requests of a one-off appointment along with it to its new day.
 *
 * <p>The dues are reached through a provider, since the event bus calling this handler is built before them.
 */
@Singleton
public class EventDuesDateMovedHandler implements DomainEventHandler<EventDateMoved> {
    private final Provider<EventDuesService> eventDues;

    @Inject
    public EventDuesDateMovedHandler(Provider<EventDuesService> eventDues) {
        this.eventDues = eventDues;
    }

    @Override
    public Class<EventDateMoved> eventType() {
        return EventDateMoved.class;
    }

    @Override
    public void handle(EventDateMoved event) {
        Transactions.afterCommit(() -> eventDues.get().moveDate(event.eventId(), event.from(), event.to()));
    }
}
