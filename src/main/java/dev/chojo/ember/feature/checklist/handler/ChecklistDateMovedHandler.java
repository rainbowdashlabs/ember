/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.checklist.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.EventDateMoved;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Moves the checklists that follow a one-off appointment along with it to its new day, so they keep following its
 * sign-ups and their columns stay tied to the fees, which move along as well.
 *
 * <p>The checklists are reached through a provider, since the event bus calling this handler is built before them.
 */
@Singleton
public class ChecklistDateMovedHandler implements DomainEventHandler<EventDateMoved> {
    private final Provider<ChecklistService> checklists;

    @Inject
    public ChecklistDateMovedHandler(Provider<ChecklistService> checklists) {
        this.checklists = checklists;
    }

    @Override
    public Class<EventDateMoved> eventType() {
        return EventDateMoved.class;
    }

    @Override
    public void handle(EventDateMoved event) {
        Transactions.afterCommit(() -> checklists.get().moveDate(event.eventId(), event.from(), event.to()));
    }
}
