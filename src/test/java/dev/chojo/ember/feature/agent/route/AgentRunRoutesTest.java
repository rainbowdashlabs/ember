/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.agent.entity.AgentAction;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentRunView;
import dev.chojo.ember.feature.agent.entity.AgentStep;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.AgentUsage;
import dev.chojo.ember.feature.agent.service.AgentRunService;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A member's own runs over HTTP: listed, polled with the steps behind a position, and stopped. */
class AgentRunRoutesTest {
    private static final int STATION = 4;
    private static final Instant STARTED = Instant.parse("2026-12-22T10:00:00Z");
    private static final AgentRun RUN = new AgentRun(
            9,
            STATION,
            TestSessions.MEMBER_ID,
            AgentToolset.QUESTIONS,
            Json.MAPPER.createObjectNode().put("topic", "Atemschutz"),
            AiVendor.CLAUDE,
            "claude-test",
            AgentRunStatus.CUT_SHORT,
            Set.of(AgentLimit.TURNS),
            "",
            120,
            30,
            STARTED,
            STARTED.plusSeconds(60));

    private final AgentRunService runs = mock(AgentRunService.class);
    private final RouteHarness harness = RouteHarness.serving(new AgentRunRoutes(runs));

    @Test
    void theMembersRunsAreListed() {
        when(runs.list(TestSessions.MEMBER_ID)).thenReturn(List.of(RUN));

        harness.run((server, client) -> {
            var listed = json(client.get(PREFIX + "/agent/runs", harness.as(TestSessions.member(STATION))));
            assertEquals(9, listed.get(0).get("id").asInt());
            assertEquals("CUT_SHORT", listed.get(0).get("status").asString());
            assertEquals("TURNS", listed.get(0).get("limits").get(0).asString());
            assertEquals("CLAUDE", listed.get(0).get("vendor").asString());
        });
    }

    @Test
    void aRunIsPolledWithTheStepsBehindAPosition() {
        var step = new AgentStep(
                3,
                AgentStepKind.TOOL_RESULT,
                "wiki_search",
                Json.MAPPER.createObjectNode().put("hits", 8),
                STARTED);
        var action = new AgentAction(
                9,
                1,
                "wiki_draft_article",
                Json.MAPPER.createObjectNode().put("title", "Atemschutz"),
                AgentActionState.PENDING,
                null,
                null);
        when(runs.view(STATION, TestSessions.MEMBER_ID, 9, 2))
                .thenReturn(new AgentRunView(RUN, List.of(step), List.of(action)));

        harness.run((server, client) -> {
            var view = json(client.get(PREFIX + "/agent/runs/9?after=2", harness.as(TestSessions.member(STATION))));
            assertEquals("Atemschutz", view.get("input").get("topic").asString());
            assertEquals(3, view.get("steps").get(0).get("position").asInt());
            assertEquals(8, view.get("steps").get(0).get("details").get("hits").asInt());
            assertEquals(1, view.get("actions").get(0).get("position").asInt());
            assertEquals("PENDING", view.get("actions").get(0).get("state").asString());
            assertEquals(9, view.get("run").get("id").asInt());
        });
    }

    @Test
    void aPositionThatIsNoNumberIsRefused() {
        harness.run((server, client) -> assertEquals(
                GeneralRefusal.DOES_NOT_FIT,
                refusalOf(client.get(PREFIX + "/agent/runs/9?after=x", harness.as(TestSessions.member(STATION))))));
    }

    @Test
    void aRunIsStopped() {
        when(runs.stop(STATION, TestSessions.MEMBER_ID, 9)).thenReturn(RUN);

        harness.run((server, client) -> {
            var stopped =
                    json(client.post(PREFIX + "/agent/runs/9/stop", "", harness.as(TestSessions.member(STATION))));
            assertEquals(9, stopped.get("id").asInt());
        });

        verify(runs).stop(STATION, TestSessions.MEMBER_ID, 9);
    }

    @Test
    void theUsageIsForAdministrators() {
        when(runs.usage(STATION))
                .thenReturn(List.of(
                        new AgentUsage(LocalDate.of(2026, 12, 1), AgentToolset.WIKI, 11, "Eva Ort", 2, 1000, 200)));

        harness.run((server, client) -> {
            assertEquals(
                    403,
                    client.get(
                                    PREFIX + "/agent/usage",
                                    harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT)))
                            .code());
            var usage = json(client.get(
                    PREFIX + "/agent/usage",
                    harness.as(TestSessions.member(STATION, StationPermission.STATION_ADMINISTRATOR))));
            assertEquals(2, usage.get(0).get("runs").asInt());
            assertEquals("WIKI", usage.get(0).get("toolset").asString());
            assertEquals("Eva Ort", usage.get(0).get("memberName").asString());
        });
    }
}
