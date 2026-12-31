/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.feature.events.entity.EventGroupPartSummary;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Narrows appointments to those meant for a chosen audience, by who may sign up for them.
 *
 * <p>The two audiences are compared entry by entry and not by the people behind them: an appointment
 * matches where its own audience names at least one of the chosen member types, groups or tags. A drill of
 * one group is therefore never found by another, even where somebody is in both, while an appointment
 * naming both groups is found by either.
 *
 * <p>An appointment of an event group is measured by the audiences of its event group, which decides who
 * signs up.
 */
@Singleton
public class EventAudienceFilter {
    private final RestrictionService restrictions;
    private final EventGroupRepository eventGroups;

    @Inject
    public EventAudienceFilter(RestrictionService restrictions, EventGroupRepository eventGroups) {
        this.restrictions = restrictions;
        this.eventGroups = eventGroups;
    }

    /**
     * @param stationId the station of the appointments
     * @param events    the appointments
     * @param chosen    the audience they are to be meant for; one naming nobody keeps them all
     * @param openToAll whether appointments for everybody are kept as well: those everybody may see and
     *                  sign up for
     * @return the appointments kept, in their order
     */
    public List<StationEvent> meantFor(
            int stationId, List<StationEvent> events, RestrictionAudience chosen, boolean openToAll) {
        if (chosen.namesNobody()) return events;
        var register = audiences(stationId, RestrictionType.EVENT, RestrictionType.EVENT_GROUP);
        var view = audiences(stationId, RestrictionType.EVENT_VIEW, RestrictionType.EVENT_GROUP_VIEW);
        var parts = eventGroups.findPartSummaries(stationId);
        return events.stream()
                .filter(event -> {
                    var part = parts.get(event.id());
                    var mayRegister = register.of(event, part);
                    if (mayRegister != null) return mayRegister.sharesEntryWith(chosen);
                    return openToAll && view.of(event, part) == null;
                })
                .toList();
    }

    private Audiences audiences(int stationId, RestrictionType ofEvents, RestrictionType ofEventGroups) {
        return new Audiences(
                restrictions.audiencesAt(ofEvents, stationId), restrictions.audiencesAt(ofEventGroups, stationId));
    }

    /** One kind of audience, by appointment and by event group; one without restrictions is missing. */
    private record Audiences(Map<Integer, RestrictionAudience> events, Map<Integer, RestrictionAudience> eventGroups) {
        private @Nullable RestrictionAudience of(StationEvent event, @Nullable EventGroupPartSummary part) {
            return part == null ? events.get(event.id()) : eventGroups.get(part.eventGroupId());
        }
    }
}
