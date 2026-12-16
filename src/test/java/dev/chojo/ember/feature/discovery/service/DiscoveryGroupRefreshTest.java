/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.service;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.chojo.ember.feature.discovery.entity.BlocklistKind;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.DiscoveryPeer;
import dev.chojo.ember.feature.discovery.entity.PeerSource;
import dev.chojo.ember.feature.discovery.entity.PublishedRemoteGroup;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryIdentity;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryStationsResponse;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.TestRemoteUrlValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The federation group cards another instance publishes in its discovery answer, cached here by the station
 * refresh from a stub standing in for that instance, with the copies of their logos, through the real
 * discovery client and the real picture pipeline.
 */
class DiscoveryGroupRefreshTest extends RepositoryTestBase {
    private static final UUID FIRST = UUID.fromString("31111111-1111-4111-8111-111111111111");
    private static final UUID SECOND = UUID.fromString("32222222-2222-4222-8222-222222222222");

    private HttpServer server;
    private String base;
    private String key;
    private DiscoveryPeer peer;
    private volatile boolean sendsGroups = true;
    private final List<DiscoveryGroupCard> listed = new CopyOnWriteArrayList<>();
    private final Map<String, byte[]> pictures = new ConcurrentHashMap<>();
    private final List<String> asked = new CopyOnWriteArrayList<>();
    private RemoteGroupLogoService groupLogos;
    private DiscoveryStationFetcher fetcher;

    @BeforeEach
    void startTheOtherInstance() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::answer);
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        key = "group-peer-" + UUID.randomUUID();
        peer = discoveryPeerRepo.upsert(key, base, "group-instance", PeerSource.MANUAL, null);

        var settings = mock(DiscoverySettingsService.class);
        when(settings.isEnabled()).thenReturn(true);
        var http = new DiscoveryHttpClient(
                mock(DiscoverySigningService.class), TestRemoteUrlValidator.permissiveOutbound());
        var backend = localStorage();
        var images = new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend));
        groupLogos = new RemoteGroupLogoService(http, images, discoveryGroupCacheRepo, new TaskScheduler());
        fetcher = new DiscoveryStationFetcher(
                http,
                discoveryPeerRepo,
                discoveryStationCacheRepo,
                mock(DiscoveryReputationService.class),
                settings,
                new RemoteStationLogoService(http, images, discoveryStationCacheRepo, new TaskScheduler()),
                discoveryGroupCacheRepo,
                groupLogos,
                new PairRequestPeers(discoveryPeerRepo, discoveryBlocklistRepo));
    }

    @AfterEach
    void stopTheOtherInstance() {
        server.stop(0);
    }

    private void answer(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/api/v1/public/discovery/stations")) {
            var identity = new DiscoveryIdentity(base, key, "group-instance");
            Object response = sendsGroups
                    ? new DiscoveryStationsResponse(identity, List.of(), new ArrayList<>(listed))
                    : Map.of("instance", identity, "stations", List.of());
            byte[] body = Json.MAPPER.writeValueAsBytes(response);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
            return;
        }
        asked.add(exchange.getRequestURI().toString());
        byte[] picture = pictures.get(path);
        if (picture == null) {
            exchange.sendResponseHeaders(404, -1);
        } else {
            exchange.getResponseHeaders().add("Content-Type", "image/png");
            exchange.sendResponseHeaders(200, picture.length);
            exchange.getResponseBody().write(picture);
        }
        exchange.close();
    }

    private void lists(UUID group, String name, String logoPath) {
        listed.add(new DiscoveryGroupCard(
                group.toString(),
                name,
                "Gruppe " + name,
                logoPath == null ? null : base + logoPath,
                4,
                List.of("EVENT_SHARE"),
                "REQUEST",
                "Wache Gastgeber"));
    }

    private static byte[] picture(int width, int height) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(Color.BLUE);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private List<PublishedRemoteGroup> cached() {
        return discoveryGroupCacheRepo.findPublishedElsewhere("k-self", "https://self.example").stream()
                .filter(group -> group.instancePublicKey().equals(key))
                .toList();
    }

    private List<String> cachedNames() {
        return cached().stream().map(group -> group.card().name()).toList();
    }

    private boolean keeps(UUID group) {
        return groupLogos.read(RemoteLogoCopies.fingerprint(key), group, 0).isPresent();
    }

    @Test
    void theGroupsOfAnAnswerAreCachedWithTheirLogosDrawnAgain() throws IOException {
        byte[] served = picture(600, 300);
        pictures.put("/groups/first/logo", served);
        lists(FIRST, "Erste", "/groups/first/logo");
        lists(SECOND, "Zweite", null);

        fetcher.refresh(peer);

        assertEquals(List.of("Erste", "Zweite"), cachedNames());
        var first = cached().getFirst();
        assertTrue(first.logoStored());
        assertEquals(base, first.instanceBaseUrl());
        assertEquals(List.of("/groups/first/logo?size=256"), asked);
        byte[] copy = groupLogos
                .read(RemoteLogoCopies.fingerprint(key), FIRST, 0)
                .orElseThrow()
                .data();
        assertFalse(Arrays.equals(served, copy), "no byte that came in is served");
        var drawn = ImageIO.read(new ByteArrayInputStream(copy));
        assertEquals(256, drawn.getWidth());
        assertEquals(256, drawn.getHeight());
        assertFalse(keeps(SECOND));
    }

    @Test
    void aGroupTheInstanceNoLongerPublishesGoesWithItsLogo() throws IOException {
        pictures.put("/groups/first/logo", picture(32, 32));
        pictures.put("/groups/second/logo", picture(32, 32));
        lists(FIRST, "Erste", "/groups/first/logo");
        lists(SECOND, "Zweite", "/groups/second/logo");
        fetcher.refresh(peer);
        assertTrue(keeps(SECOND));

        listed.removeIf(card -> card.groupUid().equals(SECOND.toString()));
        fetcher.refresh(peer);

        assertEquals(List.of("Erste"), cachedNames());
        assertTrue(keeps(FIRST));
        assertFalse(keeps(SECOND));
    }

    @Test
    void anAnswerWithoutGroupsLeavesNoneCached() {
        lists(FIRST, "Erste", null);
        fetcher.refresh(peer);
        assertEquals(List.of("Erste"), cachedNames());

        sendsGroups = false;
        assertEquals(0, fetcher.refresh(peer), "the answer of an older instance is read as before");

        assertTrue(cachedNames().isEmpty());
    }

    @Test
    void cardsWithoutANameOrAnIdentifierArePassedOver() {
        listed.add(new DiscoveryGroupCard("not-an-id", "Kaputt", "", null, 1, List.of(), "REQUEST", "Wache"));
        listed.add(new DiscoveryGroupCard(FIRST.toString(), " ", "", null, 1, List.of(), "REQUEST", "Wache"));
        lists(SECOND, "Gut", null);

        fetcher.refresh(peer);

        assertEquals(List.of("Gut"), cachedNames());
    }

    @Test
    void theGroupsOfAnInstanceOnTheBlocklistAreNotKept() throws IOException {
        pictures.put("/groups/first/logo", picture(32, 32));
        lists(FIRST, "Erste", "/groups/first/logo");
        fetcher.refresh(peer);
        assertTrue(keeps(FIRST));

        discoveryBlocklistRepo.add(BlocklistKind.BASE_URL, base, null);
        fetcher.refresh(peer);

        assertTrue(discoveryGroupCacheRepo
                .logos()
                .findLogosDue(key, Instant.parse("2999-01-01T00:00:00Z"))
                .isEmpty());
        assertFalse(keeps(FIRST));
        discoveryBlocklistRepo.remove(base);
        fetcher.refresh(peer);
        assertEquals(List.of("Erste"), cachedNames());
    }

    @Test
    void forgettingTheInstanceDropsItsGroupLogos() throws IOException {
        pictures.put("/groups/first/logo", picture(32, 32));
        lists(FIRST, "Erste", "/groups/first/logo");
        fetcher.refresh(peer);

        groupLogos.forgetInstance(key);

        assertFalse(keeps(FIRST));
        assertFalse(cached().getFirst().logoStored());
        fetcher.refresh(peer);
        assertTrue(keeps(FIRST));
    }

    @Test
    void aGroupLogoCopyIsReadOnlyUnderAFingerprintAndApartFromStationLogos() throws IOException {
        pictures.put("/groups/first/logo", picture(32, 32));
        lists(FIRST, "Erste", "/groups/first/logo");
        fetcher.refresh(peer);

        assertTrue(groupLogos.read("../../etc", FIRST, 0).isEmpty());
        var stationLogos = new RemoteStationLogoService(
                mock(DiscoveryHttpClient.class),
                new ImageVariants(new StorageService(new StorageBackendResolver(localStorage()), localStorage())),
                discoveryStationCacheRepo,
                new TaskScheduler());
        assertTrue(
                stationLogos.read(RemoteLogoCopies.fingerprint(key), FIRST, 0).isEmpty());
        assertEquals(
                "/api/v1/public/discovery/remote/" + RemoteLogoCopies.fingerprint(key) + "/groups/" + FIRST
                        + "/logo?size=128",
                RemoteGroupLogoService.publicAddress(key, FIRST));
    }
}
