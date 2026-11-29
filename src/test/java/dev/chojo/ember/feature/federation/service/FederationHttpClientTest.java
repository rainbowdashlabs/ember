/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import com.sun.net.httpserver.HttpServer;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.board.route.RemoteBoardWebhookRoutes;
import dev.chojo.ember.feature.federation.route.RemoteFederationRoutes;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.TestRemoteUrlValidator;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FederationHttpClientTest {

    /**
     * A partner that takes the request and never answers turns into a failed call once the request
     * timeout has passed, instead of holding the caller for as long as the connection stays open.
     */
    @Test
    void aStalledPartnerFailsTheCallInsteadOfHangingIt() throws Exception {
        var release = new CountDownLatch(1);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", exchange -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            var keys = mock(StationKeyStore.class);
            when(keys.privateKey(1))
                    .thenReturn(Optional.of(generator.generateKeyPair().getPrivate()));
            var stations = mock(StationRepository.class);
            when(stations.requireUid(1)).thenReturn(UUID.randomUUID());
            when(stations.findById(1)).thenReturn(Optional.empty());
            var client = new FederationHttpClient(
                    new StationSigner(keys, new FederationSigningService()),
                    stations,
                    TestRemoteUrlValidator.permissiveOutbound(),
                    () -> mock(FederationContractRefreshService.class),
                    Duration.ofMillis(300));

            boolean delivered = assertTimeoutPreemptively(
                    Duration.ofSeconds(5),
                    () -> client.post(
                            "http://127.0.0.1:" + server.getAddress().getPort(),
                            RemoteBoardWebhookRoutes.MENTION.at(),
                            "body",
                            UUID.randomUUID(),
                            1));

            assertFalse(delivered);
        } finally {
            release.countDown();
            server.stop(0);
        }
    }

    /**
     * A partner that refuses with a federation refusal reaches the caller as that refusal, read by its
     * code alone; a body refusal, an unknown code, a code answered with another status than its own, a
     * refusal about the partnership, a failure inside the partner or an answer that is not JSON stay a
     * failed call.
     */
    @Test
    void aPartnersFederationRefusalPassesThroughByItsCode() throws Exception {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> answering(409, "{\"code\": \"X-092\", \"message\": \"Take that\"}", Partner::postMention));
        assertEquals(FederationRefusal.LENDING_STEP_NOT_ALLOWED, refused.refusal());
        assertFalse(refused.getMessage().contains("Take that"), "the partner's own text is not taken");

        for (var answer : List.of(
                new Object[] {400, "{\"code\": \"B-005\"}"},
                new Object[] {409, "{\"code\": \"X-999\"}"},
                new Object[] {500, "{\"code\": \"X-092\"}"},
                new Object[] {409, "not JSON"},
                new Object[] {403, "{\"code\": \"X-041\"}"},
                new Object[] {409, "{\"code\": \"X-032\"}"},
                new Object[] {404, ""})) {
            assertFalse(
                    answering((int) answer[0], (String) answer[1], Partner::postMention), answer[0] + " " + answer[1]);
        }
        assertTrue(answering(204, "", Partner::postMention));
    }

    /** A typed read and a delete without a body take the same way as a post. */
    @Test
    void readsAndDeletesPassARefusalThroughToo() throws Exception {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> answering(409, "{\"code\": \"X-092\"}", partner -> partner.http()
                        .get(
                                partner.host(),
                                RemoteFederationRoutes.VERSION_PING.at(),
                                UUID.randomUUID(),
                                1,
                                RemoteFederationRoutes.VersionPingResponse.class)));
        assertEquals(FederationRefusal.LENDING_STEP_NOT_ALLOWED, refused.refusal());
        assertNull(answering(200, "not JSON", partner -> partner.http()
                .get(
                        partner.host(),
                        RemoteFederationRoutes.VERSION_PING.at(),
                        UUID.randomUUID(),
                        1,
                        RemoteFederationRoutes.VersionPingResponse.class)));
        Boolean deleted = answering(204, "", partner -> partner.http()
                .delete(partner.host(), RemoteBoardWebhookRoutes.MENTION.at(), UUID.randomUUID(), 1));
        assertTrue(deleted);
    }

    private record Partner(FederationHttpClient http, String host) {
        boolean postMention() {
            return http.post(host, RemoteBoardWebhookRoutes.MENTION.at(), "body", UUID.randomUUID(), 1);
        }
    }

    private static <T> T answering(int status, String body, Function<Partner, T> call) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            return call.apply(new Partner(
                    client(Duration.ofSeconds(5)),
                    "http://127.0.0.1:" + server.getAddress().getPort()));
        } finally {
            server.stop(0);
        }
    }

    private static FederationHttpClient client(Duration timeout) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = mock(StationKeyStore.class);
        when(keys.privateKey(1))
                .thenReturn(Optional.of(generator.generateKeyPair().getPrivate()));
        var stations = mock(StationRepository.class);
        when(stations.requireUid(1)).thenReturn(UUID.randomUUID());
        when(stations.findById(1)).thenReturn(Optional.empty());
        return new FederationHttpClient(
                new StationSigner(keys, new FederationSigningService()),
                stations,
                TestRemoteUrlValidator.permissiveOutbound(),
                () -> mock(FederationContractRefreshService.class),
                timeout);
    }
}
