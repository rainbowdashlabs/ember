/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.events.entity.DateSettingIds;
import dev.chojo.ember.feature.events.entity.EventCategory;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A real {@link EventAuthority} over mocked lookups, for route tests: the caller manages the categories
 * given, every category and member id below {@link #FOREIGN_CATEGORY} belongs to the station asked about, and a part
 * of an event group follows the category handed to {@link #withGroupCategory}.
 */
public final class EventAuthorityStub {
    /** A category id that belongs to no station a route test asks about. */
    public static final int FOREIGN_CATEGORY = 9_000;

    /** A member id that belongs to no station a route test asks about. */
    public static final int FOREIGN_MEMBER = 9_000;

    private EventAuthorityStub() {}

    /**
     * @return an authority under which the caller manages no category
     */
    public static EventAuthority none() {
        return managing();
    }

    /**
     * @param categoryIds the categories the caller manages
     * @return the authority
     */
    public static EventAuthority managing(Integer... categoryIds) {
        return withGroupCategory(null, categoryIds);
    }

    /**
     * @param groupCategoryId the category the event group of any part follows, or null for none
     * @param categoryIds     the categories the caller manages
     * @return the authority
     */
    public static EventAuthority withGroupCategory(@Nullable Integer groupCategoryId, Integer... categoryIds) {
        var categories = mock(EventCategoryService.class);
        when(categories.managedBy(anyInt(), anyInt())).thenReturn(new HashSet<>(Set.of(categoryIds)));
        when(categories.findAtStation(anyInt(), anyInt())).thenAnswer(invocation -> {
            int stationId = invocation.getArgument(0);
            int id = invocation.getArgument(1);
            return id < FOREIGN_CATEGORY
                    ? Optional.of(new EventCategory(id, stationId, "Kategorie " + id, 0, null, false, null))
                    : Optional.empty();
        });
        var groupSettings = mock(EventGroupSettingsRepository.class);
        when(groupSettings.findOfEventGroup(anyInt()))
                .thenReturn(Optional.of(new DateSettingIds(null, groupCategoryId)));
        when(groupSettings.findOfEventGroupOfPart(anyInt()))
                .thenReturn(
                        groupCategoryId == null
                                ? Optional.empty()
                                : Optional.of(new DateSettingIds(null, groupCategoryId)));
        when(groupSettings.categoriesAt(anyInt())).thenReturn(everyGroupUnder(groupCategoryId));
        var restrictions = mock(RestrictionService.class);
        when(restrictions.membersAt(anyInt(), any())).thenAnswer(invocation -> {
            Collection<Integer> ids = invocation.getArgument(1);
            return ids.stream()
                    .filter(id -> id < FOREIGN_MEMBER)
                    .map(id -> new RestrictionMember(id, StationUserType.MEMBER, List.of(), List.of()))
                    .toList();
        });
        return new EventAuthority(categories, groupSettings, restrictions);
    }

    /**
     * @param groupCategoryId the category every event group is filed under, which every part follows, or
     *                        null for none
     * @param managed         the categories the caller manages
     * @return the authority
     */
    public static EventAuthority filedUnder(@Nullable Integer groupCategoryId, Set<Integer> managed) {
        return withGroupCategory(groupCategoryId, managed.toArray(Integer[]::new));
    }

    /**
     * A one-time appointment as it is read, with its category as it takes effect.
     *
     * @param id         the appointment
     * @param stationId  its station
     * @param categoryId its category as it takes effect, or null for none
     * @return the appointment
     */
    public static StationEvent event(int id, int stationId, @Nullable Integer categoryId) {
        return new StationEvent(
                id,
                stationId,
                "Übungsabend",
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                RestrictionMode.AND,
                RestrictionMode.AND,
                false,
                null,
                null,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private static Map<Integer, Integer> everyGroupUnder(@Nullable Integer groupCategoryId) {
        if (groupCategoryId == null) return Map.of();
        return new HashMap<>() {
            @Override
            public Integer get(Object key) {
                return groupCategoryId;
            }
        };
    }
}
