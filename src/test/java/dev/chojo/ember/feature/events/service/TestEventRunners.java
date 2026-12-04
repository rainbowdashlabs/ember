/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.feature.events.entity.DateSettingIds;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.repository.EventGroupFixtures;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A real {@link EventRunners} over mocked lookups, for notice tests: every appointment and event group of
 * one station is filed under one category, and each category is managed by the members given for it.
 */
public final class TestEventRunners {
    private TestEventRunners() {}

    /**
     * @return runners for a station whose appointments and event groups are filed under no category, so a
     *         notice reaches whoever runs every event only
     */
    public static EventRunners stationWide() {
        return new EventRunners(
                mock(EventRepository.class), mock(EventGroupRepository.class), authority(null, Map.of()));
    }

    /**
     * @param stationId  the station every appointment and event group belongs to
     * @param categoryId the category every appointment and event group is filed under, or null for none
     * @param managers   the members who manage each category
     * @return the runners
     */
    public static EventRunners filedUnder(
            int stationId, @Nullable Integer categoryId, Map<Integer, Set<Integer>> managers) {
        var events = mock(EventRepository.class);
        when(events.findById(anyInt())).thenAnswer(call -> {
            int id = call.getArgument(0);
            var event = mock(StationEvent.class);
            when(event.id()).thenReturn(id);
            when(event.stationId()).thenReturn(stationId);
            when(event.categoryId()).thenReturn(categoryId);
            return Optional.of(event);
        });
        var eventGroups = mock(EventGroupRepository.class);
        when(eventGroups.findById(anyInt()))
                .thenAnswer(call ->
                        Optional.of(EventGroupFixtures.eventGroup(call.getArgument(0), stationId, "Jugendflamme")));
        return new EventRunners(events, eventGroups, authority(categoryId, managers));
    }

    private static EventAuthority authority(@Nullable Integer groupCategoryId, Map<Integer, Set<Integer>> managers) {
        var categories = mock(EventCategoryService.class);
        when(categories.managersOf(anyInt())).thenAnswer(call -> {
            var members = managers.getOrDefault((Integer) call.getArgument(0), Set.of());
            return new RestrictionAudience(List.of(), List.of(), List.of(), List.copyOf(members), RestrictionMode.OR);
        });
        var restrictions = mock(RestrictionService.class);
        when(restrictions.membersIn(anyInt(), any(RestrictionAudience.class)))
                .thenAnswer(call -> ((RestrictionAudience) call.getArgument(1)).memberIds());
        var groupSettings = mock(EventGroupSettingsRepository.class);
        when(groupSettings.findOfEventGroup(anyInt()))
                .thenReturn(Optional.of(new DateSettingIds(null, groupCategoryId)));
        return new EventAuthority(categories, groupSettings, restrictions);
    }
}
