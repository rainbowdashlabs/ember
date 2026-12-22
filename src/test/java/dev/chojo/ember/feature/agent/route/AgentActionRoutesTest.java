/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.AgentAction;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.service.AgentActionService;
import dev.chojo.ember.feature.agent.service.AgentRunService;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Confirming and rejecting a change of a run over HTTP: only in the caller's own run of their station, with and
 * without the member's edit.
 */
class AgentActionRoutesTest {
    private static final int STATION = 4;
    private static final Instant DECIDED = Instant.parse("2026-12-22T10:00:00Z");
    private static final AgentRun RUN = new AgentRun(
            9,
            STATION,
            TestSessions.MEMBER_ID,
            AgentToolset.WIKI,
            Json.MAPPER.createObjectNode(),
            AiVendor.CLAUDE,
            "m",
            AgentRunStatus.FINISHED,
            Set.of(),
            "",
            0,
            0,
            DECIDED,
            DECIDED);

    private final AgentRunService runs = mock(AgentRunService.class);
    private final AgentActionService actions = mock(AgentActionService.class);
    private final RouteHarness harness = RouteHarness.serving(new AgentActionRoutes(runs, actions));

    @BeforeEach
    void setUp() {
        when(runs.ownRun(STATION, TestSessions.MEMBER_ID, 9)).thenReturn(RUN);
    }

    private static AgentAction decided(AgentActionState state, JsonNode payload) {
        return new AgentAction(
                9,
                3,
                "write_note",
                payload,
                state,
                state == AgentActionState.CONFIRMED
                        ? Json.MAPPER.createObjectNode().put("noteId", 5)
                        : null,
                DECIDED);
    }

    @Test
    void aChangeIsConfirmedAsAskedFor() {
        when(actions.confirm(any(), eq(RUN), eq(3), isNull()))
                .thenReturn(decided(AgentActionState.CONFIRMED, Json.MAPPER.createObjectNode()));

        harness.run((server, client) -> {
            var confirmed = json(client.post(
                    PREFIX + "/agent/runs/9/actions/3/confirm", "", harness.as(TestSessions.member(STATION))));
            assertEquals("CONFIRMED", confirmed.get("state").asString());
            assertEquals(5, confirmed.get("result").get("noteId").asInt());
        });
    }

    @Test
    void anEditedChangeReachesTheService() {
        var edited = Json.MAPPER.createObjectNode().put("text", "Schläuche");
        when(actions.confirm(any(), eq(RUN), eq(3), eq(edited)))
                .thenReturn(decided(AgentActionState.CONFIRMED, edited));

        harness.run((server, client) -> {
            var confirmed = json(client.post(
                    PREFIX + "/agent/runs/9/actions/3/confirm",
                    "{\"payload\":{\"text\":\"Schläuche\"}}",
                    harness.as(TestSessions.member(STATION))));
            assertEquals("Schläuche", confirmed.get("payload").get("text").asString());
        });

        verify(actions).confirm(any(), eq(RUN), eq(3), eq(edited));
    }

    @Test
    void aChangeIsRejected() {
        when(actions.reject(RUN, 3)).thenReturn(decided(AgentActionState.REJECTED, Json.MAPPER.createObjectNode()));

        harness.run((server, client) -> {
            var rejected = json(client.post(
                    PREFIX + "/agent/runs/9/actions/3/reject", "", harness.as(TestSessions.member(STATION))));
            assertEquals("REJECTED", rejected.get("state").asString());
            assertEquals(3, rejected.get("position").asInt());
        });
    }

    @Test
    void aRunOfSomebodyElseIsNotHere() {
        when(runs.ownRun(STATION, TestSessions.MEMBER_ID, 10)).thenThrow(AgentRefusal.AGENT_RUN_NOT_HERE.raise());

        harness.run((server, client) -> {
            assertEquals(
                    AgentRefusal.AGENT_RUN_NOT_HERE,
                    refusalOf(client.post(
                            PREFIX + "/agent/runs/10/actions/3/confirm",
                            "",
                            harness.as(TestSessions.member(STATION)))));
            assertEquals(
                    AgentRefusal.AGENT_RUN_NOT_HERE,
                    refusalOf(client.post(
                            PREFIX + "/agent/runs/10/actions/3/reject", "", harness.as(TestSessions.member(STATION)))));
        });

        verifyNoInteractions(actions);
    }
}
