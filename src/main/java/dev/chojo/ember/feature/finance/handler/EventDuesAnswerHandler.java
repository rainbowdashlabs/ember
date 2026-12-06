/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.EventAnswerRecorded;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Brings the payment requests of an appointment in line once a member's answer to one of its dates is stored: a
 * sign-up, a decision, a move up from the waiting list, a withdrawal, a place in an event group.
 *
 * <p>The dues are reached through a provider: the event bus that calls this handler is built early, by services the
 * dues themselves depend on through the names of payees, so they are looked up only when an answer arrives.
 */
@Singleton
public class EventDuesAnswerHandler implements DomainEventHandler<EventAnswerRecorded> {
    private final Provider<EventDuesService> eventDues;

    @Inject
    public EventDuesAnswerHandler(Provider<EventDuesService> eventDues) {
        this.eventDues = eventDues;
    }

    @Override
    public Class<EventAnswerRecorded> eventType() {
        return EventAnswerRecorded.class;
    }

    @Override
    public void handle(EventAnswerRecorded event) {
        Transactions.afterCommit(
                () -> eventDues.get().follow(event.stationId(), event.eventId(), event.memberId(), event.eventDate()));
    }
}
