/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.agent.entity.AgentAction;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.service.AgentActionService;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.Instant;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Confirming and rejecting a change of a run over HTTP, with and without the member's edit. */
class AgentActionRoutesTest {
    private static final int STATION = 4;
    private static final Instant DECIDED = Instant.parse("2026-12-22T10:00:00Z");

    private final AgentActionService actions = mock(AgentActionService.class);
    private final RouteHarness harness = RouteHarness.serving(new AgentActionRoutes(actions));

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
        when(actions.confirm(any(), eq(9), eq(3), isNull()))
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
        when(actions.confirm(any(), eq(9), eq(3), eq(edited))).thenReturn(decided(AgentActionState.CONFIRMED, edited));

        harness.run((server, client) -> {
            var confirmed = json(client.post(
                    PREFIX + "/agent/runs/9/actions/3/confirm",
                    "{\"payload\":{\"text\":\"Schläuche\"}}",
                    harness.as(TestSessions.member(STATION))));
            assertEquals("Schläuche", confirmed.get("payload").get("text").asString());
        });

        verify(actions).confirm(any(), eq(9), eq(3), eq(edited));
    }

    @Test
    void aChangeIsRejected() {
        when(actions.reject(any(), eq(9), eq(3)))
                .thenReturn(decided(AgentActionState.REJECTED, Json.MAPPER.createObjectNode()));

        harness.run((server, client) -> {
            var rejected = json(client.post(
                    PREFIX + "/agent/runs/9/actions/3/reject", "", harness.as(TestSessions.member(STATION))));
            assertEquals("REJECTED", rejected.get("state").asString());
            assertEquals(3, rejected.get("position").asInt());
        });
    }
}
