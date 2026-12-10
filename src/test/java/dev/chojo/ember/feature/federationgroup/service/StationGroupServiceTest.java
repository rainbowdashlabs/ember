/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FederationGroupDissolved;
import dev.chojo.ember.event.events.FederationGroupHostChanged;
import dev.chojo.ember.event.events.FederationGroupRemoved;
import dev.chojo.ember.event.events.FederationGroupRequestAnswered;
import dev.chojo.ember.event.events.FederationGroupRequestReceived;
import dev.chojo.ember.feature.discovery.entity.BlocklistKind;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupHandovers;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterPush;
import dev.chojo.ember.feature.federationgroup.transport.ManageCommand;
import dev.chojo.ember.feature.federationgroup.transport.RemoteGroupMembership;
import dev.chojo.ember.feature.media.image.ImageProfile;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Federation groups as a station of this instance runs them: its overview, joining by code, a group's page with
 * how the station is paired with each member, the managers' work on a group hosted here and on one hosted
 * elsewhere through its host, the logo of a group hosted here, and what the stations here get notified of.
 */
class StationGroupServiceTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final String BASE_URL = "https://groups.station.example";
    private static final String FAR = "https://far.example";

    private static FederationGroupRepository groups;
    private static GroupMembershipRepository memberships;
    private static GroupJoinRepository joins;
    private static FederationRepository partners;
    private static FederationGroupService service;
    private static RemoteGroupMembership remote;
    private static GroupHandovers handovers;
    private static DomainEventBus events;
    private static StationGroupService stationGroups;
    private static GroupDiscoveryService discovery;
    private static GroupHandoverRepository handoverRecords;
    private static GroupLogoService logos;
    private static ImageVariants images;

    @BeforeAll
    static void setup() {
        groups = new FederationGroupRepository();
        memberships = new GroupMembershipRepository();
        joins = new GroupJoinRepository();
        partners = new FederationRepository();
        var api = mock(Api.class);
        when(api.baseUrl()).thenReturn(BASE_URL);
        events = mock(DomainEventBus.class);
        var notices = new GroupNotices(events, stationRepo);
        var admissions = new GroupAdmissionRepository();
        handoverRecords = new GroupHandoverRepository();
        var backend = localStorage();
        images = new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend));
        logos = new GroupLogoService(groups, stationRepo, images);
        service = new FederationGroupService(
                groups,
                memberships,
                admissions,
                stationRepo,
                clusterRepo,
                new GroupSignatures(TestStationKeys.signer(), new FederationSigningService()),
                mock(GroupRosterPush.class),
                GroupPairingFixture.over(stationRepo),
                mock(GroupPairConfirmer.class),
                handoverRecords,
                notices,
                logos,
                api);
        remote = mock(RemoteGroupMembership.class);
        handovers = mock(GroupHandovers.class);
        discovery = mock(GroupDiscoveryService.class);
        stationGroups = new StationGroupService(
                service,
                handovers,
                remote,
                discovery,
                logos,
                groups,
                memberships,
                joins,
                admissions,
                handoverRecords,
                partners,
                stationRepo,
                new PairRequestPeers(discoveryPeerRepo, discoveryBlocklistRepo),
                api);
    }

    @BeforeEach
    void forget() {
        reset(remote, handovers, events, discovery);
    }

    private static Station station() {
        return stationRepo.create("Wache Gruppe " + NAMES.incrementAndGet());
    }

    private static UUID founded(Station founder) {
        var settings = new StationGroupService.FederationGroupSettings(
                "Verbund " + NAMES.incrementAndGet(),
                "",
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(CapabilityType.EVENT_SHARE));
        return stationGroups.create(founder.id(), settings).group().uid();
    }

    private static void joined(Station station, UUID groupUid, Station founder) {
        stationGroups.join(station.id(), service.issueInvite(groupUid, founder.uid()), "");
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    private static <T extends DomainEvent> List<T> published(Class<T> type) {
        var captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(events, atLeastOnce()).publish(captor.capture());
        return captor.getAllValues().stream()
                .filter(type::isInstance)
                .map(type::cast)
                .toList();
    }

    private static byte[] picture() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void theOverviewListsTheGroupsAndTheRequestsThatStillWait() {
        var founder = station();
        var other = station();
        var asker = station();
        var own = founded(founder);
        var elsewhere = founded(other);
        stationGroups.join(asker.id(), service.groupCode(elsewhere), "Hallo");
        UUID farGroup = UUID.randomUUID();
        joins.open(asker.id(), farGroup, FAR);

        var founders = stationGroups.overview(founder.id());
        var askers = stationGroups.overview(asker.id());

        assertEquals(1, founders.groups().size());
        var mine = founders.groups().getFirst();
        assertEquals(own, mine.uid());
        assertEquals(GroupRole.MANAGER, mine.role());
        assertEquals(founder.name(), mine.hostStationName());
        assertNull(mine.hostInstance());
        assertEquals(1, mine.memberCount());
        assertTrue(askers.groups().isEmpty());
        assertEquals(2, askers.waiting().size());
        assertTrue(askers.waiting().stream()
                .anyMatch(waiting ->
                        waiting.groupUid().equals(farGroup) && "far.example".equals(waiting.hostInstance())));
        assertTrue(askers.waiting().stream()
                .anyMatch(waiting -> waiting.groupUid().equals(elsewhere) && waiting.groupName() != null));
        assertEquals(
                List.of(new StationGroupService.FederationGroupRef(own, mine.name())),
                stationGroups.refs(founder.id()));
    }

    @Test
    void settingsWithoutPolicyVisibilityOrFeaturesAreRefused() {
        var founder = station();

        refused(
                FederationRefusal.GROUP_SETTINGS_INCOMPLETE,
                () -> stationGroups.create(
                        founder.id(),
                        new StationGroupService.FederationGroupSettings("Verbund", null, null, null, null)));
        assertTrue(stationGroups.overview(founder.id()).groups().isEmpty());
    }

    @Test
    void aCodeThatIsNoGroupCodeIsRefused() {
        var asker = station();

        refused(FederationRefusal.GROUP_CODE_NOT_A_GROUP_CODE, () -> stationGroups.join(asker.id(), "ember-xyz", ""));
        refused(FederationRefusal.GROUP_CODE_NOT_A_GROUP_CODE, () -> stationGroups.join(asker.id(), "  ", ""));
    }

    @Test
    void aGroupCodeOfThisInstanceAsksAndAnInviteCodeJoinsAtOnce() {
        var founder = station();
        var asker = station();
        var invited = station();
        var uid = founded(founder);

        var asked = stationGroups.join(asker.id(), service.groupCode(uid), "Hallo");
        var joinedAtOnce = stationGroups.join(invited.id(), service.issueInvite(uid, founder.uid()), "");

        assertFalse(asked.joined());
        assertNotNull(asked.requestId());
        assertEquals(
                asker.uid(),
                service.waitingRequests(uid, founder.uid()).getFirst().stationUid());
        assertTrue(joinedAtOnce.joined());
        assertTrue(service.hostedMember(uid, invited.uid()).isPresent());
        refused(
                FederationRefusal.GROUP_NOT_HERE,
                () -> stationGroups.join(
                        asker.id(), GroupCodes.groupCode(UUID.randomUUID(), "groups.station.example"), ""));
    }

    @Test
    void aCodeOfAnotherInstanceGoesToItsHost() {
        var asker = station();
        UUID uid = UUID.randomUUID();
        when(remote.join(eq(asker.id()), any(GroupCodes.Parts.class), eq("Hallo")))
                .thenReturn(Optional.of(3));

        var outcome = stationGroups.join(asker.id(), GroupCodes.groupCode(uid, "far.example"), "Hallo");

        assertEquals(new StationGroupService.FederationGroupJoinOutcome(uid, false, 3), outcome);
        verify(remote).join(asker.id(), new GroupCodes.Parts(uid, "far.example", null), "Hallo");
    }

    @Test
    void aGroupPageShowsHowTheStationIsPairedWithEachMember() {
        var founder = station();
        var reader = station();
        var marked = station();
        var stranger = station();
        var uid = founded(founder);
        joined(reader, uid, founder);
        joined(marked, uid, founder);
        stationGroups.setNotPaired(reader.id(), uid, marked.uid(), true);
        var group = groups.findByUid(uid).orElseThrow();
        UUID blockedUid = UUID.randomUUID();
        memberships.saveMember(
                group.id(),
                new GroupMembershipRepository.NewMember(
                        blockedUid,
                        "https://blocked.gs.example",
                        "Gesperrt",
                        "key",
                        GroupRole.MEMBER,
                        Instant.now(),
                        "sig"));
        discoveryBlocklistRepo.add(BlocklistKind.BASE_URL, "https://blocked.gs.example", null);
        var toFounder = partners.findPartners(reader.id()).stream()
                .filter(pair -> pair.partnerStationId().equals(founder.uid()))
                .findFirst()
                .orElseThrow();
        partners.updatePartnerStatus(toFounder.id(), FederationPartner.FederationStatus.SUSPENDED);

        var page = stationGroups.detail(reader.id(), uid);

        var byUid = page.members().stream()
                .collect(java.util.stream.Collectors.toMap(
                        StationGroupService.FederationGroupMember::stationUid, view -> view));
        assertTrue(byUid.get(reader.uid()).self());
        assertNull(byUid.get(reader.uid()).pair());
        assertEquals(
                StationGroupService.FederationGroupPairState.PAUSED,
                byUid.get(founder.uid()).pair());
        assertEquals(
                StationGroupService.FederationGroupPairState.NOT_PAIRED,
                byUid.get(marked.uid()).pair());
        assertEquals(
                StationGroupService.FederationGroupNotPairedReason.EXCLUDED,
                byUid.get(marked.uid()).reason());
        assertTrue(byUid.get(marked.uid()).notPaired());
        assertEquals(
                StationGroupService.FederationGroupNotPairedReason.BLOCKED_INSTANCE,
                byUid.get(blockedUid).reason());
        assertEquals("blocked.gs.example", byUid.get(blockedUid).instance());
        assertEquals(founder.uid(), page.members().getFirst().stationUid(), "managers come first");
        assertEquals(
                StationGroupService.FederationGroupPairState.PAIRED,
                stationGroups.detail(marked.id(), uid).members().stream()
                        .filter(view -> view.stationUid().equals(founder.uid()))
                        .findFirst()
                        .orElseThrow()
                        .pair());
        refused(FederationRefusal.GROUP_NOT_HERE, () -> stationGroups.detail(stranger.id(), uid));
        refused(FederationRefusal.GROUP_NOT_HERE, () -> stationGroups.detail(stranger.id(), UUID.randomUUID()));
        var holding = stationGroups.holding(List.of(toFounder.id()));
        assertEquals(
                List.of(new StationGroupService.FederationGroupRef(uid, group.name())), holding.get(toFounder.id()));
    }

    @Test
    void managersRunAGroupHostedHere() {
        var founder = station();
        var asker = station();
        var turnedAway = station();
        var uid = founded(founder);
        stationGroups.join(asker.id(), service.groupCode(uid), "Hallo");
        stationGroups.join(turnedAway.id(), service.groupCode(uid), "");

        var waiting = stationGroups.requests(founder.id(), uid);
        assertEquals(2, waiting.size());
        refused(FederationRefusal.GROUP_NOT_HERE, () -> stationGroups.requests(asker.id(), uid));
        stationGroups.accept(
                founder.id(),
                uid,
                waiting.stream()
                        .filter(request -> request.stationUid().equals(asker.uid()))
                        .findFirst()
                        .orElseThrow()
                        .id());
        stationGroups.decline(
                founder.id(),
                uid,
                waiting.stream()
                        .filter(request -> request.stationUid().equals(turnedAway.uid()))
                        .findFirst()
                        .orElseThrow()
                        .id());
        refused(FederationRefusal.GROUP_MANAGERS_ONLY, () -> stationGroups.requests(asker.id(), uid));

        String code = stationGroups.issueInvite(founder.id(), uid);
        assertTrue(GroupCodes.parse(code).orElseThrow().token() != null);
        var invites = stationGroups.invites(founder.id(), uid);
        assertEquals(1, invites.size());
        stationGroups.withdrawInvite(founder.id(), uid, invites.getFirst().id());
        assertTrue(stationGroups.invites(founder.id(), uid).isEmpty());

        stationGroups.setRole(founder.id(), uid, asker.uid(), GroupRole.MANAGER);
        assertEquals(
                GroupRole.MANAGER,
                stationGroups.overview(asker.id()).groups().getFirst().role());
        stationGroups.setRole(founder.id(), uid, asker.uid(), GroupRole.MEMBER);
        stationGroups.remove(founder.id(), uid, asker.uid());
        assertEquals(
                asker.uid(), stationGroups.bans(founder.id(), uid).getFirst().stationUid());
        refused(
                FederationRefusal.GROUP_STATION_REMOVED,
                () -> stationGroups.join(asker.id(), service.groupCode(uid), ""));
        stationGroups.liftBan(founder.id(), uid, asker.uid());
        assertTrue(stationGroups.bans(founder.id(), uid).isEmpty());

        stationGroups.updateSettings(
                founder.id(),
                uid,
                new StationGroupService.FederationGroupSettings(
                        "Neuer Name", "Neu", GroupJoinPolicy.INVITE, DiscoveryVisibility.INSTANCE, Set.of()));
        assertEquals(
                "Neuer Name", stationGroups.detail(founder.id(), uid).group().name());
        when(handovers.handOver(uid, founder.uid(), founder.uid())).thenReturn(GroupHandovers.HandOver.PENDING);
        assertEquals(GroupHandovers.HandOver.PENDING, stationGroups.handOver(founder.id(), uid, founder.uid()));
        stationGroups.dissolve(founder.id(), uid);
        assertTrue(groups.findByUid(uid).isEmpty());
    }

    @Test
    void theHostedLimitsAndTheLastManagerHold() {
        var founder = station();
        var uid = founded(founder);

        refused(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                () -> stationGroups.setRole(founder.id(), uid, founder.uid(), GroupRole.MEMBER));
        refused(FederationRefusal.GROUP_REMOVES_ITSELF, () -> stationGroups.remove(founder.id(), uid, founder.uid()));
        for (int i = 0; i < FederationGroupService.MAX_OPEN_INVITES; i++) {
            stationGroups.issueInvite(founder.id(), uid);
        }
        refused(FederationRefusal.GROUP_TOO_MANY_INVITES, () -> stationGroups.issueInvite(founder.id(), uid));
    }

    private static UUID mirrored(Station here, GroupRole role) {
        UUID uid = UUID.randomUUID();
        var group = groups.saveMirror(
                        uid,
                        new FederationGroupRepository.Host(UUID.randomUUID(), FAR, "host-key"),
                        new FederationGroupRepository.Settings(
                                "Fernverbund", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.PUBLIC, Set.of()),
                        null,
                        1)
                .orElseThrow();
        memberships.saveMember(
                group.id(),
                new GroupMembershipRepository.NewMember(
                        here.uid(), null, here.name(), "key", role, Instant.now(), "sig"));
        return uid;
    }

    @Test
    void aGroupHostedElsewhereIsRunThroughItsHost() {
        var here = station();
        var uid = mirrored(here, GroupRole.MANAGER);
        var asking = new GroupJoinRequest(
                5,
                1,
                UUID.randomUUID(),
                "https://asking.example",
                "Wache Frage",
                "key",
                null,
                null,
                "Hallo",
                "sig",
                GroupRequestStatus.PENDING,
                null,
                Instant.EPOCH,
                null);
        when(remote.manage(eq(here.id()), any(), any()))
                .thenAnswer(call -> switch (call.<ManageCommand>getArgument(2).operation()) {
                    case LIST_REQUESTS -> Json.MAPPER.writeValueAsString(List.of(asking));
                    case ISSUE_INVITE -> "{\"code\": \"ember-group-a-b-token\"}";
                    default -> null;
                });

        var requests = stationGroups.requests(here.id(), uid);
        stationGroups.accept(here.id(), uid, 5);
        String code = stationGroups.issueInvite(here.id(), uid);
        stationGroups.setNotPaired(here.id(), uid, asking.stationUid(), true);
        stationGroups.leave(here.id(), uid);

        assertEquals(1, requests.size());
        assertEquals("asking.example", requests.getFirst().instance());
        assertEquals("ember-group-a-b-token", code);
        var commands = ArgumentCaptor.forClass(ManageCommand.class);
        verify(remote, atLeastOnce()).manage(eq(here.id()), any(), commands.capture());
        assertTrue(commands.getAllValues().stream()
                .anyMatch(command -> command.operation() == ManageCommand.Operation.ACCEPT
                        && Integer.valueOf(5).equals(command.requestId())));
        verify(remote).exclude(eq(here.id()), any(), eq(asking.stationUid()), eq(true));
        verify(remote).leave(eq(here.id()), any());
        refused(
                FederationRefusal.GROUP_LOGO_ONLY_ON_HOST,
                () -> stationGroups.storeLogo(here.id(), uid, new byte[] {1}));
        assertEquals("far.example", stationGroups.detail(here.id(), uid).group().hostInstance());
    }

    @Test
    void onlyAManagerSetsTheLogoOfAGroupHostedHere() throws IOException {
        var founder = station();
        var member = station();
        var uid = founded(founder);
        joined(member, uid, founder);

        refused(FederationRefusal.GROUP_MANAGERS_ONLY, () -> stationGroups.storeLogo(member.id(), uid, picture()));
        stationGroups.storeLogo(founder.id(), uid, picture());
        assertEquals(
                GroupLogoService.memberAddress(uid),
                stationGroups.detail(member.id(), uid).group().logoUrl());
        stationGroups.removeLogo(founder.id(), uid);
        assertNull(stationGroups.detail(member.id(), uid).group().logoUrl());
    }

    @Test
    void theStationsHereLearnWhatHappensToThemInAGroupHostedHere() {
        var founder = station();
        var asker = station();
        var turnedAway = station();
        var member = station();
        var bystander = station();
        var uid = founded(founder);
        joined(member, uid, founder);
        joined(bystander, uid, founder);
        stationGroups.join(asker.id(), service.groupCode(uid), "");
        stationGroups.join(turnedAway.id(), service.groupCode(uid), "");

        var received = published(FederationGroupRequestReceived.class);
        assertEquals(2, received.size());
        assertTrue(received.stream().allMatch(event -> event.stationId() == founder.id()));

        for (var request : stationGroups.requests(founder.id(), uid)) {
            if (request.stationUid().equals(asker.uid())) stationGroups.accept(founder.id(), uid, request.id());
            else stationGroups.decline(founder.id(), uid, request.id());
        }
        var answered = published(FederationGroupRequestAnswered.class);
        assertTrue(answered.contains(new FederationGroupRequestAnswered(
                asker.id(), uid, answered.getFirst().groupName(), true)));
        assertTrue(answered.stream().anyMatch(event -> event.stationId() == turnedAway.id() && !event.accepted()));

        stationGroups.remove(founder.id(), uid, asker.uid());
        assertTrue(published(FederationGroupRemoved.class).stream().anyMatch(event -> event.stationId() == asker.id()));

        stationGroups.setRole(founder.id(), uid, member.uid(), GroupRole.MANAGER);
        service.handOverHere(uid, founder.uid(), member.uid());
        var moved = published(FederationGroupHostChanged.class);
        assertEquals(
                List.of(bystander.id()),
                moved.stream().map(FederationGroupHostChanged::stationId).toList(),
                "neither the deciding manager nor the new host is notified of what they did");
        assertEquals(member.name(), moved.getFirst().hostStationName());

        reset(events);
        stationGroups.dissolve(member.id(), uid);
        var dissolved = published(FederationGroupDissolved.class);
        assertEquals(
                Set.of(founder.id(), bystander.id()),
                Set.copyOf(dissolved.stream()
                        .map(FederationGroupDissolved::stationId)
                        .toList()));
    }

    private static boolean logoFileOf(Station host, UUID groupUid) {
        return images.exists(
                ImageProfile.ICON_SET,
                new StorageScope.Station(host.id(), host.uid()),
                StorageCategory.IMAGE_STATION_LOGO,
                GroupLogoService.storageKey(groupUid));
    }

    @Test
    void requestsAtAHostElsewhereArePlacedAsThisInstanceSeesThem() {
        var here = station();
        var uid = mirrored(here, GroupRole.MANAGER);
        var atHost = request(1, null);
        var ofHere = request(2, BASE_URL + "/");
        var third = request(3, "https://third.example");
        when(remote.manage(eq(here.id()), any(), any()))
                .thenReturn(Json.MAPPER.writeValueAsString(List.of(atHost, ofHere, third)));

        var requests = stationGroups.requests(here.id(), uid);

        assertEquals("far.example", requests.get(0).instance(), "a station living at the host is at its address");
        assertNull(requests.get(1).instance(), "a station of this instance is here");
        assertEquals("third.example", requests.get(2).instance());
    }

    private static GroupJoinRequest request(int id, String remoteHost) {
        return new GroupJoinRequest(
                id,
                1,
                UUID.randomUUID(),
                remoteHost,
                "Wache " + id,
                "key",
                null,
                null,
                "",
                "sig",
                GroupRequestStatus.PENDING,
                null,
                Instant.EPOCH,
                null);
    }

    @Test
    void everyMemberSeesTheGroupCodeOfTheHost() {
        var founder = station();
        var hosted = founded(founder);
        var here = station();
        var elsewhere = mirrored(here, GroupRole.MEMBER);

        assertEquals(
                service.groupCode(hosted),
                stationGroups.detail(founder.id(), hosted).group().groupCode());
        assertEquals(
                GroupCodes.groupCode(elsewhere, "far.example"),
                stationGroups.detail(here.id(), elsewhere).group().groupCode());
    }

    @Test
    void membersSeeTheLogoOfAGroupListedNowhereAndTheCopyOfAGroupElsewhere() throws IOException {
        var founder = station();
        var member = station();
        var stranger = station();
        var hosted = founded(founder);
        joined(member, hosted, founder);
        stationGroups.storeLogo(founder.id(), hosted, picture());
        var here = station();
        var elsewhere = mirrored(here, GroupRole.MEMBER);
        when(discovery.logoOf(elsewhere, FAR))
                .thenReturn(Optional.of("/api/v1/public/discovery/remote/x/groups/y/logo"));

        assertEquals("image/png", stationGroups.logo(member.id(), hosted, 0).contentType());
        refused(FederationRefusal.GROUP_NOT_HERE, () -> stationGroups.logo(stranger.id(), hosted, 0));
        refused(FederationRefusal.GROUP_LOGO_NOT_HERE, () -> stationGroups.logo(here.id(), elsewhere, 0));
        assertEquals(
                "/api/v1/public/discovery/remote/x/groups/y/logo",
                stationGroups.detail(here.id(), elsewhere).group().logoUrl());
    }

    @Test
    void theLogoGoesWithTheGroupAndWithTheHostRole() throws IOException {
        var founder = station();
        var next = station();
        var dissolving = station();
        var moved = founded(founder);
        joined(next, moved, founder);
        stationGroups.setRole(founder.id(), moved, next.uid(), GroupRole.MANAGER);
        stationGroups.storeLogo(founder.id(), moved, picture());
        var ended = founded(dissolving);
        stationGroups.storeLogo(dissolving.id(), ended, picture());
        assertTrue(logoFileOf(founder, moved));
        assertTrue(logoFileOf(dissolving, ended));

        service.handOverHere(moved, founder.uid(), next.uid());
        stationGroups.dissolve(dissolving.id(), ended);

        assertFalse(logoFileOf(founder, moved), "the new host sets its own logo");
        assertNull(groups.findByUid(moved).orElseThrow().logoKey());
        assertFalse(logoFileOf(dissolving, ended));
    }

    @Test
    void aMessageLongerThanAllowedIsRefusedBeforeAnythingIsSent() {
        var founder = station();
        var asker = station();
        var uid = founded(founder);
        String tooLong = "x".repeat(FederationGroupService.MAX_MESSAGE_LENGTH + 1);

        refused(
                FederationRefusal.GROUP_MESSAGE_TOO_LONG,
                () -> stationGroups.join(asker.id(), service.groupCode(uid), tooLong));
        refused(
                FederationRefusal.GROUP_MESSAGE_TOO_LONG,
                () -> stationGroups.join(asker.id(), GroupCodes.groupCode(uid, "far.example"), tooLong));
        refused(
                FederationRefusal.GROUP_MESSAGE_TOO_LONG,
                () -> stationGroups.askFromDiscovery(asker.id(), uid, "abc", tooLong));
        assertTrue(service.waitingRequests(uid, founder.uid()).isEmpty());
        verifyNoInteractions(remote, discovery);
    }

    @Test
    void askingAgainWhileTheRequestWaitsNotifiesTheManagersOnce() {
        var founder = station();
        var asker = station();
        var uid = founded(founder);

        stationGroups.join(asker.id(), service.groupCode(uid), "");
        stationGroups.join(asker.id(), service.groupCode(uid), "Noch einmal");

        assertEquals(1, published(FederationGroupRequestReceived.class).size());
    }

    @Test
    void theCopyAStationLeftWhenItMovedAwayLearnsNothing() {
        var founder = station();
        var movedAway = station();
        var uid = founded(founder);
        joined(movedAway, uid, founder);
        stationRepo.markMovedAway(movedAway.id(), "https://elsewhere.example");
        reset(events);

        stationGroups.remove(founder.id(), uid, movedAway.uid());

        verify(events, never()).publish(any(FederationGroupRemoved.class));
    }

    @Test
    void aHandoverThatWaitsShowsOnTheGroupAndTheHostIsMarked() {
        var founder = station();
        var next = station();
        var uid = founded(founder);
        joined(next, uid, founder);
        assertNull(stationGroups.detail(founder.id(), uid).group().handover());

        handoverRecords.recordPending(
                uid, "https://next.example", "{\"hostStationUid\": \"" + next.uid() + "\"}", "signature", "{}");

        var page = stationGroups.detail(founder.id(), uid);
        assertEquals(next.name(), page.group().handover().stationName());
        assertTrue(page.group().hosting());
        assertFalse(stationGroups.detail(next.id(), uid).group().hosting());
        assertNotNull(page.group().handover().since());
        assertTrue(page.members().stream()
                .filter(StationGroupService.FederationGroupMember::host)
                .allMatch(member -> member.stationUid().equals(founder.uid())));
        assertEquals(
                1,
                page.members().stream()
                        .filter(StationGroupService.FederationGroupMember::host)
                        .count());
        handoverRecords.forget(uid);
    }
}
