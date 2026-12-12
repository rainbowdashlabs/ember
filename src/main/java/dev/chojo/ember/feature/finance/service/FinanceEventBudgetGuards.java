/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.finance.entity.EventBudgetLink;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Loads the appointment or event group whose budget is asked for, and refuses one of another station as not being
 * there, so its id shows nothing about whether it exists.
 */
@Singleton
public class FinanceEventBudgetGuards {
    private final FinanceEventBudgetRepository links;

    @Inject
    public FinanceEventBudgetGuards(FinanceEventBudgetRepository links) {
        this.links = links;
    }

    /**
     * The budget an appointment of the caller's station names, its group's, and when it starts.
     *
     * @param session the caller
     * @param eventId the appointment
     * @return the link
     */
    public EventBudgetLink requireEvent(StationSession session, int eventId) {
        return links.ofEvent(eventId)
                .filter(link -> link.stationId() == session.stationId())
                .orElseThrow(EventRefusal.EVENT_NOT_HERE::raise);
    }

    /**
     * The budget an event group of the caller's station names, and when its first part starts.
     *
     * @param session the caller
     * @param groupId the event group
     * @return the link
     */
    public EventBudgetLink requireGroup(StationSession session, int groupId) {
        return links.ofGroup(groupId)
                .filter(link -> link.stationId() == session.stationId())
                .orElseThrow(EventRefusal.EVENT_GROUP_NOT_HERE::raise);
    }
}
