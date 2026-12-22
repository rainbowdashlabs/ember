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
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.QuestionAgentRequest;
import dev.chojo.ember.feature.agent.service.QuestionAgentService;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Starting the question agent over HTTP needs its permission and answers with the run. */
class QuestionAgentRoutesTest {
    private static final int STATION = 4;

    private final QuestionAgentService questions = mock(QuestionAgentService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuestionAgentRoutes(questions));

    @Test
    void aMemberWithThePermissionStartsARun() {
        var run = new AgentRun(
                11,
                STATION,
                TestSessions.MEMBER_ID,
                AgentToolset.QUESTIONS,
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
        when(questions.start(any(), any())).thenReturn(run);

        harness.run((server, client) -> {
            var answer = client.post(
                    PREFIX + "/agent/questions",
                    body("""
                            {"catalogId": 5, "topic": "Leitern", "documents": ["wiki:3"], "count": 4,
                             "types": ["ORDERING"], "generalKnowledge": false, "vendor": "CLAUDE"}"""),
                    harness.as(TestSessions.member(STATION, StationPermission.AI_AGENT_QUESTIONS)));
            assertEquals(201, answer.code());
            assertEquals(11, json(answer).get("id").asInt());
        });

        var captor = ArgumentCaptor.forClass(QuestionAgentRequest.class);
        verify(questions).start(any(), captor.capture());
        assertEquals(List.of(QuizQuestionType.ORDERING), captor.getValue().types());
        assertEquals(List.of("wiki:3"), captor.getValue().documents());
    }

    @Test
    void theAgentNeedsTheQuizAndTheWiki() {
        for (var off : List.of(StationModule.QUIZ, StationModule.KNOWLEDGE_BASE)) {
            var gated = RouteHarness.serving(new QuestionAgentRoutes(questions)).withModulesOff(off);
            gated.run((server, client) -> assertEquals(
                    GeneralRefusal.MODULE_SWITCHED_OFF,
                    refusalOf(client.post(
                            PREFIX + "/agent/questions",
                            body("{\"catalogId\": 5, \"topic\": \"x\", \"vendor\": \"CLAUDE\"}"),
                            gated.as(TestSessions.member(STATION, StationPermission.AI_AGENT_QUESTIONS)))),
                    off.name()));
        }

        verifyNoInteractions(questions);
    }

    @Test
    void aMemberWithoutThePermissionIsRefused() {
        harness.run((server, client) -> assertEquals(
                403,
                client.post(
                                PREFIX + "/agent/questions",
                                body("{\"catalogId\": 5, \"topic\": \"x\", \"vendor\": \"CLAUDE\"}"),
                                harness.as(TestSessions.member(STATION)))
                        .code()));

        verifyNoInteractions(questions);
    }
}
