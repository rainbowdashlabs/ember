/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryCallbackMessage;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryInfoResponse;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryPingMessage;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryStationsResponse;
import dev.chojo.ember.feature.discovery.service.DiscoveryKeyService;
import dev.chojo.ember.feature.discovery.service.DiscoveryPingService;
import dev.chojo.ember.feature.discovery.service.DiscoverySettingsService;
import dev.chojo.ember.feature.discovery.service.DiscoverySigningService;
import dev.chojo.ember.feature.discovery.service.DiscoveryStationProjectionService;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federationgroup.service.HostedGroupCards;
import dev.chojo.ember.lifecycle.SerialLane;
import dev.chojo.ember.lifecycle.TaskScheduler;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Public, anonymous-internet endpoints exposed by every Ember instance.
 *
 * <ul>
 *   <li>{@code GET /public/discovery/info} - cheap metadata probe (§6.0).</li>
 *   <li>{@code GET /public/discovery/stations} - {@code PUBLIC}-scoped station cards (§6.1), with the cards
 *       of the {@code PUBLIC} federation groups this instance hosts.</li>
 *   <li>{@code POST /discovery/ping} - receive a signed ping; answers 204 and handles it on a lane,
 *       one ping at a time, so a flood of pings queues rather than fanning out.</li>
 *   <li>{@code POST /discovery/peers} - receive a signed callback for one of our outbound
 *       pings.</li>
 * </ul>
 *
 * <p>The signing service is injected only so it is bound eagerly; the ping service is what uses it.
 */
@Singleton
public class PublicDiscoveryRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(PublicDiscoveryRoutes.class);

    /** How many received pings may wait for handling; the ones beyond are answered and dropped. */
    private static final int INBOUND_CAPACITY = 1_000;

    private final DiscoveryKeyService keyService;
    private final DiscoveryPingService pingService;
    private final DiscoverySettingsService settingsService;
    private final DiscoveryStationProjectionService projectionService;
    private final HostedGroupCards groupCards;
    private final SerialLane inboundLane;

    @Inject
    public PublicDiscoveryRoutes(
            DiscoveryKeyService keyService,
            DiscoveryPingService pingService,
            DiscoverySettingsService settingsService,
            DiscoverySigningService signingService,
            DiscoveryStationProjectionService projectionService,
            HostedGroupCards groupCards,
            TaskScheduler scheduler) {
        this.inboundLane = scheduler.lane("discovery-inbound", INBOUND_CAPACITY);
        this.keyService = keyService;
        this.pingService = pingService;
        this.settingsService = settingsService;
        this.projectionService = projectionService;
        this.groupCards = groupCards;
        @SuppressWarnings("unused")
        var eagerlyBound = signingService;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/public/discovery/info", this::getInfo);
        routes.get(prefix + "/public/discovery/stations", this::getStations);
        routes.post(prefix + "/discovery/ping", this::receivePing);
        routes.post(prefix + "/discovery/peers", this::receiveCallback);
    }

    @OpenApi(
            path = "/api/v1/public/discovery/info",
            methods = HttpMethod.GET,
            summary = "Get this instance's discovery metadata",
            tags = {"Discovery"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = DiscoveryInfoResponse.class)))
    private void getInfo(Context ctx) {
        var response = new DiscoveryInfoResponse(
                pingService.selfBaseUrl(),
                keyService.instanceId(),
                keyService.publicKeyBase64(),
                FederationContractVersions.current().core(),
                settingsService.isEnabled());
        ctx.header("Cache-Control", "public, max-age=60");
        ctx.json(response);
    }

    @OpenApi(
            path = "/api/v1/public/discovery/stations",
            methods = HttpMethod.GET,
            summary = "List the station and federation group cards this instance publishes",
            tags = {"Discovery"},
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = DiscoveryStationsResponse.class)),
                @OpenApiResponse(status = "503")
            })
    private void getStations(Context ctx) {
        if (!settingsService.isEnabled()) {
            ctx.status(HttpStatus.SERVICE_UNAVAILABLE);
            return;
        }
        var response = new DiscoveryStationsResponse(
                pingService.selfIdentity(), projectionService.publicCards(), groupCards.publicCards());
        ctx.header("Cache-Control", "public, max-age=300");
        ctx.json(response);
    }

    /**
     * Takes a peer's ping off the request thread and always answers 204: the peer is never kept
     * waiting while its signature is checked and this instance's peer list is compiled.
     */
    @OpenApi(
            path = "/api/v1/discovery/ping",
            methods = HttpMethod.POST,
            summary = "Receive a signed discovery ping from a peer",
            tags = {"Discovery"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DiscoveryPingMessage.class)),
            responses = {@OpenApiResponse(status = "204"), @OpenApiResponse(status = "400")})
    private void receivePing(Context ctx) {
        String body = ctx.body();
        String signature = ctx.header(DiscoverySigningService.SIGNATURE_HEADER);
        DiscoveryPingMessage message;
        try {
            message = ctx.bodyAsClass(DiscoveryPingMessage.class);
        } catch (Exception e) {
            ctx.status(HttpStatus.BAD_REQUEST);
            return;
        }
        inboundLane.submit(() -> {
            try {
                pingService.handleInboundPing(body, message, signature);
            } catch (Exception e) {
                log.debug("Inbound ping handling failed: {}", e.getMessage());
            }
        });
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * Handles a peer's callback on the request thread, since it only updates local state and fans
     * out to no further network calls.
     */
    @OpenApi(
            path = "/api/v1/discovery/peers",
            methods = HttpMethod.POST,
            summary = "Receive a peer's signed answer to one of this instance's pings",
            tags = {"Discovery"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = DiscoveryCallbackMessage.class)),
            responses = {@OpenApiResponse(status = "204"), @OpenApiResponse(status = "400")})
    private void receiveCallback(Context ctx) {
        String body = ctx.body();
        String signature = ctx.header(DiscoverySigningService.SIGNATURE_HEADER);
        DiscoveryCallbackMessage message;
        try {
            message = ctx.bodyAsClass(DiscoveryCallbackMessage.class);
        } catch (Exception e) {
            ctx.status(HttpStatus.BAD_REQUEST);
            return;
        }
        boolean accepted = pingService.handleCallback(body, message, signature);
        ctx.status(accepted ? HttpStatus.NO_CONTENT : HttpStatus.BAD_REQUEST);
    }
}
