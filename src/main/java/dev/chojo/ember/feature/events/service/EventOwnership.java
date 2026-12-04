/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.RouteSupport;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.StationEvent;

import java.util.Optional;

/**
 * The station-ownership guard shared by the event route classes and by everything else that hangs
 * off an event, such as its comments.
 */
public final class EventOwnership {

    private EventOwnership() {}

    /**
     * Loads an event and asserts it belongs to the caller's station. Answers 404 both when
     * the event is absent and when it is owned by another station, so an event id from one
     * station cannot be used to probe or act on another station's event.
     */
    public static StationEvent requireOwnedEvent(EventCrudService crudService, int eventId, StationSession session) {
        var event = crudService.findById(eventId).orElseThrow(EventRefusal.EVENT_NOT_HERE::raise);
        RouteSupport.requireSameStation(session.user(), event.stationId());
        return event;
    }

    /**
     * Finds an event of the given station, so an event of another station reads as missing. For a check
     * ahead of a service that refuses an event elsewhere or absent on its own.
     *
     * @param crudService the event lookup
     * @param stationId   the station
     * @param eventId     the event
     * @return the event, if it exists at that station
     */
    public static Optional<StationEvent> findAtStation(EventCrudService crudService, int stationId, int eventId) {
        return crudService.findById(eventId).filter(event -> event.stationId() == stationId);
    }
}
