/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Takes a station's federation groups along when it moves to another instance.
 *
 * <p>The exported station page carries, under {@value #FIELD}, everything of the groups the station hosts and
 * the hosts of the groups it is a member of. The destination hosts the station's groups with the key the station
 * took along and hands their rosters to the members, which take them because that key sealed them. For the groups
 * it is a member of, the destination tells each host the station's new address and takes the roster that names
 * it there. The source hands the hosted groups over on its side as well, so a member that only fetches the
 * roster there is pointed to the destination.
 */
@Singleton
public class GroupsOnTheMove {
    /** The field of the exported station page that carries the station's groups. */
    public static final String FIELD = "federationGroups";

    private static final Logger log = LoggerFactory.getLogger(GroupsOnTheMove.class);

    private final FederationGroupRepository groups;
    private final GroupHandovers handovers;
    private final RemoteGroupMembership remote;
    private final FederationGroupService service;
    private final StationRepository stations;
    private final RosterSeal seal;

    @Inject
    public GroupsOnTheMove(
            FederationGroupRepository groups,
            GroupHandovers handovers,
            RemoteGroupMembership remote,
            FederationGroupService service,
            StationRepository stations,
            RosterSeal seal) {
        this.groups = groups;
        this.handovers = handovers;
        this.remote = remote;
        this.service = service;
        this.stations = stations;
        this.seal = seal;
    }

    /**
     * A group the station is a member of, and where its host is reached.
     *
     * @param groupUid    the group
     * @param hostBaseUrl where its host is reached
     */
    public record Membership(UUID groupUid, String hostBaseUrl) {}

    /**
     * The station's groups as they travel.
     *
     * @param hosted   everything of the groups it hosts
     * @param memberOf the groups others host that it is a member of
     */
    public record Moving(List<HostedGroupState> hosted, List<Membership> memberOf) {
        public Moving {
            hosted = hosted == null ? List.of() : List.copyOf(hosted);
            memberOf = memberOf == null ? List.of() : List.copyOf(memberOf);
        }
    }

    /**
     * The groups of a station, for the page it is exported with.
     *
     * @param stationId the station being exported
     * @return what travels along
     */
    public Moving of(int stationId) {
        var station = stations.findById(stationId).orElseThrow();
        var hosted = groups.findHostedBy(station.uid()).stream()
                .map(handovers::stateOf)
                .toList();
        var memberOf = groups.findOfStation(station.uid()).stream()
                .filter(group -> !(group.hostedHere() && group.hostStationUid().equals(station.uid())))
                .map(group -> new Membership(group.uid(), hostOf(group)))
                .toList();
        return new Moving(hosted, memberOf);
    }

    /**
     * Reads what an exported station page carries of its groups.
     *
     * @param page the station page
     * @return the groups, empty when the page carries none
     */
    public static Moving read(Map<String, Object> page) {
        Object field = page.get(FIELD);
        if (field == null) return new Moving(List.of(), List.of());
        try {
            return Json.MAPPER.convertValue(field, Moving.class);
        } catch (RuntimeException e) {
            log.warn("The station page carried federation groups that could not be read: {}", e.getMessage());
            return new Moving(List.of(), List.of());
        }
    }

    /**
     * Refuses to merge a moving station into a station that exists here while it hosts a group with other
     * members. The station it merges into keeps its own identity and key, so it could not host the group the
     * members know; the moving station hands the host role over or dissolves the group first. Its other groups
     * stay with the identity it leaves behind.
     *
     * @param moving what the station page carries
     */
    public static void requireMayMergeInto(Moving moving) {
        if (moving.hosted().stream().anyMatch(state -> state.members().size() > 1)) {
            throw FederationRefusal.GROUP_HOST_HANDS_OVER.raise();
        }
    }

    /**
     * Takes a station's groups over on the instance it moved to.
     *
     * @param stationId the station as it arrived here
     * @param moving    what its page carried
     */
    public void arrive(int stationId, Moving moving) {
        Station station = stations.findById(stationId).orElseThrow();
        for (var state : moving.hosted()) {
            try {
                handovers.adopt(state, station, state.rosterVersion() + 1, true);
            } catch (RuntimeException e) {
                log.warn("Could not host federation group {} here: {}", state.groupUid(), e.getMessage());
            }
        }
        for (var membership : moving.memberOf()) {
            try {
                if (WebOrigins.sameOrigin(membership.hostBaseUrl(), seal.localBaseUrl())) {
                    service.relocate(membership.groupUid(), station.uid(), null);
                } else {
                    remote.announce(stationId, membership.groupUid(), membership.hostBaseUrl());
                }
            } catch (RuntimeException e) {
                log.warn(
                        "Could not tell the host of federation group {} that station {} moved: {}",
                        membership.groupUid(),
                        station.uid(),
                        e.getMessage());
            }
        }
    }

    /**
     * Hands the groups a station hosted to the instance it moved to, on the instance it left.
     *
     * @param moved          the copy the station left here
     * @param destinationUrl where it lives now, or {@code null} where that is unknown
     */
    public void leave(Station moved, @Nullable String destinationUrl) {
        if (destinationUrl == null || destinationUrl.isBlank()) return;
        handovers.hostMovedAway(moved, destinationUrl);
    }

    private String hostOf(FederationGroup group) {
        String host = group.hostRemoteHost();
        return host == null ? seal.localBaseUrl() : host;
    }
}
