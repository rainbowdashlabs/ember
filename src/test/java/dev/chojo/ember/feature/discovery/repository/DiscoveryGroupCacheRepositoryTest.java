/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.repository;

import dev.chojo.ember.feature.discovery.entity.BlocklistKind;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.DiscoveryPeer;
import dev.chojo.ember.feature.discovery.entity.PeerSource;
import dev.chojo.ember.feature.discovery.entity.PictureTags;
import dev.chojo.ember.feature.discovery.entity.PublishedRemoteGroup;
import dev.chojo.ember.feature.discovery.entity.RemoteLogoCheck;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The cache of the federation group cards other instances publish: refreshing and pruning a peer's cards,
 * listing them under the same conditions as station cards, and the record of the logo copies kept here.
 */
class DiscoveryGroupCacheRepositoryTest extends RepositoryTestBase {
    private static final Instant FAR = Instant.parse("2999-01-01T00:00:00Z");

    private static DiscoveryGroupCard card(UUID uid, String name) {
        return new DiscoveryGroupCard(
                uid.toString(),
                name,
                "Gruppe " + name,
                "https://logo.example/" + uid,
                3,
                List.of("EVENT_SHARE"),
                "REQUEST",
                "Wache Gastgeber");
    }

    private static void peer(String key, String baseUrl) {
        discoveryPeerRepo.upsert(key, baseUrl, "fp-" + key, PeerSource.MANUAL, null);
    }

    private static List<PublishedRemoteGroup> publishedBy(String keyPrefix) {
        return discoveryGroupCacheRepo.findPublishedElsewhere("k-self", "https://self.example").stream()
                .filter(group -> group.instancePublicKey().startsWith(keyPrefix))
                .toList();
    }

    private static List<String> namesBy(String keyPrefix) {
        return publishedBy(keyPrefix).stream().map(group -> group.card().name()).toList();
    }

    @Test
    void aCardIsStoredAndRefreshedInPlace() {
        peer("k-gc-up", "https://up.gc.example");
        UUID group = UUID.randomUUID();

        discoveryGroupCacheRepo.upsert("k-gc-up", group, card(group, "Alt"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-up", group, card(group, "Neu"), Instant.now());

        var published = publishedBy("k-gc-up");
        assertEquals(1, published.size());
        var card = published.getFirst().card();
        assertEquals("Neu", card.name());
        assertEquals(group.toString(), card.groupUid());
        assertEquals(3, card.memberCount());
        assertEquals(List.of("EVENT_SHARE"), card.intendedCapabilities());
        assertEquals("REQUEST", card.joinPolicy());
        assertEquals("Wache Gastgeber", card.hostStationName());
        assertEquals("https://up.gc.example", published.getFirst().instanceBaseUrl());
        assertFalse(published.getFirst().logoStored());
    }

    @Test
    void cardsAPeerNoLongerPublishesArePrunedAndAnEmptyAnswerPrunesAll() {
        peer("k-gc-prune", "https://prune.gc.example");
        UUID kept = UUID.randomUUID();
        UUID gone = UUID.randomUUID();
        discoveryGroupCacheRepo.upsert("k-gc-prune", kept, card(kept, "Bleibt"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-prune", gone, card(gone, "Geht"), Instant.now());

        var removed = discoveryGroupCacheRepo.deleteMissing("k-gc-prune", List.of(kept.toString()));

        assertEquals(List.of(gone.toString()), removed);
        assertEquals(List.of("Bleibt"), namesBy("k-gc-prune"));
        assertEquals(List.of(kept.toString()), discoveryGroupCacheRepo.deleteMissing("k-gc-prune", List.of()));
        assertTrue(namesBy("k-gc-prune").isEmpty());
    }

    @Test
    void publishedCardsAreListedByNameThenAddress() {
        peer("k-gc-order-b", "https://b.order.gc.example");
        peer("k-gc-order-a", "https://a.order.gc.example");
        for (var named : List.of("zulu", "Alpha")) {
            UUID uid = UUID.randomUUID();
            discoveryGroupCacheRepo.upsert("k-gc-order-b", uid, card(uid, named), Instant.now());
        }
        for (var named : List.of("alpha", "Mike")) {
            UUID uid = UUID.randomUUID();
            discoveryGroupCacheRepo.upsert("k-gc-order-a", uid, card(uid, named), Instant.now());
        }

        var listed = publishedBy("k-gc-order-");

        assertEquals(
                List.of("alpha", "Alpha", "Mike", "zulu"),
                listed.stream().map(group -> group.card().name()).toList());
        assertEquals("https://a.order.gc.example", listed.getFirst().instanceBaseUrl());
    }

    @Test
    void cardsOfBlockedUnreachableDistrustedAndBlocklistedPeersAreLeftOut() {
        for (var key : List.of("ok", "blocked", "gone", "distrusted", "listed-key", "listed-url")) {
            peer("k-gc-bad-" + key, "https://" + key + ".bad.gc.example");
            UUID uid = UUID.randomUUID();
            discoveryGroupCacheRepo.upsert("k-gc-bad-" + key, uid, card(uid, key), Instant.now());
        }
        discoveryPeerRepo.setBlocked("k-gc-bad-blocked", true);
        discoveryPeerRepo.markUnreachable("k-gc-bad-gone");
        discoveryPeerRepo.addReputation("k-gc-bad-distrusted", DiscoveryPeer.DISTRUSTED_REPUTATION);
        discoveryBlocklistRepo.add(BlocklistKind.PUBLIC_KEY, "k-gc-bad-listed-key", null);
        discoveryBlocklistRepo.add(BlocklistKind.BASE_URL, "https://listed-url.bad.gc.example", null);

        assertEquals(List.of("ok"), namesBy("k-gc-bad-"));
    }

    @Test
    void cardsOfThisInstanceAndOfGroupsHostedHereAreLeftOut() {
        peer("k-gc-own-self", "https://other.own.gc.example");
        peer("k-gc-own-addr", "https://self.own.gc.example");
        peer("k-gc-own-peer", "https://peer.own.gc.example");
        var host = stationRepo.create("Wache Gruppenhost " + System.nanoTime());
        UUID hostedHere = UUID.randomUUID();
        new FederationGroupRepository()
                .create(
                        hostedHere,
                        new FederationGroupRepository.Host(host.uid(), null, "host-key"),
                        new FederationGroupRepository.Settings(
                                "Hier", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.PUBLIC, Set.of()));
        UUID self = UUID.randomUUID();
        UUID addr = UUID.randomUUID();
        UUID remote = UUID.randomUUID();
        discoveryGroupCacheRepo.upsert("k-gc-own-self", self, card(self, "Selbst"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-own-addr", addr, card(addr, "Adresse"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-own-peer", hostedHere, card(hostedHere, "Gespiegelt"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-own-peer", remote, card(remote, "Fern"), Instant.now());

        var names =
                discoveryGroupCacheRepo.findPublishedElsewhere("k-gc-own-self", "https://self.own.gc.example").stream()
                        .filter(group -> group.instancePublicKey().startsWith("k-gc-own-"))
                        .map(group -> group.card().name())
                        .toList();

        assertEquals(List.of("Fern"), names);
    }

    @Test
    void oneGroupIsLookedUpByItsIdentifierUnderTheSameConditions() {
        peer("k-gc-uid-ok", "https://ok.uid.gc.example");
        peer("k-gc-uid-blocked", "https://blocked.uid.gc.example");
        discoveryPeerRepo.setBlocked("k-gc-uid-blocked", true);
        UUID group = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        discoveryGroupCacheRepo.upsert("k-gc-uid-ok", group, card(group, "Gesucht"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-uid-blocked", group, card(group, "Gesperrt"), Instant.now());
        discoveryGroupCacheRepo.upsert("k-gc-uid-ok", other, card(other, "Andere"), Instant.now());

        var found = discoveryGroupCacheRepo.findPublishedElsewhere("k-self", "https://self.example", group);

        assertEquals(1, found.size());
        assertEquals("k-gc-uid-ok", found.getFirst().instancePublicKey());
        assertEquals("Gesucht", found.getFirst().card().name());
        assertTrue(discoveryGroupCacheRepo
                .findPublishedElsewhere("k-gc-uid-ok", "https://self.example", group)
                .isEmpty());
    }

    @Test
    void theLogoLedgerRecordsChecksOfGroupCards() {
        peer("k-gc-logo", "https://logo.gc.example");
        peer("k-gc-logo-2", "https://logo2.gc.example");
        UUID group = UUID.randomUUID();
        String uid = group.toString();
        var now = Instant.parse("2026-05-01T12:00:00Z");
        var ledger = discoveryGroupCacheRepo.logos();
        discoveryGroupCacheRepo.upsert("k-gc-logo", group, card(group, "Logo"), now);
        discoveryGroupCacheRepo.upsert("k-gc-logo-2", group, card(group, "Logo"), now);

        var fresh = ledger.findLogosDue("k-gc-logo", now);
        assertEquals(List.of(new RemoteLogoCheck(uid, "https://logo.example/" + uid, false, PictureTags.NONE)), fresh);

        var tags = new PictureTags("\"v1\"", "Fri, 01 May 2026 12:00:00 GMT");
        ledger.recordLogoCheck("k-gc-logo", uid, now, true, tags);
        assertTrue(ledger.findLogosDue("k-gc-logo", now.minusSeconds(1)).isEmpty());
        assertTrue(publishedBy("k-gc-logo").stream()
                .filter(found -> found.instancePublicKey().equals("k-gc-logo"))
                .findFirst()
                .orElseThrow()
                .logoStored());
        assertEquals(List.of("k-gc-logo"), ledger.findLogoHolders(uid));

        ledger.touchLogoCheck("k-gc-logo", uid, now.plusSeconds(60));
        assertTrue(ledger.findLogosDue("k-gc-logo", now.plusSeconds(59)).isEmpty());
        assertEquals(
                List.of(new RemoteLogoCheck(uid, "https://logo.example/" + uid, true, tags)),
                ledger.findLogosDue("k-gc-logo", now.plusSeconds(60)));

        ledger.forgetLogo("k-gc-logo", uid);
        assertTrue(ledger.findLogoHolders(uid).isEmpty());
        assertEquals(fresh, ledger.findLogosDue("k-gc-logo", FAR));

        ledger.recordLogoCheck("k-gc-logo", uid, now, true, tags);
        ledger.forgetLogos("k-gc-logo");
        assertEquals(fresh, ledger.findLogosDue("k-gc-logo", now.minusSeconds(1)));
    }
}
