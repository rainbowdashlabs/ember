/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.discovery.entity.BlocklistKind;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.PeerSource;
import dev.chojo.ember.feature.discovery.entity.PictureTags;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryIdentity;
import dev.chojo.ember.feature.discovery.service.DiscoveryPingService;
import dev.chojo.ember.feature.discovery.service.RemoteGroupLogoService;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterPush;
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
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Federation groups in discovery: which hosted groups go out to other instances and which this instance's own
 * page lists, the groups other instances publish as the cache holds them, and asking to join from there, here
 * or at the instance the card came from.
 */
class GroupDiscoveryServiceTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final String BASE_URL = "https://groups.here.example";

    private static FederationGroupRepository groups;
    private static FederationGroupService service;
    private static HostedGroupCards cards;
    private static ImageVariants images;
    private static RemoteGroupMembership remote;
    private static GroupDiscoveryService discovery;

    @BeforeAll
    static void setup() {
        groups = new FederationGroupRepository();
        var api = mock(Api.class);
        when(api.baseUrl()).thenReturn(BASE_URL + "/");
        service = new FederationGroupService(
                groups,
                new GroupMembershipRepository(),
                new GroupAdmissionRepository(),
                stationRepo,
                clusterRepo,
                new GroupSignatures(TestStationKeys.signer(), new FederationSigningService()),
                mock(GroupRosterPush.class),
                GroupPairingFixture.over(stationRepo),
                mock(GroupPairConfirmer.class),
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                api);
        var backend = localStorage();
        images = new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend));
        cards = new HostedGroupCards(groups, new GroupLogoService(groups, stationRepo, images), api);
        var identity = mock(DiscoveryPingService.class);
        when(identity.selfIdentity()).thenReturn(new DiscoveryIdentity(BASE_URL, "k-gd-self", "self"));
        remote = mock(RemoteGroupMembership.class);
        discovery = new GroupDiscoveryService(
                cards,
                groups,
                discoveryGroupCacheRepo,
                identity,
                new PairRequestPeers(discoveryPeerRepo, discoveryBlocklistRepo),
                stationRepo,
                service,
                remote);
    }

    @BeforeEach
    void forgetCalls() {
        reset(remote);
    }

    private static Station station() {
        return stationRepo.create("Wache Verzeichnis " + NAMES.incrementAndGet());
    }

    private static UUID hosted(Station founder, DiscoveryVisibility visibility, GroupJoinPolicy policy) {
        var settings = new FederationGroupRepository.Settings(
                "Gruppe " + NAMES.incrementAndGet(),
                "Beschreibung",
                policy,
                visibility,
                Set.of(CapabilityType.NEWS_SHARE, CapabilityType.EVENT_SHARE));
        return service.create(founder.id(), settings).group().uid();
    }

    private static DiscoveryGroupCard remoteCard(UUID uid, String name, String policy, List<String> features) {
        return new DiscoveryGroupCard(
                uid.toString(), name, "Fern", "https://far.example/logo", 7, features, policy, "Wache Fern");
    }

    private static String peer(String name, String baseUrl) {
        String key = "k-gd-" + name + "-" + NAMES.incrementAndGet();
        discoveryPeerRepo.upsert(key, baseUrl, "fp-" + key, PeerSource.MANUAL, null);
        return key;
    }

    private static <T> List<T> only(Collection<UUID> uids, List<T> listed, Function<T, UUID> uid) {
        return listed.stream().filter(entry -> uids.contains(uid.apply(entry))).toList();
    }

    private static List<GroupDiscoveryService.DiscoveredGroup> listed(
            Collection<UUID> uids, Integer stationId, boolean signedIn) {
        return only(uids, discovery.list(stationId, signedIn), GroupDiscoveryService.DiscoveredGroup::groupUid);
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    private static byte[] picture() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void onlyPublicGroupsGoOutAndTheInstanceGroupsShowOnlyToThoseSignedInHere() {
        var founder = station();
        var open = hosted(founder, DiscoveryVisibility.PUBLIC, GroupJoinPolicy.REQUEST);
        var local = hosted(founder, DiscoveryVisibility.INSTANCE, GroupJoinPolicy.REQUEST);
        var hidden = hosted(founder, DiscoveryVisibility.NONE, GroupJoinPolicy.REQUEST);
        var ours = Set.of(open, local, hidden);

        var sent = cards.publicCards().stream()
                .filter(card -> ours.contains(UUID.fromString(card.groupUid())))
                .toList();

        assertEquals(
                List.of(open.toString()),
                sent.stream().map(DiscoveryGroupCard::groupUid).toList());
        var card = sent.getFirst();
        assertEquals(1, card.memberCount());
        assertEquals(List.of("EVENT_SHARE", "NEWS_SHARE"), card.intendedCapabilities());
        assertEquals("REQUEST", card.joinPolicy());
        assertEquals(founder.name(), card.hostStationName());
        assertEquals("Beschreibung", card.description());
        assertNull(card.logoUrl(), "a group without a logo carries no logo address");
        assertEquals(
                List.of(open),
                listed(ours, null, false).stream()
                        .map(GroupDiscoveryService.DiscoveredGroup::groupUid)
                        .toList());
        assertEquals(
                Set.of(open, local),
                Set.copyOf(listed(ours, founder.id(), true).stream()
                        .map(GroupDiscoveryService.DiscoveredGroup::groupUid)
                        .toList()));
    }

    @Test
    void aGroupWithALogoNamesItOnItsCardAndOnThisInstancesPage() throws IOException {
        var founder = station();
        var uid = hosted(founder, DiscoveryVisibility.PUBLIC, GroupJoinPolicy.REQUEST);
        var group = groups.findByUid(uid).orElseThrow();
        images.store(
                ImageProfile.ICON_SET,
                new StorageScope.Station(founder.id(), founder.uid()),
                StorageCategory.IMAGE_STATION_LOGO,
                GroupLogoService.storageKey(uid),
                picture(),
                0);
        groups.setLogo(group.id(), GroupLogoService.storageKey(uid));

        var card = cards.publicCards().stream()
                .filter(sent -> sent.groupUid().equals(uid.toString()))
                .findFirst()
                .orElseThrow();
        var entry = listed(Set.of(uid), null, false).getFirst();

        assertEquals(BASE_URL + "/api/v1/public/federation-groups/" + uid + "/logo", card.logoUrl());
        assertEquals("/api/v1/public/federation-groups/" + uid + "/logo?size=128", entry.logoUrl());
        assertNull(entry.instanceHost(), "a group hosted here shows no other instance");
        assertNull(entry.instance());
    }

    @Test
    void aMemberSeesItIsOne() {
        var founder = station();
        var stranger = station();
        var uid = hosted(founder, DiscoveryVisibility.PUBLIC, GroupJoinPolicy.REQUEST);

        assertTrue(listed(Set.of(uid), founder.id(), true).getFirst().member());
        assertFalse(listed(Set.of(uid), stranger.id(), true).getFirst().member());
        assertFalse(listed(Set.of(uid), null, false).getFirst().member());
    }

    @Test
    void groupsOtherInstancesPublishAreListedOncePerInstanceAndNotWhenTheirInstanceIsBlocked() {
        var near = peer("near", "https://near.gd.example:8443");
        var twin = peer("twin", "https://twin.gd.example");
        var banned = peer("banned", "https://banned.gd.example");
        UUID shown = UUID.randomUUID();
        UUID blocked = UUID.randomUUID();
        var now = Instant.now();
        discoveryGroupCacheRepo.upsert(
                near, shown, remoteCard(shown, "Nah", "SOMETHING_NEW", List.of("EVENT_SHARE", "TELEPORT")), now);
        discoveryGroupCacheRepo.upsert(twin, shown, remoteCard(shown, "Nah", "REQUEST", List.of()), now);
        discoveryGroupCacheRepo.upsert(banned, blocked, remoteCard(blocked, "Gesperrt", "REQUEST", List.of()), now);
        discoveryBlocklistRepo.add(BlocklistKind.BASE_URL, "https://banned.gd.example", null);
        discoveryGroupCacheRepo.logos().recordLogoCheck(near, shown.toString(), now, true, PictureTags.NONE);

        var entries = listed(Set.of(shown, blocked), null, false);

        assertEquals(
                List.of(RemoteGroupLogoService.fingerprint(near), RemoteGroupLogoService.fingerprint(twin)),
                entries.stream()
                        .map(GroupDiscoveryService.DiscoveredGroup::instance)
                        .toList(),
                "a group two instances claim is listed for each");
        var entry = entries.getFirst();
        assertEquals(shown, entry.groupUid());
        assertEquals("near.gd.example:8443", entry.instanceHost());
        assertEquals("twin.gd.example", entries.get(1).instanceHost());
        assertEquals(7, entry.memberCount());
        assertEquals(Set.of(CapabilityType.EVENT_SHARE), entry.intendedCapabilities(), "unknown features drop out");
        assertEquals(GroupJoinPolicy.INVITE, entry.joinPolicy(), "an unknown policy reads as needing an invite");
        assertEquals(RemoteGroupLogoService.publicAddress(near, shown), entry.logoUrl());
    }

    @Test
    void askingToJoinAGroupHostedHereLeavesARequestForItsManagers() {
        var founder = station();
        var asking = station();
        var uid = hosted(founder, DiscoveryVisibility.INSTANCE, GroupJoinPolicy.REQUEST);

        var requestId = discovery.askToJoin(asking.id(), uid, null, "  Hallo  ");

        var waiting = service.waitingRequests(uid, founder.uid());
        assertEquals(1, waiting.size());
        assertEquals(Optional.of(waiting.getFirst().id()), requestId);
        assertEquals(asking.uid(), waiting.getFirst().stationUid());
        verifyNoInteractions(remote);
    }

    @Test
    void aGroupHostedHereThatNeedsAnInviteOrIsListedNowhereIsRefused() {
        var founder = station();
        var asking = station();
        var inviteOnly = hosted(founder, DiscoveryVisibility.PUBLIC, GroupJoinPolicy.INVITE);
        var hidden = hosted(founder, DiscoveryVisibility.NONE, GroupJoinPolicy.REQUEST);

        refused(FederationRefusal.GROUP_INVITE_ONLY, () -> discovery.askToJoin(asking.id(), inviteOnly, null, ""));
        refused(FederationRefusal.GROUP_NOT_IN_DISCOVERY, () -> discovery.askToJoin(asking.id(), hidden, null, ""));
        refused(
                FederationRefusal.GROUP_NOT_IN_DISCOVERY,
                () -> discovery.askToJoin(asking.id(), UUID.randomUUID(), null, ""));
        assertTrue(service.waitingRequests(inviteOnly, founder.uid()).isEmpty());
        assertTrue(service.waitingRequests(hidden, founder.uid()).isEmpty());
    }

    @Test
    void askingToJoinAGroupHostedElsewhereGoesToTheInstanceTheCardCameFrom() {
        var asking = station();
        var far = peer("far", "https://far.gd.example:8443");
        UUID uid = UUID.randomUUID();
        discoveryGroupCacheRepo.upsert(far, uid, remoteCard(uid, "Fern", "REQUEST", List.of()), Instant.now());
        when(remote.join(anyInt(), anyString(), any(UUID.class), anyString())).thenReturn(Optional.of(42));

        var requestId = discovery.askToJoin(asking.id(), uid, RemoteGroupLogoService.fingerprint(far), "Hallo");

        assertEquals(Optional.of(42), requestId);
        verify(remote).join(asking.id(), "https://far.gd.example:8443", uid, "Hallo");
    }

    @Test
    void ofTwoInstancesClaimingOneGroupTheOneWhoseEntryWasChosenIsAsked() {
        var asking = station();
        var first = peer("aaa-claim", "https://aaa.claim.gd.example");
        var second = peer("zzz-claim", "https://zzz.claim.gd.example");
        UUID uid = UUID.randomUUID();
        discoveryGroupCacheRepo.upsert(first, uid, remoteCard(uid, "Geteilt", "REQUEST", List.of()), Instant.now());
        discoveryGroupCacheRepo.upsert(second, uid, remoteCard(uid, "Geteilt", "REQUEST", List.of()), Instant.now());
        when(remote.join(anyInt(), anyString(), any(UUID.class), anyString())).thenReturn(Optional.of(1));

        discovery.askToJoin(asking.id(), uid, RemoteGroupLogoService.fingerprint(second), "");

        verify(remote).join(asking.id(), "https://zzz.claim.gd.example", uid, "");
        verify(remote, never()).join(anyInt(), eq("https://aaa.claim.gd.example"), any(UUID.class), anyString());
        refused(
                FederationRefusal.GROUP_NOT_IN_DISCOVERY,
                () -> discovery.askToJoin(asking.id(), uid, "0123456789abcdef0123456789abcdef", ""));
        refused(FederationRefusal.GROUP_NOT_IN_DISCOVERY, () -> discovery.askToJoin(asking.id(), uid, null, ""));
    }

    @Test
    void aGroupElsewhereThatNeedsAnInviteIsUnlistedOrOnABlockedInstanceIsNeverAsked() {
        var asking = station();
        var far = peer("invite", "https://invite.gd.example");
        var banned = peer("blocked", "https://blocked.gd.example");
        UUID inviteOnly = UUID.randomUUID();
        UUID onBlocked = UUID.randomUUID();
        discoveryGroupCacheRepo.upsert(
                far, inviteOnly, remoteCard(inviteOnly, "Einladung", "INVITE", List.of()), Instant.now());
        discoveryGroupCacheRepo.upsert(
                banned, onBlocked, remoteCard(onBlocked, "Gesperrt", "REQUEST", List.of()), Instant.now());
        discoveryBlocklistRepo.add(BlocklistKind.PUBLIC_KEY, banned, null);

        refused(
                FederationRefusal.GROUP_INVITE_ONLY,
                () -> discovery.askToJoin(asking.id(), inviteOnly, RemoteGroupLogoService.fingerprint(far), ""));
        refused(
                FederationRefusal.GROUP_NOT_IN_DISCOVERY,
                () -> discovery.askToJoin(asking.id(), onBlocked, RemoteGroupLogoService.fingerprint(banned), ""));
        refused(
                FederationRefusal.GROUP_NOT_IN_DISCOVERY,
                () -> discovery.askToJoin(asking.id(), UUID.randomUUID(), RemoteGroupLogoService.fingerprint(far), ""));
        verifyNoInteractions(remote);
    }
}
