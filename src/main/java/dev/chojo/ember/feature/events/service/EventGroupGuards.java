/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventGroup;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

/**
 * Who may open an event group of their station: whoever edits appointments, runs them or handles
 * their registrations sees every event group, the managers of a category the event groups filed under it,
 * and everybody else the event groups meant for them or for somebody they look after.
 *
 * <p>An event group kept from the reader reads as absent, so its id shows nothing about whether it
 * exists.
 */
@Singleton
public class EventGroupGuards {
    private final EventGroupService eventGroups;
    private final GuardianPolicy guardianPolicy;
    private final EventAuthority authority;

    @Inject
    public EventGroupGuards(EventGroupService eventGroups, GuardianPolicy guardianPolicy, EventAuthority authority) {
        this.eventGroups = eventGroups;
        this.guardianPolicy = guardianPolicy;
        this.authority = authority;
    }

    /**
     * Whether the reader may open an event group of their station.
     *
     * @param session    the reader
     * @param reach      the reader's reach, read once per request
     * @param eventGroup an event group of the reader's station
     * @param categoryId the category the event group is filed under, or null for none
     * @return true where it is meant for them or somebody they look after, they run events or they manage
     *         its category
     */
    public boolean mayOpen(
            StationSession session, EventReach reach, EventGroup eventGroup, @Nullable Integer categoryId) {
        return seesEverything(session)
                || reach.mayManage(categoryId)
                || eventGroups.canSeeAny(
                        eventGroup.id(),
                        guardianPolicy.household(session.user()),
                        session.user().permissions());
    }

    /**
     * Loads an event group of the reader's station and asserts they may open it.
     *
     * @param session      the reader
     * @param eventGroupId the event group
     * @return the event group
     */
    public EventGroup requireOpen(StationSession session, int eventGroupId) {
        var eventGroup = eventGroups.requireEventGroup(session.stationId(), eventGroupId);
        if (!seesEverything(session)
                && !mayOpen(session, authority.reachOf(session), eventGroup, authority.categoryOf(eventGroup)))
            throw EventRefusal.EVENT_GROUP_NOT_HERE.raise();
        return eventGroup;
    }

    /**
     * Refuses a sign-up for a member the event group is not meant for, unless whoever runs events
     * signs them up.
     *
     * @param session      the reader
     * @param eventGroupId the event group
     * @param memberId     the member signed up
     * @param override     whether whoever runs events signs somebody else up
     */
    public void requireMayJoin(StationSession session, int eventGroupId, int memberId, boolean override) {
        if (!override
                && !eventGroups.canSignUp(eventGroupId, memberId, session.user().permissions())) {
            throw EventRefusal.MEMBER_NOT_INVITED_TO_EVENT.raise();
        }
    }

    private static boolean seesEverything(StationSession session) {
        return session.hasPermission(StationPermission.EVENT_EDIT)
                || session.hasPermission(StationPermission.EVENT_MANAGER)
                || session.hasPermission(StationPermission.EVENT_REGISTRATION);
    }
}
