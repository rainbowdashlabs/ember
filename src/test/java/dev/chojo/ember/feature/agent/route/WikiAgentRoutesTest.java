/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.WikiAgentRequest;
import dev.chojo.ember.feature.agent.service.AgentConventionService;
import dev.chojo.ember.feature.agent.service.AgentConventionService.Convention;
import dev.chojo.ember.feature.agent.service.WikiAgentService;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Starting the wiki writer and reading and setting its default convention over HTTP, each behind its permission. */
class WikiAgentRoutesTest {
    private static final int STATION = 4;

    private final WikiAgentService wiki = mock(WikiAgentService.class);
    private final AgentConventionService conventions = mock(AgentConventionService.class);
    private final RouteHarness harness = RouteHarness.serving(new WikiAgentRoutes(wiki, conventions));

    @Test
    void aMemberWithThePermissionStartsARun() {
        var run = new AgentRun(
                12,
                STATION,
                TestSessions.MEMBER_ID,
                AgentToolset.WIKI,
                Json.MAPPER.createObjectNode(),
                AiVendor.CLAUDE,
                "m",
                AgentRunStatus.RUNNING,
                Set.of(),
                "",
                0,
                0,
                Instant.now(),
                null);
        when(wiki.start(any(), any())).thenReturn(run);

        harness.run((server, client) -> {
            var answer = client.post(
                    PREFIX + "/agent/wiki",
                    body(
                            "{\"topic\": \"Hydranten\", \"folderId\": 3, \"convention\": \"wiki:9\", \"vendor\": \"CLAUDE\"}"),
                    harness.as(TestSessions.member(STATION, StationPermission.AI_AGENT_WIKI)));
            assertEquals(201, answer.code());
            assertEquals(12, json(answer).get("id").asInt());
        });

        var captor = ArgumentCaptor.forClass(WikiAgentRequest.class);
        verify(wiki).start(any(), captor.capture());
        assertEquals(3, captor.getValue().folderId());
        assertEquals("wiki:9", captor.getValue().convention());
    }

    @Test
    void theDefaultConventionIsReadByAgentUsersAndSetByWikiManagers() {
        when(conventions.defaultFor(any(), eq(AgentToolset.WIKI))).thenReturn(Optional.empty());
        when(conventions.set(any(), eq(AgentToolset.WIKI), eq("wiki:9")))
                .thenReturn(Optional.of(new Convention("wiki:9", "Schreibregeln")));

        harness.run((server, client) -> {
            var read = json(client.get(
                    PREFIX + "/agent/conventions/wiki",
                    harness.as(TestSessions.member(STATION, StationPermission.AI_AGENT_WIKI))));
            assertTrue(read.get("ref").isNull());
            var set = json(client.put(
                    PREFIX + "/agent/conventions/wiki",
                    body("{\"ref\": \"wiki:9\"}"),
                    harness.as(TestSessions.member(STATION, StationPermission.KNOWLEDGE_MANAGER))));
            assertEquals("Schreibregeln", set.get("title").asString());
        });
    }

    @Test
    void aMemberWithoutThePermissionsIsRefused() {
        harness.run((server, client) -> {
            assertEquals(
                    403,
                    client.post(
                                    PREFIX + "/agent/wiki",
                                    body("{\"topic\": \"x\", \"vendor\": \"CLAUDE\"}"),
                                    harness.as(TestSessions.member(STATION, StationPermission.KNOWLEDGE_EDIT)))
                            .code());
            assertEquals(
                    403,
                    client.put(
                                    PREFIX + "/agent/conventions/wiki",
                                    body("{\"ref\": \"wiki:9\"}"),
                                    harness.as(TestSessions.member(STATION, StationPermission.AI_AGENT_WIKI)))
                            .code());
        });

        verifyNoInteractions(wiki, conventions);
    }
}
