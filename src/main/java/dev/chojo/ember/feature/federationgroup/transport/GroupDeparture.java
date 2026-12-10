/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupPairing;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Takes a station that is being deleted out of its federation groups.
 *
 * <p>A station that hosts a group with other members is not deleted: it hands the host role over or dissolves
 * the group first, or the members would lose the group with nobody to run it. A group the station hosts alone
 * ends with it. Every other group it leaves; leaving a group hosted elsewhere is tried once, and a host that does
 * not hear of it lets the station go when it stays silent.
 */
@Singleton
public class GroupDeparture {
    private static final Logger log = LoggerFactory.getLogger(GroupDeparture.class);

    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final FederationGroupService service;
    private final RemoteGroupMembership remote;
    private final StationRepository stations;
    private final GroupPairing pairing;

    @Inject
    public GroupDeparture(
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            FederationGroupService service,
            RemoteGroupMembership remote,
            StationRepository stations,
            GroupPairing pairing) {
        this.groups = groups;
        this.memberships = memberships;
        this.service = service;
        this.remote = remote;
        this.stations = stations;
        this.pairing = pairing;
    }

    /**
     * Leaves a group hosted elsewhere. When the host does not hear of it and the station was the last one here
     * in the group, the copy goes all the same, since nothing here would fetch its roster any more.
     */
    private void leaveElsewhere(int stationId, UUID stationUid, FederationGroup group) {
        try {
            remote.leave(stationId, group);
        } catch (RuntimeException e) {
            boolean othersHere = memberships.findMembers(group.id()).stream()
                    .anyMatch(member -> member.local() && !member.stationUid().equals(stationUid));
            if (!othersHere) pairing.dropGroup(group);
            throw e;
        }
    }

    /**
     * Refuses the deletion of a station that hosts a group with other members.
     *
     * @param stationId the station
     */
    public void requireNothingHosted(int stationId) {
        var uid = stations.requireUid(stationId);
        for (var group : groups.findHostedBy(uid)) {
            if (memberships.countMembers(group.id()) > 1) throw FederationRefusal.GROUP_HOST_HANDS_OVER.raise();
        }
    }

    /**
     * Takes a station out of every group, before it is deleted.
     *
     * @param stationId the station
     */
    public void leaveAll(int stationId) {
        requireNothingHosted(stationId);
        var uid = stations.requireUid(stationId);
        for (var group : groups.findOfStation(uid)) {
            try {
                if (!group.hostedHere()) {
                    leaveElsewhere(stationId, uid, group);
                } else if (group.hostStationUid().equals(uid)) {
                    service.dissolve(group.uid(), uid);
                } else {
                    service.leave(group.uid(), uid);
                }
            } catch (RuntimeException e) {
                log.warn("Station {} could not leave federation group {}: {}", uid, group.uid(), e.getMessage());
            }
        }
    }
}
