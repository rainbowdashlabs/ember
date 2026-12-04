/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.events.entity.EventGroup;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Who hears about one appointment or event group as the people running it: whoever runs every event of
 * the station, and the managers of the category it is filed under. The audience is one set, so a member
 * who is both is notified once.
 *
 * <p>An appointment or event group that is gone, or of another station, reaches whoever runs every event
 * only.
 */
@Singleton
public class EventRunners {
    private final EventRepository events;
    private final EventGroupRepository eventGroups;
    private final EventAuthority authority;

    @Inject
    public EventRunners(EventRepository events, EventGroupRepository eventGroups, EventAuthority authority) {
        this.events = events;
        this.eventGroups = eventGroups;
        this.authority = authority;
    }

    /**
     * @param event the appointment
     * @return whoever runs every event of its station and the managers of its category as it takes effect
     */
    public StationAudience ofEvent(StationEvent event) {
        return stationWide(event.stationId()).and(authority.managersOf(event));
    }

    /**
     * @param stationId the station the notice is sent in
     * @param eventId   the appointment
     * @return as {@link #ofEvent(StationEvent)}, or whoever runs every event where the appointment is not
     *         one of the station's
     */
    public StationAudience ofEvent(int stationId, int eventId) {
        return events.findById(eventId)
                .filter(event -> event.stationId() == stationId)
                .map(this::ofEvent)
                .orElseGet(() -> stationWide(stationId));
    }

    /**
     * @param eventGroup the event group
     * @return whoever runs every event of its station and the managers of its category
     */
    public StationAudience ofEventGroup(EventGroup eventGroup) {
        return stationWide(eventGroup.stationId()).and(authority.managersOfGroup(eventGroup));
    }

    /**
     * @param stationId    the station the notice is sent in
     * @param eventGroupId the event group
     * @return as {@link #ofEventGroup(EventGroup)}, or whoever runs every event where the event group is not
     *         one of the station's
     */
    public StationAudience ofEventGroup(int stationId, int eventGroupId) {
        return eventGroups
                .findById(eventGroupId)
                .filter(eventGroup -> eventGroup.stationId() == stationId)
                .map(this::ofEventGroup)
                .orElseGet(() -> stationWide(stationId));
    }

    private static StationAudience stationWide(int stationId) {
        return StationAudience.holders(stationId, StationPermission.EVENT_MANAGER);
    }
}
