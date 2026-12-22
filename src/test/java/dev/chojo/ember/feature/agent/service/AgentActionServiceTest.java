/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.repository.AgentRunRepository;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.AgentLimits;
import dev.chojo.ember.feature.agent.runtime.AgentModel;
import dev.chojo.ember.feature.agent.runtime.AgentRuntime;
import dev.chojo.ember.feature.agent.runtime.AgentTask;
import dev.chojo.ember.feature.agent.runtime.AgentToolRegistry;
import dev.chojo.ember.feature.agent.runtime.ScriptedChatModel;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.agent.runtime.WriteTool;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.AiConnection;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentActionServiceTest extends RepositoryTestBase {
    private static final AgentRunRepository repository = new AgentRunRepository();
    private static Station station;
    private static int accountCounter;

    private final AiService ai = mock(AiService.class);
    private final AgentModel models = mock(AgentModel.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final List<Runnable> queued = new ArrayList<>();
    private final NoteTool tool = new NoteTool();
    private ScriptedChatModel model;
    private AgentRunService runs;
    private AgentActionService actions;

    @BeforeAll
    static void setupStation() {
        station = stationRepo.create("AgentActionServiceStation");
    }

    @BeforeEach
    void setUp() {
        model = new ScriptedChatModel();
        when(ai.connection(anyInt(), anyInt(), any(), any()))
                .thenReturn(Optional.of(new AiConnection(AiVendor.CLAUDE, "key", "claude-test")));
        when(models.open(any())).thenReturn(model);
        when(scheduler.background(anyString(), any())).thenAnswer(call -> {
            queued.add(call.getArgument(1));
            return true;
        });
        var registry = new AgentToolRegistry(Set.of(tool), mock(StationService.class));
        var runtime = new AgentRuntime(
                registry, () -> new AgentLimits(10, 1000, 500, Duration.ofMinutes(5)), Clock.systemUTC());
        runs = new AgentRunService(repository, runtime, models, ai, scheduler);
        actions = new AgentActionService(runs, repository, registry);
    }

    private static StationMember newMember() {
        var account = accountRepo.create("agent-action-" + (++accountCounter) + "@test.com", "Agent", "Aktion");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static StationSession allowed(StationMember member) {
        return stationSession(member, StationPermission.KNOWLEDGE_MANAGER);
    }

    /** Starts a run in which the model asks for one note and finishes, and works it through. */
    private AgentRun runAskingForANote(StationSession session) {
        model.calls(NoteTool.NAME, "{\"text\":\"Leitern prüfen\"}").finishes("asked for a note");
        var run = runs.start(
                session,
                new AgentStart(
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode(),
                        AiVendor.CLAUDE,
                        null,
                        "de",
                        new AgentTask("system", "user", List.of(NoteTool.NAME)),
                        List.of()));
        var work = List.copyOf(queued);
        queued.clear();
        work.forEach(Runnable::run);
        return run;
    }

    private int pendingPosition(StationSession session, AgentRun run) {
        var view = runs.view(station.id(), session.member().id(), run.id(), 0);
        var step = view.steps().stream()
                .filter(s -> s.kind() == AgentStepKind.PENDING_ACTION)
                .findFirst()
                .orElseThrow();
        assertEquals(step.position(), view.actions().getFirst().position());
        return step.position();
    }

    @Test
    void aWriteToolsChangeWaitsUntilConfirmed() {
        var session = allowed(newMember());
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);

        assertTrue(tool.carriedOut.isEmpty());
        var pending = runs.view(station.id(), session.member().id(), run.id(), 0)
                .actions()
                .getFirst();
        assertEquals(AgentActionState.PENDING, pending.state());
        assertEquals("Leitern prüfen", pending.payload().get("text").asString());

        var confirmed = actions.confirm(session, run.id(), position, null);

        assertEquals(AgentActionState.CONFIRMED, confirmed.state());
        assertEquals(List.of("Leitern prüfen"), tool.carriedOut);
        assertEquals(1, confirmed.result().get("noteId").asInt());
        assertNotNull(confirmed.decidedAt());
    }

    @Test
    void anEditedChangeIsCarriedOutAsEdited() {
        var session = allowed(newMember());
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);

        var confirmed = actions.confirm(
                session, run.id(), position, Json.MAPPER.createObjectNode().put("text", "Schläuche prüfen"));

        assertEquals(List.of("Schläuche prüfen"), tool.carriedOut);
        assertEquals("Schläuche prüfen", confirmed.payload().get("text").asString());
    }

    @Test
    void aRefusedChangeStaysWaiting() {
        var session = allowed(newMember());
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);

        assertRefused(
                GeneralRefusal.DOES_NOT_FIT,
                () -> actions.confirm(session, run.id(), position, Json.MAPPER.createObjectNode()));

        var action = runs.view(station.id(), session.member().id(), run.id(), 0)
                .actions()
                .getFirst();
        assertEquals(AgentActionState.PENDING, action.state());
        assertTrue(tool.carriedOut.isEmpty());
    }

    @Test
    void aRejectedChangeNeverHappensAndIsDecidedOnce() {
        var session = allowed(newMember());
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);

        var rejected = actions.reject(session, run.id(), position);

        assertEquals(AgentActionState.REJECTED, rejected.state());
        assertNull(rejected.result());
        assertRefused(AgentRefusal.AGENT_ACTION_DECIDED, () -> actions.confirm(session, run.id(), position, null));
        assertRefused(AgentRefusal.AGENT_ACTION_DECIDED, () -> actions.reject(session, run.id(), position));
        assertTrue(tool.carriedOut.isEmpty());
    }

    @Test
    void onlyTheMemberWhoStartedTheRunDecides() {
        var session = allowed(newMember());
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);
        var other = allowed(newMember());

        assertRefused(AgentRefusal.AGENT_RUN_NOT_HERE, () -> actions.confirm(other, run.id(), position, null));
        assertRefused(AgentRefusal.AGENT_RUN_NOT_HERE, () -> actions.reject(other, run.id(), position));
        assertRefused(AgentRefusal.AGENT_ACTION_NOT_HERE, () -> actions.reject(session, run.id(), position + 100));
    }

    @Test
    void aMemberWhoLostTheToolsPermissionCannotConfirm() {
        var member = newMember();
        var session = allowed(member);
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);

        assertRefused(
                AgentRefusal.AGENT_ACTION_NOT_ALLOWED,
                () -> actions.confirm(stationSession(member), run.id(), position, null));
        assertTrue(tool.carriedOut.isEmpty());
    }

    @Test
    void whatAToolWroteBeforeItFailedIsRolledBack() {
        var session = allowed(newMember());
        var run = runAskingForANote(session);
        int position = pendingPosition(session, run);
        var halfWay = new HalfWayTool();
        var failing = new AgentActionService(
                runs, repository, new AgentToolRegistry(Set.of(halfWay), mock(StationService.class)));

        assertRefused(GeneralRefusal.DOES_NOT_FIT, () -> failing.confirm(session, run.id(), position, null));

        assertTrue(stationRepo.findById(halfWay.created).isEmpty());
        assertEquals(
                AgentActionState.PENDING,
                runs.view(station.id(), session.member().id(), run.id(), 0)
                        .actions()
                        .getFirst()
                        .state());
    }

    /** A write tool under the note tool's name that creates a station and then refuses, as a half-done change. */
    private static final class HalfWayTool extends NoteTool {
        private int created;

        @Override
        public JsonNode carryOut(StationSession session, JsonNode payload) {
            created = stationRepo.create("AgentActionHalfWayStation").id();
            throw GeneralRefusal.DOES_NOT_FIT.raise();
        }
    }

    /** A write tool that asks for a note and, once confirmed, records its text. */
    private static class NoteTool implements WriteTool {
        static final String NAME = "write_note";
        private final List<String> carriedOut = new ArrayList<>();

        @Override
        public String name() {
            return NAME;
        }

        @Override
        public String description() {
            return "Writes a note.";
        }

        @Override
        public JsonObjectSchema parameters() {
            return JsonObjectSchema.builder().addStringProperty("text").build();
        }

        @Override
        public Optional<StationPermission> permission() {
            return Optional.of(StationPermission.KNOWLEDGE_MANAGER);
        }

        @Override
        public Set<StationModule> modules() {
            return Set.of();
        }

        @Override
        public ToolOutcome run(AgentContext context, JsonNode arguments) {
            return ToolOutcome.pendingAction("The note waits for confirmation.", arguments);
        }

        @Override
        public JsonNode carryOut(StationSession session, JsonNode payload) {
            String text = payload.path("text").asString("");
            if (text.isBlank()) throw GeneralRefusal.DOES_NOT_FIT.raise();
            carriedOut.add(text);
            return Json.MAPPER.createObjectNode().put("noteId", carriedOut.size());
        }
    }
}
