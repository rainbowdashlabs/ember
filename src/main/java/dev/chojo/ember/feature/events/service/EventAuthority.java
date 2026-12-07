/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.DateSettingIds;
import dev.chojo.ember.feature.events.entity.EventGroup;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides who may run an event or event group: the holders of the station-wide rights, and the managers of
 * the category it is filed under. An event counts with its category as it takes effect, so a part of an
 * event group without a category of its own counts with its event group's.
 *
 * <p>Every {@code require} check is meant to run after the event or event group was loaded and found at the
 * caller's station, so the station check always comes first.
 */
@Singleton
public class EventAuthority {
    private final EventCategoryService categories;
    private final EventGroupSettingsRepository groupSettings;
    private final RestrictionService restrictions;

    @Inject
    public EventAuthority(
            EventCategoryService categories,
            EventGroupSettingsRepository groupSettings,
            RestrictionService restrictions) {
        this.categories = categories;
        this.groupSettings = groupSettings;
        this.restrictions = restrictions;
    }

    /**
     * What the caller may run among the station's events. The categories are read only where the
     * station-wide rights do not already cover everything.
     *
     * @param session the caller
     * @return the caller's reach
     */
    public EventReach reachOf(StationSession session) {
        boolean editsEvery = session.hasPermission(StationPermission.EVENT_EDIT);
        boolean handlesEverySignUp = session.hasPermission(StationPermission.EVENT_REGISTRATION);
        Set<Integer> managed = editsEvery && handlesEverySignUp
                ? Set.of()
                : categories.managedBy(session.stationId(), session.member().id());
        return new EventReach(editsEvery, handlesEverySignUp, managed);
    }

    /**
     * Refuses somebody who neither edits every event nor manages a category, for what only those who run
     * events need, such as the lookups of the event form.
     *
     * @param session the caller
     */
    public void requireCreatesEvents(StationSession session) {
        if (!reachOf(session).createsEvents()) throw EventRefusal.EVENTS_NOT_YOURS_TO_RUN.raise();
    }

    /**
     * The category an event is filed under as it takes effect: its own, or for a part of an event group
     * without one its event group's. Events are read with it already in place.
     *
     * @param event the event
     * @return the category, or null for none
     */
    public @Nullable Integer effectiveCategory(StationEvent event) {
        return event.categoryId();
    }

    /**
     * The category an event group files its parts under.
     *
     * @param group the event group
     * @return the category, or null for none
     */
    public @Nullable Integer categoryOf(EventGroup group) {
        return groupSettings
                .findOfEventGroup(group.id())
                .map(DateSettingIds::categoryId)
                .orElse(null);
    }

    /**
     * The categories the event groups of a station are filed under, for a list that asks per event group.
     *
     * @param stationId the station
     * @return the category per event group id; an event group filed under none is missing
     */
    public Map<Integer, Integer> groupCategoriesAt(int stationId) {
        return groupSettings.categoriesAt(stationId);
    }

    /**
     * @param session the caller
     * @param event   the event, at the caller's station
     * @return whether the caller edits every event or manages the event's category; the categories are
     *         read only for a caller without the station-wide right
     */
    public boolean mayManage(StationSession session, StationEvent event) {
        return session.hasPermission(StationPermission.EVENT_EDIT) || manages(session, effectiveCategory(event));
    }

    /**
     * @param session the caller
     * @param group   the event group, at the caller's station
     * @return whether the caller edits every event or manages the event group's category
     */
    public boolean mayManageGroup(StationSession session, EventGroup group) {
        return session.hasPermission(StationPermission.EVENT_EDIT) || manages(session, categoryOf(group));
    }

    /**
     * @param session the caller
     * @param event   the event, at the caller's station
     * @return whether the caller handles every sign-up or manages the event's category
     */
    public boolean mayHandleSignUps(StationSession session, StationEvent event) {
        return session.hasPermission(StationPermission.EVENT_REGISTRATION)
                || manages(session, effectiveCategory(event));
    }

    /**
     * @param session the caller
     * @param group   the event group, at the caller's station
     * @return whether the caller handles every sign-up or manages the event group's category
     */
    public boolean mayHandleGroupSignUps(StationSession session, EventGroup group) {
        return session.hasPermission(StationPermission.EVENT_REGISTRATION) || manages(session, categoryOf(group));
    }

    /**
     * Refuses a change to an event the caller neither edits as a whole nor manages through its category.
     *
     * @param session the caller
     * @param event   the event, already found at the caller's station
     */
    public void requireMayManage(StationSession session, StationEvent event) {
        if (!mayManage(session, event)) throw EventRefusal.EVENT_NOT_YOURS_TO_MANAGE.raise();
    }

    /**
     * Refuses a change to an event, for a request that checks more than once and has read its reach.
     *
     * @param reach the caller's reach
     * @param event the event, already found at the caller's station
     */
    public void requireMayManage(EventReach reach, StationEvent event) {
        if (!reach.mayManage(effectiveCategory(event))) throw EventRefusal.EVENT_NOT_YOURS_TO_MANAGE.raise();
    }

    /**
     * Refuses a change to an event group the caller neither edits as a whole nor manages through its
     * category.
     *
     * @param session the caller
     * @param group   the event group, already found at the caller's station
     */
    public void requireMayManageGroup(StationSession session, EventGroup group) {
        if (!mayManageGroup(session, group)) throw EventRefusal.EVENT_GROUP_NOT_YOURS_TO_MANAGE.raise();
    }

    /**
     * Refuses a change to an event group, for a request that has read its reach.
     *
     * @param reach the caller's reach
     * @param group the event group, already found at the caller's station
     */
    public void requireMayManageGroup(EventReach reach, EventGroup group) {
        if (!reach.mayManage(categoryOf(group))) throw EventRefusal.EVENT_GROUP_NOT_YOURS_TO_MANAGE.raise();
    }

    /**
     * Refuses handling the sign-ups of an event by somebody who neither handles every sign-up nor manages
     * its category.
     *
     * @param session the caller
     * @param event   the event, already found at the caller's station
     */
    public void requireMayHandleSignUps(StationSession session, StationEvent event) {
        if (!mayHandleSignUps(session, event)) throw EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE.raise();
    }

    /**
     * Refuses handling the sign-ups of an event, for a request that has read its reach.
     *
     * @param reach the caller's reach
     * @param event the event, already found at the caller's station
     */
    public void requireMayHandleSignUps(EventReach reach, StationEvent event) {
        if (!reach.mayHandleSignUps(effectiveCategory(event))) throw EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE.raise();
    }

    /**
     * Refuses handling the sign-ups of an event group by somebody who neither handles every sign-up nor
     * manages its category.
     *
     * @param session the caller
     * @param group   the event group, already found at the caller's station
     */
    public void requireMayHandleGroupSignUps(StationSession session, EventGroup group) {
        if (!mayHandleGroupSignUps(session, group)) throw EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE.raise();
    }

    /**
     * Refuses handling the sign-ups of an event group, for a request that has read its reach.
     *
     * @param reach the caller's reach
     * @param group the event group, already found at the caller's station
     */
    public void requireMayHandleGroupSignUps(EventReach reach, EventGroup group) {
        if (!reach.mayHandleSignUps(categoryOf(group))) throw EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE.raise();
    }

    /**
     * Refuses filing an event or event group under a category: one of another station, or one the caller
     * does not manage. Somebody who edits every event may file under any category of the station or none; a
     * category manager only under one they manage, so never under none.
     *
     * @param session    the caller
     * @param categoryId the category asked for, or null for none
     */
    public void requireMayFile(StationSession session, @Nullable Integer categoryId) {
        requireCategoryHere(session.stationId(), categoryId);
        if (session.hasPermission(StationPermission.EVENT_EDIT)) return;
        if (!manages(session, categoryId)) throw EventRefusal.EVENT_CATEGORY_NOT_YOURS.raise();
    }

    /**
     * Refuses a filing as {@link #requireMayFile(StationSession, Integer)} does, for a request that has read
     * its reach.
     *
     * @param reach      the caller's reach
     * @param stationId  the caller's station
     * @param categoryId the category asked for, or null for none
     */
    public void requireMayFile(EventReach reach, int stationId, @Nullable Integer categoryId) {
        requireCategoryHere(stationId, categoryId);
        if (!reach.mayFile(categoryId)) throw EventRefusal.EVENT_CATEGORY_NOT_YOURS.raise();
    }

    /**
     * The category an event takes effect under once it is filed under its own category: that category, or
     * for a part of an event group filed under none its event group's.
     *
     * @param event         the event
     * @param ownCategoryId the category of its own asked for, or null for none
     * @return the category it then counts with, or null for none
     */
    public @Nullable Integer categoryAfter(StationEvent event, @Nullable Integer ownCategoryId) {
        if (ownCategoryId != null) return ownCategoryId;
        return groupSettings
                .findOfEventGroupOfPart(event.id())
                .map(DateSettingIds::categoryId)
                .orElse(null);
    }

    /**
     * Refuses a change of the category an existing event is filed under: the caller has to manage the event
     * as it is and may file it where it then takes effect. A part of an event group filed under no category
     * of its own counts with its event group's, so a category manager may hand a part back to the event
     * group of a category they manage.
     *
     * @param reach         the caller's reach
     * @param event         the event as stored, already found at the caller's station
     * @param ownCategoryId the category of its own asked for, or null for none
     */
    public void requireMayRefile(EventReach reach, StationEvent event, @Nullable Integer ownCategoryId) {
        requireMayManage(reach, event);
        requireCategoryHere(event.stationId(), ownCategoryId);
        if (!reach.mayFile(categoryAfter(event, ownCategoryId))) throw EventRefusal.EVENT_CATEGORY_NOT_YOURS.raise();
    }

    /**
     * Refuses signing up, or declining for, somebody who is no member of the station, for whoever runs an
     * appointment and names the member themselves.
     *
     * @param stationId the appointment's station
     * @param memberId  the member named
     */
    public void requireMemberHere(int stationId, int memberId) {
        if (restrictions.membersAt(stationId, List.of(memberId)).isEmpty()) {
            throw EventRefusal.SIGN_UP_MEMBER_NOT_HERE.raise();
        }
    }

    /**
     * Refuses a category that is gone or belongs to another station.
     *
     * @param stationId  the station the event is filed at
     * @param categoryId the category, or null for none
     */
    public void requireCategoryHere(int stationId, @Nullable Integer categoryId) {
        if (categoryId == null) return;
        categories
                .findAtStation(stationId, categoryId)
                .orElseThrow(EventRefusal.EVENT_CATEGORY_NOT_HERE_FOR_EVENT::raise);
    }

    /**
     * The managers of an event's category, to be combined with the holders of a station-wide right through
     * {@link StationAudience#and} so nobody is notified twice.
     *
     * @param event the event
     * @return the members its category's managers take in; nobody for an event without a category or a
     *         category without managers
     */
    public StationAudience managersOf(StationEvent event) {
        return managersOfCategory(event.stationId(), effectiveCategory(event));
    }

    /**
     * The managers of an event group's category, combined as {@link #managersOf(StationEvent)} is.
     *
     * @param group the event group
     * @return the members its category's managers take in
     */
    public StationAudience managersOfGroup(EventGroup group) {
        return managersOfCategory(group.stationId(), categoryOf(group));
    }

    /**
     * Whether the caller manages a category, whatever station-wide rights they hold besides. For what only
     * the managers of a category gain beyond those rights, such as signing others up.
     *
     * @param session    the caller
     * @param categoryId the category, or null for none
     * @return whether the category's managers take the caller in
     */
    public boolean managesCategory(StationSession session, @Nullable Integer categoryId) {
        return manages(session, categoryId);
    }

    private boolean manages(StationSession session, @Nullable Integer categoryId) {
        return categoryId != null
                && categories
                        .managedBy(session.stationId(), session.member().id())
                        .contains(categoryId);
    }

    private StationAudience managersOfCategory(int stationId, @Nullable Integer categoryId) {
        if (categoryId == null) return StationAudience.members(Set.of());
        var managers = categories.managersOf(categoryId);
        if (managers.namesNobody()) return StationAudience.members(Set.of());
        return StationAudience.members(restrictions.membersIn(stationId, managers));
    }
}
