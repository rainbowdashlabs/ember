/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryIdentity;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryStationsResponse;
import dev.chojo.ember.feature.discovery.service.DiscoveryKeyService;
import dev.chojo.ember.feature.discovery.service.DiscoveryPingService;
import dev.chojo.ember.feature.discovery.service.DiscoverySettingsService;
import dev.chojo.ember.feature.discovery.service.DiscoverySigningService;
import dev.chojo.ember.feature.discovery.service.DiscoveryStationProjectionService;
import dev.chojo.ember.feature.federationgroup.service.HostedGroupCards;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.read;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The discovery answer an instance gives its peers: its public stations and, beside them, the public
 * federation groups it hosts.
 */
class PublicDiscoveryStationsRouteTest {
    private static final String STATIONS = PREFIX + "/public/discovery/stations";
    private static final DiscoveryGroupCard CARD = new DiscoveryGroupCard(
            "6f0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c",
            "Kreisverbund",
            "Alle Wehren",
            "https://here.example/api/v1/public/federation-groups/6f0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c/logo",
            5,
            List.of("EVENT_SHARE"),
            "REQUEST",
            "Wache Nord");

    private DiscoverySettingsService settings;
    private HostedGroupCards groupCards;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        settings = mock(DiscoverySettingsService.class);
        groupCards = mock(HostedGroupCards.class);
        var pings = mock(DiscoveryPingService.class);
        var projection = mock(DiscoveryStationProjectionService.class);
        when(pings.selfIdentity()).thenReturn(new DiscoveryIdentity("https://here.example", "here-key", "here"));
        when(projection.publicCards()).thenReturn(List.of());
        when(groupCards.publicCards()).thenReturn(List.of(CARD));
        harness = RouteHarness.serving(new PublicDiscoveryRoutes(
                mock(DiscoveryKeyService.class),
                pings,
                settings,
                mock(DiscoverySigningService.class),
                projection,
                groupCards,
                new TaskScheduler()));
    }

    @Test
    void thePublicGroupsHostedHereGoOutBesideTheStations() {
        when(settings.isEnabled()).thenReturn(true);

        var response = harness.request(client -> client.get(STATIONS));

        assertEquals(200, response.code());
        var answer = read(response, DiscoveryStationsResponse.class);
        assertTrue(answer.stations().isEmpty());
        assertEquals(List.of(CARD), answer.groups());
    }

    @Test
    void anAnswerWithoutGroupsReadsAsNone() {
        var older = RouteHarness.body("{\"instance\":{\"baseUrl\":\"https://old.example\"},\"stations\":[]}");

        var answer = Json.LENIENT.treeToValue(older, DiscoveryStationsResponse.class);

        assertTrue(answer.groups().isEmpty());
    }

    @Test
    void nothingIsPublishedWhileDiscoveryIsOff() {
        when(settings.isEnabled()).thenReturn(false);

        var response = harness.request(client -> client.get(STATIONS));

        assertEquals(503, response.code());
        verifyNoInteractions(groupCards);
    }
}
