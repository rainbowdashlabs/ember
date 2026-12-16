/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.service;

import de.chojo.sadu.queries.api.call.Call;
import de.chojo.sadu.queries.api.query.Query;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.board.entity.Board;
import dev.chojo.ember.feature.board.entity.BoardShareMode;
import dev.chojo.ember.feature.board.entity.FederationBoardBookmark;
import dev.chojo.ember.feature.board.route.RemoteBoardRoutes.RemoteBoardRenamedWebhook;
import dev.chojo.ember.feature.board.route.RemoteBoardRoutes.RemoteBoardUnsharedWebhook;
import dev.chojo.ember.feature.board.route.RemoteBoardRoutes.RemoteShareModeChangedWebhook;
import dev.chojo.ember.feature.board.route.RemoteBoardWebhookRoutes;
import dev.chojo.ember.feature.board.service.FederatedBoardService.GroupShare;
import dev.chojo.ember.feature.board.service.FederatedBoardService.PartnerShareConfig;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.members.service.MemberGroupService;
import dev.chojo.ember.feature.members.service.UserTagService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Each change a partner must hear about reaches every remote partner holding the board exactly once,
 * never goes over the wire to a partner on this instance, and is applied to that local partner's
 * saved board instead.
 */
class SharedBoardChangeServiceTest extends RepositoryTestBase {
    private static final String REMOTE_HOST = "https://partner.example";
    private static final long SETTLE_MILLIS = 500;

    private static FederationHttpClient httpClient;
    private static FederatedBoardService federatedBoards;
    private static SharedBoardChangeService changes;
    private static Station station;
    private static Station localPartnerStation;
    private static Board board;
    private static int remotePartnerId;
    private static int localPartnerId;
    private static int counterpartId;
    private static Account account;
    private static int localMemberId;
    private static UUID groupUid;
    private static UUID foreignGroupUid;
    private static Station stranger;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("SharedBoardChanges");
        localPartnerStation = stationRepo.create("SharedBoardChangesLocal");
        board = boardRepo.create(station.id(), "Shared Board", "Desc", "SHB");
        remotePartnerId = partner(station.id(), UUID.randomUUID(), REMOTE_HOST);
        localPartnerId = partner(station.id(), localPartnerStation.uid(), null);
        counterpartId = partner(localPartnerStation.id(), station.uid(), null);
        account = accountRepo.create("shared-board-changes@test.com", "Shared", "Board");
        localMemberId =
                stationMemberRepo.create(localPartnerStation.id(), account.id()).id();

        httpClient = mock(FederationHttpClient.class);
        var federationRepository = new FederationRepository();
        var transport = new FederationTestTransport(httpClient, federationRepository, stationRepo);

        federatedBoards = new FederatedBoardService(federatedBoardRepo, privateTags, new ShareGroupTargets());
        var boardService = new BoardService(
                boardRepo,
                newStationMemberService(null, null),
                mock(MemberGroupService.class),
                mock(UserTagService.class),
                privateTags);
        var notifications = new FederatedBoardNotificationService(
                transport.transport(), federationRepository, federatedBoards, boardRepo);
        transport.serve(notifications);
        changes = new SharedBoardChangeService(boardService, federatedBoards, notifications);
        var groups = new GroupFixture(stationRepo, clusterRepo);
        groupUid = groups.groupOf(station, localPartnerStation);
        stranger = stationRepo.create("SharedBoardChangesStranger " + UUID.randomUUID());
        foreignGroupUid = groups.groupOf(stranger);
    }

    private static int partner(int stationId, UUID partnerStationUid, String remoteHost) {
        return Query.query("""
                        INSERT INTO federation_partner(station_id, partner_station_id, status, remote_host)
                        VALUES (:s, :p::uuid, 'ACTIVE', :host)
                        RETURNING id;
                        """)
                .single(Call.of()
                        .bind("s", stationId)
                        .bind("p", partnerStationUid, StandardValueConverter.UUID_STRING)
                        .bind("host", remoteHost))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    @AfterAll
    static void cleanup() {
        boardRepo.delete(board.id());
        stationRepo.delete(station.id());
        stationRepo.delete(localPartnerStation.id());
        stationRepo.delete(stranger.id());
        accountRepo.delete(account.id());
    }

    @BeforeEach
    void shareWithBoth() {
        federatedBoards.shareBoard(
                station.id(),
                board.id(),
                List.of(
                        new PartnerShareConfig(remotePartnerId, BoardShareMode.FULL),
                        new PartnerShareConfig(localPartnerId, BoardShareMode.FULL)),
                List.of());
        federatedBoards.deleteBookmarkByBoard(localMemberId, counterpartId, board.uid());
        federatedBoards.createBookmark(
                localMemberId, counterpartId, board.uid(), "Shared Board", "SHB", BoardShareMode.FULL);
        reset(httpClient);
        when(httpClient.canSign(station.id())).thenReturn(true);
        when(httpClient.post(anyString(), any(), any(), any(), anyInt())).thenReturn(true);
    }

    private static void verifyOnlyDelivery(FederationRequest request, Object body) {
        verify(httpClient, after(SETTLE_MILLIS).times(1))
                .post(eq(REMOTE_HOST), eq(request), eq(body), any(), eq(station.id()));
        verify(httpClient, times(1)).post(any(), any(), any(), any(), anyInt());
    }

    private static void verifyNothingDelivered() {
        verify(httpClient, after(SETTLE_MILLIS).never()).post(any(), any(), any(), any(), anyInt());
    }

    private static Optional<FederationBoardBookmark> localBookmark() {
        return federatedBoards.findBookmarks(localMemberId).stream()
                .filter(bookmark -> bookmark.remoteBoardUid().equals(board.uid()))
                .findFirst();
    }

    @Test
    void aRenameReachesTheRemotePartnerOnceAndRenamesTheLocalBookmark() {
        String name = "Renamed " + UUID.randomUUID();

        changes.updateBoard(board.id(), name, "Desc", 0);

        verifyOnlyDelivery(
                RemoteBoardWebhookRoutes.BOARD_RENAMED.at(), new RemoteBoardRenamedWebhook(board.uid(), name, "SHB"));
        assertEquals(name, localBookmark().orElseThrow().remoteBoardName());
    }

    @Test
    void anUpdateThatKeepsTheNameTellsNobody() {
        var current = boardRepo.findById(board.id()).orElseThrow();

        changes.updateBoard(board.id(), current.name(), "Other description", 0);

        verifyNothingDelivered();
    }

    @Test
    void aChangedShareModeReachesTheRemotePartnerOnceAndTheLocalBookmark() {
        changes.configureSharing(
                station.id(),
                board.id(),
                List.of(
                        new PartnerShareConfig(remotePartnerId, BoardShareMode.READ_ONLY),
                        new PartnerShareConfig(localPartnerId, BoardShareMode.READ_ONLY)),
                null,
                List.of(StationUserType.MEMBER));

        verifyOnlyDelivery(
                RemoteBoardWebhookRoutes.SHARE_MODE_CHANGED.at(),
                new RemoteShareModeChangedWebhook(board.uid(), BoardShareMode.READ_ONLY));
        assertEquals(BoardShareMode.READ_ONLY, localBookmark().orElseThrow().shareMode());
    }

    @Test
    void droppingTheRemotePartnerTellsItOnceAndKeepsTheLocalBookmark() {
        changes.configureSharing(
                station.id(),
                board.id(),
                List.of(new PartnerShareConfig(localPartnerId, BoardShareMode.FULL)),
                null,
                List.of());

        verifyOnlyDelivery(RemoteBoardWebhookRoutes.BOARD_UNSHARED.at(), new RemoteBoardUnsharedWebhook(board.uid()));
        assertTrue(localBookmark().isPresent());
    }

    @Test
    void endingTheShareTellsTheRemotePartnerOnceAndRemovesTheLocalBookmark() {
        changes.configureSharing(station.id(), board.id(), List.of(), null, List.of());

        verifyOnlyDelivery(RemoteBoardWebhookRoutes.BOARD_UNSHARED.at(), new RemoteBoardUnsharedWebhook(board.uid()));
        assertTrue(localBookmark().isEmpty());
    }

    @Test
    void droppingOnlyTheLocalPartnerRemovesItsBookmarkAndSendsNothing() {
        changes.configureSharing(
                station.id(),
                board.id(),
                List.of(new PartnerShareConfig(remotePartnerId, BoardShareMode.FULL)),
                null,
                List.of());

        verifyNothingDelivered();
        assertTrue(localBookmark().isEmpty());
    }

    @Test
    void anUnchangedConfigurationSendsNothing() {
        changes.configureSharing(
                station.id(),
                board.id(),
                List.of(
                        new PartnerShareConfig(remotePartnerId, BoardShareMode.FULL),
                        new PartnerShareConfig(localPartnerId, BoardShareMode.FULL)),
                null,
                List.of());

        verifyNothingDelivered();
        var bookmark = localBookmark().orElseThrow();
        assertEquals("Shared Board", bookmark.remoteBoardName());
        assertEquals(BoardShareMode.FULL, bookmark.shareMode());
    }

    private static List<GroupShare> group(BoardShareMode mode) {
        return List.of(new GroupShare(groupUid, mode, null));
    }

    private static List<PartnerShareConfig> remoteOnly() {
        return List.of(new PartnerShareConfig(remotePartnerId, BoardShareMode.FULL));
    }

    @Test
    void aModeChangeCausedByAGroupReachesThePartnerItHolds() {
        changes.configureSharing(station.id(), board.id(), remoteOnly(), group(BoardShareMode.READ_ONLY), List.of());

        verifyNothingDelivered();
        assertEquals(BoardShareMode.READ_ONLY, localBookmark().orElseThrow().shareMode());
    }

    @Test
    void aGroupKeepingThePartnersModeTellsNobody() {
        changes.configureSharing(station.id(), board.id(), remoteOnly(), group(BoardShareMode.FULL), List.of());

        verifyNothingDelivered();
        assertEquals(BoardShareMode.FULL, localBookmark().orElseThrow().shareMode());
    }

    @Test
    void droppingTheGroupUnsharesTheBoardWithThePartnerItAloneReached() {
        changes.configureSharing(station.id(), board.id(), remoteOnly(), group(BoardShareMode.FULL), List.of());
        assertTrue(localBookmark().isPresent());

        changes.configureSharing(station.id(), board.id(), remoteOnly(), List.of(), List.of());

        verifyNothingDelivered();
        assertTrue(localBookmark().isEmpty());
    }

    @Test
    void aRenameReachesAPartnerReachedOnlyThroughAGroup() {
        changes.configureSharing(station.id(), board.id(), List.of(), group(BoardShareMode.FULL), List.of());
        reset(httpClient);
        when(httpClient.canSign(station.id())).thenReturn(true);
        String name = "Renamed through group " + UUID.randomUUID();

        changes.updateBoard(board.id(), name, "Desc", 0);

        verifyNothingDelivered();
        assertEquals(name, localBookmark().orElseThrow().remoteBoardName());
        changes.updateBoard(board.id(), "Shared Board", "Desc", 0);
    }

    @Test
    void aRefusedGroupChangesNothingAndTellsNobody() {
        var refusal = assertThrows(
                RefusalResponse.class,
                () -> changes.configureSharing(
                        station.id(),
                        board.id(),
                        List.of(new PartnerShareConfig(remotePartnerId, BoardShareMode.READ_ONLY)),
                        List.of(new GroupShare(foreignGroupUid, BoardShareMode.FULL, null)),
                        List.of()));

        assertEquals(FederationRefusal.SHARE_GROUP_NOT_JOINED, refusal.refusal());
        verifyNothingDelivered();
        assertEquals(Optional.of(BoardShareMode.FULL), federatedBoards.getShareMode(board.id(), remotePartnerId));
        assertEquals(BoardShareMode.FULL, localBookmark().orElseThrow().shareMode());
    }
}
