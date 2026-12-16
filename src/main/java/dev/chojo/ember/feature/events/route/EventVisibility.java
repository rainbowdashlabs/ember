/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import static dev.chojo.ember.feature.events.service.EventOwnership.requireOwnedEvent;

/**
 * The guard in front of everything that reads an event, and whose view restrictions narrow the
 * appointments a reader is shown.
 *
 * <p>Owning the event is not enough to read it: an event can be hidden from most of its own
 * station, and its id is a counter anybody can step through. Whoever may write events is let
 * through whatever the event defines about who may see it, since an editor still has to open an
 * appointment they restricted to one group. The managers of an event's category are let through
 * the same way for the events of that category, in the lists as on a single event, since
 * {@link EventRestrictionService#canView} and the listings both read the category's managers. A
 * guardian sees what the members they look after see, the same as in the event list.
 */
@Singleton
public class EventVisibility {

    private final EventCrudService crudService;
    private final EventRestrictionService restrictionService;
    private final GuardianPolicy guardianPolicy;

    @Inject
    public EventVisibility(
            EventCrudService crudService, EventRestrictionService restrictionService, GuardianPolicy guardianPolicy) {
        this.crudService = crudService;
        this.restrictionService = restrictionService;
        this.guardianPolicy = guardianPolicy;
    }

    /**
     * The members whose view the listings are narrowed to: nobody for somebody who runs the
     * appointments, who sees them all, and otherwise the reader and everybody they look after.
     *
     * @param session        the reader
     * @param guardianPolicy who the reader looks after
     * @return those members, null where nothing narrows the listing
     */
    static @Nullable List<Integer> memberIdsSeenBy(StationSession session, GuardianPolicy guardianPolicy) {
        if (session.hasPermission(StationPermission.EVENT_MANAGER)) {
            return null;
        }
        return guardianPolicy.household(session.user());
    }

    /**
     * Loads an event of the caller's station and asserts they may see it.
     *
     * @param session the reader
     * @param eventId the event being read
     * @return the event
     */
    public StationEvent requireVisibleEvent(StationSession session, int eventId) {
        var event = requireOwnedEvent(crudService, eventId, session);
        if (!canSee(session, event)) throw EventRefusal.EVENT_NOT_YOURS_TO_SEE.raise();
        return event;
    }

    /**
     * Whether the reader may see an event their station owns.
     *
     * @param session the reader
     * @param event   an event of the reader's station
     */
    public boolean canSee(StationSession session, StationEvent event) {
        if (seesEverything(session)) return true;
        return restrictionService.canViewAny(
                event.id(),
                guardianPolicy.household(session.user()),
                session.user().permissions());
    }

    /**
     * Keeps the rows of a station-wide listing that belong to events the reader may see.
     *
     * @param session the reader
     * @param rows    rows of the reader's station, each about one event
     * @param eventId the event a row is about
     * @return the rows about visible events, in their order
     */
    public <T> List<T> keepVisible(StationSession session, List<T> rows, ToIntFunction<T> eventId) {
        var visible = visibleEventIds(session);
        if (visible.isEmpty()) return rows;
        return rows.stream()
                .filter(row -> visible.get().contains(eventId.applyAsInt(row)))
                .toList();
    }

    /**
     * The events of the reader's station they may see, read once for filtering several listings.
     *
     * @param session the reader
     * @return the ids of the events they see, empty where they see every event of their station
     */
    public Optional<Set<Integer>> visibleEventIds(StationSession session) {
        if (seesEverything(session)) return Optional.empty();
        return Optional.of(
                crudService
                        .findFilteredForMembers(
                                session.stationId(), guardianPolicy.household(session.user()), null, null)
                        .stream()
                        .map(StationEvent::id)
                        .collect(Collectors.toSet()));
    }

    private static boolean seesEverything(StationSession session) {
        return session.hasPermission(StationPermission.EVENT_EDIT)
                || session.hasPermission(StationPermission.EVENT_MANAGER);
    }
}
