/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.protocol.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.protocol.entity.TestProtocol;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService;
import dev.chojo.ember.feature.protocol.service.TestProtocolExaminerService;
import dev.chojo.ember.feature.protocol.service.TestProtocolGuards;
import dev.chojo.ember.feature.protocol.service.TestProtocolPdfService;
import dev.chojo.ember.feature.protocol.service.TestProtocolRunService;
import dev.chojo.ember.feature.protocol.service.TestProtocolService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Sharing a protocol with the station's federation partners, over HTTP.
 */
class TestProtocolSharingRoutesTest {
    private static final int STATION = 3;
    private static final TestProtocol PROTOCOL = new TestProtocol(1, STATION, "Knoten", "", 70, null, null);

    private TestProtocolService protocols;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        protocols = mock(TestProtocolService.class);
        when(protocols.findProtocol(1)).thenReturn(Optional.of(PROTOCOL));
        when(protocols.findSharedProtocolIds(STATION)).thenReturn(List.of(1));
        harness = RouteHarness.serving(new TestProtocolRoutes(
                protocols,
                new TestProtocolGuards(protocols),
                mock(TestProtocolPdfService.class),
                mock(TestProtocolRunService.class),
                mock(TestProtocolEvaluationService.class),
                mock(TestProtocolExaminerService.class)));
    }

    @Test
    void aSharerSharesAProtocolOfTheStation() {
        harness.run((server, client) -> {
            var sharer = harness.as(TestSessions.member(STATION, StationPermission.PROTOCOL_SHARE));
            assertEquals(
                    204,
                    client.put(PREFIX + "/protocols/1/sharing", body("{\"shared\": true}"), sharer)
                            .code());
            var listed = client.get(PREFIX + "/protocols/sharing", sharer);
            assertEquals(200, listed.code());
            assertTrue(listed.body().string().contains("\"protocolIds\":[1]"));
        });

        verify(protocols).setShared(STATION, 1, true, null, null, null);
    }

    @Test
    void sharingNeedsTheRightToShare() {
        harness.run((server, client) -> {
            var configurer = harness.as(TestSessions.member(STATION, StationPermission.PROTOCOL_CONFIGURE));
            assertEquals(
                    403,
                    client.put(PREFIX + "/protocols/1/sharing", body("{\"shared\": true}"), configurer)
                            .code());
        });

        verify(protocols, never()).setShared(anyInt(), anyInt(), anyBoolean(), any(), any(), any());
    }

    @Test
    void aProtocolOfAnotherStationIsNotShared() {
        harness.run((server, client) -> {
            var foreign = harness.as(TestSessions.member(9, StationPermission.PROTOCOL_SHARE));
            assertEquals(
                    404,
                    client.put(PREFIX + "/protocols/1/sharing", body("{\"shared\": true}"), foreign)
                            .code());
        });

        verify(protocols, never()).setShared(anyInt(), anyInt(), anyBoolean(), any(), any(), any());
    }

    @Test
    void aProtocolIsSharedWithTheGroupsGivenAndAGroupNotJoinedIsRefused() {
        var joined = UUID.randomUUID();
        var foreign = UUID.randomUUID();
        doThrow(FederationRefusal.SHARE_GROUP_NOT_JOINED.raise())
                .when(protocols)
                .setShared(eq(STATION), eq(1), eq(true), eq(ShareScope.SPECIFIC), any(), eq(List.of(foreign)));

        harness.run((server, client) -> {
            var sharer = harness.as(TestSessions.member(STATION, StationPermission.PROTOCOL_SHARE));
            assertEquals(
                    204,
                    client.put(PREFIX + "/protocols/1/sharing", groupsBody(joined), sharer)
                            .code());
            assertEquals(
                    FederationRefusal.SHARE_GROUP_NOT_JOINED,
                    refusalOf(client.put(PREFIX + "/protocols/1/sharing", groupsBody(foreign), sharer)));
        });

        verify(protocols).setShared(STATION, 1, true, ShareScope.SPECIFIC, List.of(4), List.of(joined));
    }

    private static JsonNode groupsBody(UUID group) {
        return body(
                "{\"shared\": true, \"scope\": \"SPECIFIC\", \"partnerIds\": [4], \"groupUids\": [\"" + group + "\"]}");
    }
}
