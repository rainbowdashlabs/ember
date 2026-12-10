/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.knowledgebase.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Who a wiki entry is for, set over HTTP: the federation groups given reach the service. */
class KnowledgeBaseAudienceRouteTest {
    private static final int STATION = 3;

    private final KnowledgeBaseFederationService federation = mock(KnowledgeBaseFederationService.class);
    private final RouteHarness harness = RouteHarness.serving(
            new KnowledgeBaseAccessRoutes(mock(KnowledgeBaseService.class), mock(KbAccessService.class), federation));

    @Test
    void anEntryIsAimedAtTheGroupsGivenAndAGroupNotJoinedIsRefused() {
        var joined = UUID.randomUUID();
        var foreign = UUID.randomUUID();
        doThrow(FederationRefusal.SHARE_GROUP_NOT_JOINED.raise())
                .when(federation)
                .setAudience(
                        eq(STATION), eq(8), eq(null), eq(true), eq(ShareScope.SPECIFIC), any(), eq(List.of(foreign)));

        harness.run((server, client) -> {
            var sharer = harness.as(TestSessions.member(STATION, StationPermission.KNOWLEDGE_FEDERATE));
            assertEquals(
                    204,
                    client.put(PREFIX + "/kb/audiences", audience(7, joined), sharer)
                            .code());
            assertEquals(
                    FederationRefusal.SHARE_GROUP_NOT_JOINED,
                    refusalOf(client.put(PREFIX + "/kb/audiences", audience(8, foreign), sharer)));
        });

        verify(federation).setAudience(STATION, 7, null, true, ShareScope.SPECIFIC, List.of(4), List.of(joined));
    }

    private static JsonNode audience(int fileId, UUID group) {
        return body("{\"fileId\": " + fileId + ", \"shared\": true, \"everyStation\": false, \"partnerIds\": [4],"
                + " \"groupUids\": [\"" + group + "\"]}");
    }
}
