/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.route;

import dev.chojo.ember.api.FederationHeaders;
import dev.chojo.ember.api.FederationSession;
import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.BodyRefusal;
import dev.chojo.ember.feature.federation.contract.Acting;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.transport.FederationBodies;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceUpload;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import io.javalin.router.JavalinDefaultRoutingApi;
import io.javalin.testtools.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Federation requests carry files inside their bodies, so a body past the megabyte every other route reads
 * arrives there, read once through a bounded stream, and only a body past the federation limit is refused. Every
 * other route still stops at the megabyte, a chunked body included.
 */
class FederationBodyLimitTest {
    private static final UUID ASKING = UUID.fromString("00000000-0000-0000-0000-000000000098");
    private static final FederationPartner PARTNER = new FederationPartner(
            7,
            3,
            ASKING,
            null,
            null,
            null,
            FederationPartner.FederationStatus.ACTIVE,
            null,
            Instant.EPOCH,
            Instant.EPOCH,
            "https://asking.example",
            "Asking");
    private static final String UPLOAD =
            PREFIX + "/remote/finance/accounts/00000000-0000-0000-0000-000000000001/invoices";
    private static final int MEGABYTE = 1024 * 1024;

    private final List<Integer> received = new CopyOnWriteArrayList<>();
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        received.clear();
        var endpoints = new FederationEndpoints(
                Set.of(registry -> RemoteFinanceRoutes.CONTRACT.forEach(
                        endpoint -> registry.serve(endpoint, (partner, params, body) -> {
                            if (body instanceof Acting<?> acting && acting.body() instanceof RemoteInvoiceUpload upload)
                                received.add(upload.data().length());
                            return null;
                        }))),
                mock(ModuleAvailability.class));
        harness = RouteHarness.serving(new RemoteFinanceRoutes(endpoints), new EchoRoutes());
    }

    @Test
    void aFederationBodyAboveAMegabyteArrives() {
        var partner = harness.asPartner(new FederationSession(PARTNER, ASKING));

        var answer = harness.request(client -> client.post(UPLOAD, body(upload(2 * MEGABYTE)), signed(partner)));

        assertTrue(
                answer.code() < 300,
                () -> "answered " + answer.code() + " " + answer.body().string());
        assertEquals(List.of(2 * MEGABYTE), received);
    }

    @Test
    void aFederationBodyAboveTheLimitIsRefused() {
        var partner = harness.asPartner(new FederationSession(PARTNER, ASKING));

        var answer = harness.request(
                client -> client.post(UPLOAD, body(upload(FederationBodies.MAX_BYTES + MEGABYTE)), signed(partner)));

        assertEquals(413, answer.code());
        assertEquals(BodyRefusal.BODY_TOO_LARGE, refusalOf(answer));
        assertTrue(received.isEmpty());
    }

    @Test
    void aChunkedBodyOnAnotherRouteStopsAtTheMegabyte() {
        var session = harness.as(TestSessions.member(1, StationPermission.LOGIN));
        byte[] json = ("{\"text\":\"" + "a".repeat(2 * MEGABYTE) + "\"}").getBytes(StandardCharsets.UTF_8);
        var chunked = HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(json));

        var answer = harness.request(client -> client.request(PREFIX + "/test/echo", request -> {
            session.accept(request);
            request.header("Content-Type", "application/json");
            request.post(chunked);
        }));

        assertEquals(413, answer.code());
    }

    /** The partner's request decoration with the finance surface this instance speaks. */
    private static Consumer<Request.Builder> signed(Consumer<Request.Builder> partner) {
        return request -> {
            partner.accept(request);
            request.header(
                    FederationHeaders.HEADER_SURFACE,
                    FederationContractVersions.current().featureHash(CapabilityType.FINANCE_SHARE));
        };
    }

    private static String upload(int dataLength) {
        return """
                {"actor":{"memberUid":"00000000-0000-0000-0000-000000000005","displayName":"Wolf"},"body":{\
                "fileName":"beleg.pdf","mimeType":"application/pdf","data":"%s","title":null,"direction":"INCOMING"}}""".formatted("A".repeat(dataLength));
    }

    /** A route reading an ordinary JSON body, the way every route outside the federation does. */
    private static final class EchoRoutes implements Routes {
        @Override
        public void register(JavalinDefaultRoutingApi routes, String prefix) {
            routes.post(
                    prefix + "/test/echo",
                    ctx -> ctx.json(Map.of("length", ctx.bodyAsClass(Map.class).size())),
                    StationPermission.LOGIN);
        }
    }
}
