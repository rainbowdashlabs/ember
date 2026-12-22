/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.MovableClock;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.util.Json;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentRuntimeTest {
    private static final int STATION = 7;
    private static final AgentLimits LIMITS = new AgentLimits(5, 100, 40, Duration.ofMinutes(10));

    private StationService stations;
    private MovableClock clock;
    private final ScriptedChatModel model = new ScriptedChatModel();
    private final RecordingTrace trace = new RecordingTrace();
    private final AgentRunControl control = new AgentRunControl();

    @BeforeEach
    void setUp() {
        stations = mock(StationService.class);
        when(stations.isModuleEnabled(anyInt(), any())).thenReturn(true);
        clock = new MovableClock(Instant.parse("2026-12-22T10:00:00Z"));
    }

    private AgentRuntime runtime(AgentTool... tools) {
        return new AgentRuntime(new AgentToolRegistry(Set.of(tools), stations), () -> LIMITS, clock);
    }

    private static AgentContext context(StationPermission... permissions) {
        return new AgentContext(
                StationSession.of(TestSessions.member(STATION, permissions)), "de", LIMITS.newReadBudget());
    }

    private static AgentTask task(String... tools) {
        return new AgentTask("system", "user", List.of(tools));
    }

    @Test
    void finishEndsTheRunWithTheModelsSummary() {
        model.finishes("all done");

        var result = runtime().run(task(), context(), model, trace, control);

        assertEquals(AgentRunStatus.FINISHED, result.status());
        assertEquals("all done", result.summary());
        assertEquals(List.of(AgentStepKind.TOOL_CALL, AgentStepKind.TOOL_RESULT), trace.kinds());
        assertEquals(100, trace.inputTokens());
        assertEquals(20, trace.outputTokens());
    }

    @Test
    void aToolsAnswerIsHandedBackToTheModel() {
        model.calls("echo", "{\"text\":\"hello\"}").finishes("ok");

        runtime(new EchoTool()).run(task("echo"), context(), model, trace, control);

        var second = model.requests().get(1).messages();
        var answer = (ToolExecutionResultMessage) second.getLast();
        assertEquals("echo: hello", answer.text());
        assertEquals("hello", trace.steps().get(1).details().path("echoed").asString());
        var offered = model.requests().getFirst().toolSpecifications().stream()
                .map(spec -> spec.name())
                .toList();
        assertEquals(List.of("echo", "finish"), offered);
    }

    @Test
    void aToolTheMemberMayNotUseIsNeitherOfferedNorRun() {
        model.calls("guarded", "{}").finishes("ok");

        var result = runtime(new GuardedTool()).run(task("guarded"), context(), model, trace, control);

        assertEquals(AgentRunStatus.FINISHED, result.status());
        var offered = model.requests().getFirst().toolSpecifications().stream()
                .map(spec -> spec.name())
                .toList();
        assertEquals(List.of("finish"), offered);
        assertEquals(AgentStepKind.ERROR, trace.steps().get(1).kind());
    }

    @Test
    void aToolIsOfferedToAMemberHoldingItsPermission() {
        model.calls("guarded", "{}").finishes("ok");

        runtime(new GuardedTool())
                .run(task("guarded"), context(StationPermission.TEST_CATALOG_EDIT), model, trace, control);

        assertEquals(AgentStepKind.TOOL_RESULT, trace.steps().get(1).kind());
    }

    @Test
    void aToolOfAModuleTheStationDoesNotRunIsNotOffered() {
        when(stations.isModuleEnabled(eq(STATION), eq(StationModule.QUIZ))).thenReturn(false);
        model.finishes("ok");

        runtime(new GuardedTool())
                .run(task("guarded"), context(StationPermission.TEST_CATALOG_EDIT), model, trace, control);

        assertEquals(1, model.requests().getFirst().toolSpecifications().size());
    }

    @Test
    void argumentsThatAreNoJsonAreRefusedAndTheRunGoesOn() {
        model.calls("echo", "{not json").finishes("ok");

        var result = runtime(new EchoTool()).run(task("echo"), context(), model, trace, control);

        assertEquals(AgentRunStatus.FINISHED, result.status());
        assertEquals(AgentStepKind.ERROR, trace.steps().get(1).kind());
        var answer =
                (ToolExecutionResultMessage) model.requests().get(1).messages().getLast();
        assertTrue(answer.text().startsWith("The arguments are not valid JSON"));
    }

    @Test
    void blankArgumentsAreReadAsNone() {
        model.calls("echo", " ").finishes("ok");

        runtime(new EchoTool()).run(task("echo"), context(), model, trace, control);

        var answer =
                (ToolExecutionResultMessage) model.requests().get(1).messages().getLast();
        assertEquals("echo: ", answer.text());
    }

    @Test
    void aToolNamedTwiceByTheToolsetIsOfferedOnce() {
        model.finishes("ok");

        runtime(new EchoTool()).run(task("echo", "echo", "finish"), context(), model, trace, control);

        assertEquals(2, model.requests().getFirst().toolSpecifications().size());
    }

    @Test
    void argumentsThatAreNoObjectAreRefused() {
        model.calls("echo", "[1]").finishes("ok");

        runtime(new EchoTool()).run(task("echo"), context(), model, trace, control);

        var answer =
                (ToolExecutionResultMessage) model.requests().get(1).messages().getLast();
        assertEquals("The arguments have to be a JSON object.", answer.text());
    }

    @Test
    void aRefusalOfAToolIsHandedToTheModel() {
        model.calls("refusing", "{}").finishes("ok");

        runtime(new ScriptTool("refusing", (_, _) -> {
                    throw QuizRefusal.AI_GENERATION_NOT_HERE.raise();
                }))
                .run(task("refusing"), context(), model, trace, control);

        var answer =
                (ToolExecutionResultMessage) model.requests().get(1).messages().getLast();
        assertTrue(answer.text().startsWith("Refused: "));
    }

    @Test
    void aFailingToolIsReportedWithoutItsInternals() {
        model.calls("broken", "{}").finishes("ok");

        runtime(new ScriptTool("broken", (_, _) -> {
                    throw new IllegalStateException("secret internals");
                }))
                .run(task("broken"), context(), model, trace, control);

        var answer =
                (ToolExecutionResultMessage) model.requests().get(1).messages().getLast();
        assertEquals("The tool failed. Try something else.", answer.text());
    }

    @Test
    void theTurnLimitCutsTheRunShort() {
        for (int i = 0; i < LIMITS.maxTurns(); i++) model.calls("echo", "{\"text\":\"again\"}");

        var result = runtime(new EchoTool()).run(task("echo"), context(), model, trace, control);

        assertEquals(AgentRunStatus.CUT_SHORT, result.status());
        assertEquals(Set.of(AgentLimit.TURNS), result.limits());
        assertEquals(LIMITS.maxTurns(), model.requests().size());
    }

    @Test
    void theTimeLimitCutsTheRunShort() {
        model.calls("slow", "{}");

        var result = runtime(new ScriptTool("slow", (_, _) -> {
                    clock.advance(Duration.ofMinutes(11));
                    return ToolOutcome.result("done", Json.MAPPER.createObjectNode());
                }))
                .run(task("slow"), context(), model, trace, control);

        assertEquals(AgentRunStatus.CUT_SHORT, result.status());
        assertEquals(Set.of(AgentLimit.TIME), result.limits());
    }

    @Test
    void aStoppedRunAsksTheModelNothingMore() {
        control.stop();

        var result = runtime().run(task(), context(), model, trace, control);

        assertEquals(AgentRunStatus.STOPPED, result.status());
        assertTrue(model.requests().isEmpty());
    }

    @Test
    void aStopBetweenToolCallsRunsNoFurtherTool() {
        model.calls("stopping", "{}");

        var result = runtime(new ScriptTool("stopping", (_, _) -> {
                    control.stop();
                    return ToolOutcome.result("ok", Json.MAPPER.createObjectNode());
                }))
                .run(task("stopping"), context(), model, trace, control);

        assertEquals(AgentRunStatus.STOPPED, result.status());
        assertEquals(1, model.requests().size());
    }

    @Test
    void aFailingModelFailsTheRun() {
        model.fails("vendor unreachable");

        var result = runtime().run(task(), context(), model, trace, control);

        assertEquals(AgentRunStatus.FAILED, result.status());
        assertEquals(AgentStepKind.ERROR, trace.steps().getFirst().kind());
        assertEquals(
                "vendor unreachable",
                trace.steps().getFirst().details().path("model").asString());
    }

    @Test
    void repliesWithoutToolsAreRemindedThenEndTheRun() {
        model.says("thinking").says("still thinking").says("this is my answer");

        var result = runtime().run(task(), context(), model, trace, control);

        assertEquals(AgentRunStatus.FINISHED, result.status());
        assertEquals("this is my answer", result.summary());
        assertEquals(List.of(AgentStepKind.THOUGHT, AgentStepKind.THOUGHT, AgentStepKind.THOUGHT), trace.kinds());
    }

    @Test
    void readingPastTheBudgetIsRecordedAsAReachedLimit() {
        model.calls("reader", "{}").finishes("read what I could");

        var result = runtime(new ScriptTool("reader", (context, _) -> {
                    context.readBudget().take(40);
                    context.readBudget().take(40);
                    context.readBudget().take(40);
                    return ToolOutcome.result("read", Json.MAPPER.createObjectNode());
                }))
                .run(task("reader"), context(), model, trace, control);

        assertEquals(AgentRunStatus.FINISHED, result.status());
        assertEquals(Set.of(AgentLimit.READING), result.limits());
    }

    @Test
    void aToolNamedTwiceIsRefusedAtStartup() {
        var thrown = assertThrows(
                IllegalStateException.class,
                () -> new AgentToolRegistry(
                        Set.of(new EchoTool(), new ScriptTool("finish", (_, _) -> null)), stations));
        assertTrue(thrown.getMessage().contains("finish"));
    }

    @Test
    void aToolNameOutsideTheConventionIsRefusedAtStartup() {
        assertThrows(
                IllegalStateException.class,
                () -> new AgentToolRegistry(Set.of(new ScriptTool("Bad-Name", (_, _) -> null)), stations));
    }

    /** Answers with the text it was handed. */
    private static final class EchoTool extends ScriptTool {
        EchoTool() {
            super("echo", (_, arguments) -> {
                String text = arguments.path("text").asString("");
                return ToolOutcome.result(
                        "echo: " + text, Json.MAPPER.createObjectNode().put("echoed", text));
            });
        }
    }

    /** Needs the permission to edit catalogs and the quiz module. */
    private static final class GuardedTool extends ScriptTool {
        GuardedTool() {
            super("guarded", (_, _) -> ToolOutcome.result("guarded", Json.MAPPER.createObjectNode()));
        }

        @Override
        public Optional<StationPermission> permission() {
            return Optional.of(StationPermission.TEST_CATALOG_EDIT);
        }

        @Override
        public Set<StationModule> modules() {
            return Set.of(StationModule.QUIZ);
        }
    }

    /** A tool whose answer a test writes. */
    private static class ScriptTool implements AgentTool {
        private final String name;
        private final BiFunction<AgentContext, JsonNode, ToolOutcome> answer;

        ScriptTool(String name, BiFunction<AgentContext, JsonNode, ToolOutcome> answer) {
            this.name = name;
            this.answer = answer;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String description() {
            return "A tool of the test";
        }

        @Override
        public JsonObjectSchema parameters() {
            return JsonObjectSchema.builder().build();
        }

        @Override
        public Optional<StationPermission> permission() {
            return Optional.empty();
        }

        @Override
        public Set<StationModule> modules() {
            return Set.of();
        }

        @Override
        public boolean writes() {
            return false;
        }

        @Override
        public ToolOutcome run(AgentContext context, JsonNode arguments) {
            return answer.apply(context, arguments);
        }
    }
}
