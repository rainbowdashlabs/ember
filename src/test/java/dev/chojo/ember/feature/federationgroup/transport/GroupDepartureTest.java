/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupCodes;
import dev.chojo.ember.feature.federationgroup.service.GroupLogoService;
import dev.chojo.ember.feature.federationgroup.service.GroupNotices;
import dev.chojo.ember.feature.federationgroup.service.GroupPairingFixture;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.api;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** A station being deleted, taken out of its groups first, and refused while it hosts a group with others. */
class GroupDepartureTest extends RepositoryTestBase {
    private static final FederationGroupRepository.Settings SETTINGS = new FederationGroupRepository.Settings(
            "Kreis", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of());

    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();
    private final RemoteGroupMembership remote = mock(RemoteGroupMembership.class);
    private FederationGroupService service;
    private GroupDeparture departure;

    @BeforeEach
    void setup() {
        service = new FederationGroupService(
                groups,
                memberships,
                new GroupAdmissionRepository(),
                stationRepo,
                clusterRepo,
                signatures(),
                mock(GroupRosterPush.class),
                GroupPairingFixture.over(stationRepo),
                mock(GroupPairConfirmer.class),
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                api(GroupTransportTestKit.HOST_URL));
        departure = new GroupDeparture(
                groups, memberships, service, remote, stationRepo, GroupPairingFixture.over(stationRepo));
    }

    private Station station() {
        return stationRepo.create("Abschied " + UUID.randomUUID());
    }

    @Test
    void aDeletedStationLeavesEndsWhatItHostsAloneAndTriesTheGroupsElsewhere() {
        var leaving = station();
        var host = station();
        var alone = service.create(leaving.id(), SETTINGS).group();
        var other = service.create(host.id(), SETTINGS).group();
        var code =
                GroupCodes.parse(service.issueInvite(other.uid(), host.uid())).orElseThrow();
        service.joinByInvite(other.uid(), code.token(), service.applicantHere(leaving.id(), other.uid(), ""));
        var copy = groups.saveMirror(
                        UUID.randomUUID(),
                        new FederationGroupRepository.Host(UUID.randomUUID(), "https://host.example", "key"),
                        SETTINGS,
                        null,
                        1)
                .orElseThrow();
        memberships.saveMember(
                copy.id(),
                new GroupMembershipRepository.NewMember(
                        leaving.uid(), null, leaving.name(), "key", GroupRole.MEMBER, Instant.now(), "sig"));
        doThrow(FederationRefusal.GROUP_HOST_UNREACHABLE.raise()).when(remote).leave(anyInt(), any());

        departure.leaveAll(leaving.id());

        assertTrue(groups.findByUid(alone.uid()).isEmpty());
        assertTrue(service.roster(other.uid()).member(leaving.uid()).isEmpty());
        verify(remote).leave(anyInt(), any());
        assertTrue(groups.findByUid(copy.uid()).isEmpty(), "nothing here would fetch its roster any more");
        service.dissolve(other.uid(), host.uid());
    }

    @Test
    void aStationHostingAGroupWithOthersIsNotDeleted() {
        var host = station();
        var member = station();
        var group = service.create(host.id(), SETTINGS).group();
        var code =
                GroupCodes.parse(service.issueInvite(group.uid(), host.uid())).orElseThrow();
        service.joinByInvite(group.uid(), code.token(), service.applicantHere(member.id(), group.uid(), ""));

        assertEquals(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                assertThrows(RefusalResponse.class, () -> departure.leaveAll(host.id()))
                        .refusal());
        assertTrue(service.roster(group.uid()).member(member.uid()).isPresent());
        service.leave(group.uid(), member.uid());
        service.dissolve(group.uid(), host.uid());
    }
}
