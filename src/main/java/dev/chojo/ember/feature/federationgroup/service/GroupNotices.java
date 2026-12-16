/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FederationGroupDissolved;
import dev.chojo.ember.event.events.FederationGroupHostChanged;
import dev.chojo.ember.event.events.FederationGroupRemoved;
import dev.chojo.ember.event.events.FederationGroupRequestAnswered;
import dev.chojo.ember.event.events.FederationGroupRequestReceived;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Publishes the events the notifications about federation groups are built from, for the stations of this
 * instance a change concerns. Members are given by their station identity; one that does not live here, or only
 * left its copy here when it moved away, is passed over, since its own instance notifies it.
 */
@Singleton
public class GroupNotices {
    private final DomainEventBus events;
    private final StationRepository stations;

    @Inject
    public GroupNotices(DomainEventBus events, StationRepository stations) {
        this.events = events;
        this.stations = stations;
    }

    /**
     * A station asked to join a group hosted here: its managing stations here learn of it.
     *
     * @param group         the group
     * @param members       its members
     * @param applicantName the asking station's name
     */
    public void requestReceived(FederationGroup group, Collection<GroupMember> members, String applicantName) {
        members.stream()
                .filter(GroupMember::manager)
                .filter(GroupMember::local)
                .forEach(manager -> here(
                        manager.stationUid(),
                        station -> events.publish(new FederationGroupRequestReceived(
                                station.id(), group.uid(), group.name(), applicantName))));
    }

    /**
     * A group answered a station's request to join.
     *
     * @param stationUid the asking station
     * @param groupUid   the group
     * @param groupName  the group's name
     * @param accepted   whether the station got in
     */
    public void requestAnswered(UUID stationUid, UUID groupUid, String groupName, boolean accepted) {
        here(
                stationUid,
                station -> events.publish(
                        new FederationGroupRequestAnswered(station.id(), groupUid, groupName, accepted)));
    }

    /**
     * A station was removed from a group.
     *
     * @param stationUid the removed station
     * @param groupName  the group's name
     */
    public void removed(UUID stationUid, String groupName) {
        here(stationUid, station -> events.publish(new FederationGroupRemoved(station.id(), groupName)));
    }

    /**
     * A group was dissolved.
     *
     * @param stationUids its member stations
     * @param groupName   the group's name
     */
    public void dissolved(Collection<UUID> stationUids, String groupName) {
        stationUids.forEach(stationUid ->
                here(stationUid, station -> events.publish(new FederationGroupDissolved(station.id(), groupName))));
    }

    /**
     * Another station hosts a group now.
     *
     * @param stationUids     its member stations
     * @param groupUid        the group
     * @param groupName       the group's name
     * @param hostStationName the station hosting it now
     */
    public void hostChanged(Collection<UUID> stationUids, UUID groupUid, String groupName, String hostStationName) {
        stationUids.forEach(stationUid -> here(
                stationUid,
                station -> events.publish(
                        new FederationGroupHostChanged(station.id(), groupUid, groupName, hostStationName))));
    }

    /**
     * Publishes for a station that lives here. The copy a station left behind when it moved away is passed over:
     * the station itself lives elsewhere now, and its new instance notifies it.
     */
    private void here(UUID stationUid, Consumer<Station> publish) {
        stations.findByUid(stationUid)
                .filter(station -> stations.movedAway(station.id()).isEmpty())
                .ifPresent(publish);
    }
}
