/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.board.entity.BoardGrant;
import dev.chojo.ember.feature.board.entity.BoardReach;
import dev.chojo.ember.feature.board.entity.BoardShareMode;
import dev.chojo.ember.feature.board.repository.FederatedBoardRepository;
import dev.chojo.ember.feature.board.service.FederatedBoardService.GroupShare;
import dev.chojo.ember.feature.board.service.FederatedBoardService.PartnerShareConfig;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.MemberGroupService;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.members.service.UserTagService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Boards shared with federation groups: a group reaches the members it holds a pair with as they join and
 * leave and never across a "not paired" mark; a partner the board targets directly keeps its own access; between
 * two groups the one granting more decides as a whole.
 */
class FederatedBoardGroupTest extends RepositoryTestBase {
    private static final AtomicInteger KEYS = new AtomicInteger();

    private final FederationRepository partners = new FederationRepository();
    private final ShareGroupTargets groupTargets = new ShareGroupTargets();
    private FederatedBoardService boards;
    private FederationService federation;
    private GroupFixture groups;
    private Station owner;
    private int boardId;

    private static final int TEAM_MEMBER = 1;
    private static final int PLAIN_MEMBER = 2;

    private final StationMemberService members = mock(StationMemberService.class);

    @BeforeEach
    void setup() {
        stubMember(TEAM_MEMBER, StationUserType.TEAM);
        stubMember(PLAIN_MEMBER, StationUserType.MEMBER);
        boards = new FederatedBoardService(new FederatedBoardRepository(), privateTags, groupTargets);
        federation = TestFederationServices.of(partners, stationRepo);
        groups = new GroupFixture(stationRepo, clusterRepo);
        owner = station("Brett Halter");
        boardId = boardRepo
                .create(owner.id(), "Kreisbrett", "", "KB" + KEYS.incrementAndGet())
                .id();
    }

    private void stubMember(int memberId, StationUserType userType) {
        var member = mock(StationMember.class);
        when(member.userType()).thenReturn(userType);
        when(members.findById(memberId)).thenReturn(Optional.of(member));
    }

    private static Station station(String name) {
        return stationRepo.create(name + " " + UUID.randomUUID());
    }

    private Optional<BoardReach> reach(Station reader) {
        return partners.findPartnerByStationAndRemoteUid(owner.id(), reader.uid())
                .flatMap(row -> boards.findReach(boardId, row.id()));
    }

    private void share(List<PartnerShareConfig> named, GroupShare... groupShares) {
        boards.shareBoard(owner.id(), boardId, named, List.of(groupShares));
    }

    @Test
    void aGroupReachesItsMembersAsTheyComeAndGoButNotAcrossAMark() {
        var fellow = station("Mitglied");
        var later = station("Später");
        var excluded = station("Ausgenommen");
        var outsider = station("Außen");
        federation.acceptInvite(outsider.id(), owner.id(), federation.ensureStationKey(owner.id()), null, null);
        federation.acceptInvite(excluded.id(), owner.id(), federation.ensureStationKey(owner.id()), null, null);
        var groupUid = groups.groupOf(owner, fellow, excluded);
        groups.exclude(groupUid, excluded, owner, true);

        share(List.of(), new GroupShare(groupUid, BoardShareMode.READ_ONLY, StationUserType.TEAM));

        assertEquals(
                Optional.of(new BoardReach(
                        List.of(new BoardGrant(BoardShareMode.READ_ONLY, StationUserType.TEAM)), List.of(groupUid))),
                reach(fellow));
        assertTrue(boards.findSharedBoardIds(groups.pair(owner, fellow)).contains(boardId));
        assertTrue(reach(outsider).isEmpty());
        assertTrue(reach(excluded).isEmpty(), "its own pair is not held by the group");

        groups.join(groupUid, owner, later);
        assertTrue(reach(later).isPresent());
        groups.leave(groupUid, fellow);
        assertTrue(reach(fellow).isEmpty());
    }

    @Test
    void aPartnerTargetedDirectlyKeepsItsOwnAccess() {
        var fellow = station("Mitglied");
        var groupUid = groups.groupOf(owner, fellow);

        share(
                List.of(new PartnerShareConfig(groups.pair(owner, fellow), BoardShareMode.READ_ONLY)),
                new GroupShare(groupUid, BoardShareMode.FULL, StationUserType.TEAM));

        assertEquals(
                Optional.of(new BoardReach(
                        List.of(new BoardGrant(BoardShareMode.READ_ONLY, StationUserType.MEMBER)), List.of(groupUid))),
                reach(fellow));
    }

    @Test
    void theGrantsOfTwoGroupsAddUpPerPerson() {
        var fellow = station("In beiden");
        var working = groups.groupOf(owner, fellow);
        var reading = groups.groupOf(owner, fellow);

        share(
                List.of(),
                new GroupShare(working, BoardShareMode.FULL, StationUserType.TEAM),
                new GroupShare(reading, BoardShareMode.READ_ONLY, StationUserType.MEMBER));
        var both = reach(fellow).orElseThrow();
        assertEquals(
                Set.of(
                        new BoardGrant(BoardShareMode.FULL, StationUserType.TEAM),
                        new BoardGrant(BoardShareMode.READ_ONLY, StationUserType.MEMBER)),
                Set.copyOf(both.grants()));
        assertEquals(Set.of(working, reading), Set.copyOf(both.viaGroups()));
        assertEquals(BoardShareMode.FULL, both.shareMode());
        assertTrue(both.writableBy(StationUserType.TEAM));
        assertFalse(both.writableBy(StationUserType.MEMBER));
        assertTrue(both.readableBy(StationUserType.GUARDIAN));

        share(
                List.of(),
                new GroupShare(working, BoardShareMode.READ_ONLY, StationUserType.TEAM),
                new GroupShare(reading, BoardShareMode.READ_ONLY, StationUserType.MANAGER));
        var limited = reach(fellow).orElseThrow();
        assertTrue(limited.readableBy(StationUserType.TEAM));
        assertTrue(limited.readableBy(StationUserType.MANAGER));
        assertFalse(limited.readableBy(StationUserType.GUARDIAN));
        assertEquals(BoardShareMode.READ_ONLY, limited.shareMode());
    }

    @Test
    void aGroupReachesOnlyTheBoardOwnersPairsWhenOtherMembersLiveHereToo() {
        var neighbour = station("Nachbar");
        var reader = station("Leser");
        var groupUid = groups.groupOf(owner, neighbour, reader);
        share(List.of(), new GroupShare(groupUid, BoardShareMode.FULL, null));

        int neighbourToReader = groups.pair(neighbour, reader);
        assertFalse(boards.findSharedBoardIds(neighbourToReader).contains(boardId));
        assertTrue(boards.findReach(boardId, neighbourToReader).isEmpty());
        assertTrue(boards.findSharedBoardIds(groups.pair(owner, reader)).contains(boardId));
    }

    @Test
    void aReaderHereIsJudgedByTheOwnersReachAndItsMembersUserTypes() {
        var reader = station("Leser");
        var groupUid = groups.groupOf(owner, reader);
        var access = new FederatedBoardAccessService(
                boards,
                new FederatedBoardRepository(),
                new BoardService(
                        boardRepo,
                        mock(StationMemberService.class),
                        mock(MemberGroupService.class),
                        mock(UserTagService.class),
                        privateTags),
                partners,
                stationRepo,
                members,
                mock(MemberGroupService.class),
                mock(UserTagService.class));
        int readerRow = groups.pair(reader, owner);
        var boardUid = boardRepo.findById(boardId).orElseThrow().uid();

        share(
                List.of(new PartnerShareConfig(groups.pair(owner, reader), BoardShareMode.READ_ONLY)),
                new GroupShare(groupUid, BoardShareMode.FULL, StationUserType.TEAM));
        assertTrue(access.canView(readerRow, boardUid, boardId, TEAM_MEMBER));
        assertFalse(access.canWrite(readerRow, boardUid, boardId, TEAM_MEMBER), "the direct target decides alone");

        share(List.of(), new GroupShare(groupUid, BoardShareMode.FULL, StationUserType.TEAM));
        assertTrue(access.canWrite(readerRow, boardUid, boardId, TEAM_MEMBER));
        assertFalse(access.canView(readerRow, boardUid, boardId, PLAIN_MEMBER));
    }

    @Test
    void theReachedPartnersAreTheOwnersPairsWithTheirAccess() {
        var fellow = station("Mitglied");
        var neighbour = station("Nachbar");
        var groupUid = groups.groupOf(owner, fellow, neighbour);

        share(
                List.of(new PartnerShareConfig(groups.pair(owner, fellow), BoardShareMode.FULL)),
                new GroupShare(groupUid, BoardShareMode.READ_ONLY, null));

        var reached = boards.findReachedPartners(boardId);
        assertEquals(Set.of(groups.pair(owner, fellow), groups.pair(owner, neighbour)), reached.keySet());
        assertEquals(BoardShareMode.FULL, reached.get(groups.pair(owner, fellow)));
        assertEquals(BoardShareMode.READ_ONLY, reached.get(groups.pair(owner, neighbour)));
    }

    @Test
    void leavingAGroupTakesItOffTheBoardAndForgettingDoesTheSame() {
        var host = station("Gastgeber");
        var left = groups.groupOf(host, owner);
        var kept = groups.groupOf(owner, host);
        share(
                List.of(),
                new GroupShare(left, BoardShareMode.READ_ONLY, null),
                new GroupShare(kept, BoardShareMode.READ_ONLY, null));

        groups.leave(left, owner);
        assertEquals(
                List.of(kept),
                boards.findShareGroupTargets(boardId).stream()
                        .map(target -> target.groupUid())
                        .toList());

        assertEquals(1, groupTargets.forget(owner.id(), groups.localId(kept)));
        assertTrue(boards.findShareGroupTargets(boardId).isEmpty());
        assertFalse(boards.findShare(boardId).isEmpty(), "the share itself stays");
    }

    @Test
    void theServedListCarriesTheGroupsAndItsAccess() {
        var fellow = station("Mitglied");
        var groupUid = groups.groupOf(owner, fellow);
        share(List.of(), new GroupShare(groupUid, BoardShareMode.FULL, StationUserType.TEAM));
        var boardService = new BoardService(
                boardRepo,
                mock(StationMemberService.class),
                mock(MemberGroupService.class),
                mock(UserTagService.class),
                privateTags);
        var discovery = new FederatedBoardDiscoveryService(
                boards,
                boardService,
                mock(FederationService.class),
                stationRepo,
                mock(StationMemberService.class),
                memberIdentityFactory,
                mock(FederationTransport.class),
                mock(FederatedBoardGuards.class),
                mock(FederatedBoardLocator.class),
                mock(FederationFanout.class));
        var row = partners.findPartnerByStationAndRemoteUid(owner.id(), fellow.uid())
                .orElseThrow();

        var served = discovery.serveSharedBoards(new ServingPartner(row, fellow.uid())).stream()
                .filter(board -> board.name().equals("Kreisbrett"))
                .findFirst()
                .orElseThrow();

        assertEquals(BoardShareMode.FULL, served.shareMode());
        assertEquals(StationUserType.TEAM, served.requiredUserType());
        assertEquals(List.of(groupUid), served.viaGroups());
    }
}
