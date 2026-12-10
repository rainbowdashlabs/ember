/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterPush;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.TestStationKeys;

import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.mock;

/**
 * Federation groups of stations on this instance over the test database, for the tests of what is shared with
 * a group: founding one, joining, leaving and marking two members as not paired, with the pairs following as
 * they do in operation. Groups are meant for every feature, so their pairs carry every capability.
 */
public final class GroupFixture {
    private static final FederationGroupRepository.Settings SETTINGS = new FederationGroupRepository.Settings(
            "Kreis", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of(CapabilityType.values()));

    private final FederationGroupService service;
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final FederationRepository partners = new FederationRepository();

    /**
     * Groups over the test database.
     *
     * @param stations the station storage
     * @param clusters the cluster storage
     */
    public GroupFixture(StationRepository stations, ClusterRepository clusters) {
        service = new FederationGroupService(
                groups,
                new GroupMembershipRepository(),
                new GroupAdmissionRepository(),
                stations,
                clusters,
                new GroupSignatures(TestStationKeys.signer(), new FederationSigningService()),
                mock(GroupRosterPush.class),
                GroupPairingFixture.over(stations),
                mock(GroupPairConfirmer.class),
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                new Api());
    }

    /**
     * The group service the fixture works through, for callers that need it as a collaborator.
     *
     * @return the service
     */
    public FederationGroupService service() {
        return service;
    }

    /**
     * Founds a group and lets the other stations in.
     *
     * @param founder the founding station, its first manager
     * @param others  the stations joining at once
     * @return the group's uid
     */
    public UUID groupOf(Station founder, Station... others) {
        var group = service.create(founder.id(), SETTINGS).group();
        for (Station other : others) join(group.uid(), founder, other);
        return group.uid();
    }

    /**
     * Lets a station into a group with an invite of its manager.
     *
     * @param groupUid the group
     * @param manager  a managing station
     * @param station  the station joining
     */
    public void join(UUID groupUid, Station manager, Station station) {
        var code =
                GroupCodes.parse(service.issueInvite(groupUid, manager.uid())).orElseThrow();
        service.joinByInvite(groupUid, code.token(), service.applicantHere(station.id(), groupUid, ""));
    }

    /**
     * Lets a station leave a group.
     *
     * @param groupUid the group
     * @param station  the station leaving
     */
    public void leave(UUID groupUid, Station station) {
        service.leave(groupUid, station.uid());
    }

    /**
     * Marks two members of a group as not to be paired, or takes the mark back.
     *
     * @param groupUid  the group
     * @param station   the member setting the mark
     * @param other     the member it is about
     * @param notPaired whether the two are not to be paired
     */
    public void exclude(UUID groupUid, Station station, Station other, boolean notPaired) {
        service.setExcluded(groupUid, station.uid(), other.uid(), notPaired);
    }

    /**
     * The local id of a group.
     *
     * @param groupUid the group
     * @return its id on this instance
     */
    public int localId(UUID groupUid) {
        return groups.findByUid(groupUid).orElseThrow().id();
    }

    /**
     * The row a station keeps of its pair with another.
     *
     * @param from the station whose row it is
     * @param to   the other station
     * @return the row's id
     */
    public int pair(Station from, Station to) {
        return partners.findPartnerByStationAndRemoteUid(from.id(), to.uid())
                .orElseThrow()
                .id();
    }
}
