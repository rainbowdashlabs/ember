/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.repository.AgentRunRepository;
import dev.chojo.ember.feature.agent.runtime.AgentLimits;
import dev.chojo.ember.feature.agent.runtime.AgentModel;
import dev.chojo.ember.feature.agent.runtime.AgentRuntime;
import dev.chojo.ember.feature.agent.runtime.AgentTask;
import dev.chojo.ember.feature.agent.runtime.AgentToolRegistry;
import dev.chojo.ember.feature.agent.runtime.ScriptedChatModel;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.AiConnection;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentRunServiceTest extends RepositoryTestBase {
    private static final AgentRunRepository repository = new AgentRunRepository();
    private static Station station;
    private static int accountCounter;

    private final AiService ai = mock(AiService.class);
    private final AgentModel models = mock(AgentModel.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final List<Runnable> queued = new ArrayList<>();
    private ScriptedChatModel model;
    private AgentRunService service;

    @BeforeAll
    static void setupStation() {
        station = stationRepo.create("AgentRunServiceStation");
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
        var stations = mock(StationService.class);
        var runtime = new AgentRuntime(
                new AgentToolRegistry(Set.of(), stations),
                () -> new AgentLimits(10, 1000, 500, Duration.ofMinutes(5)),
                Clock.systemUTC());
        service = new AgentRunService(repository, runtime, models, ai, scheduler);
    }

    private static StationMember newMember() {
        var account = accountRepo.create("agent-service-" + (++accountCounter) + "@test.com", "Agent", "Dienst");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static AgentStart questions() {
        return new AgentStart(
                AgentToolset.QUESTIONS,
                Json.MAPPER.createObjectNode().put("topic", "Leitern"),
                AiVendor.CLAUDE,
                null,
                "de",
                new AgentTask("system", "user", List.of()),
                List.of());
    }

    private void runQueued() {
        var work = List.copyOf(queued);
        queued.clear();
        work.forEach(Runnable::run);
    }

    @Test
    void aStartedRunWorksInTheBackgroundAndRecordsItsTrace() {
        var member = newMember();
        StationSession session = stationSession(member);
        model.finishes("covered ladders");

        var run = service.start(session, questions());
        assertEquals(AgentRunStatus.RUNNING, run.status());
        runQueued();

        var view = service.view(station.id(), member.id(), run.id(), 0);
        assertEquals(AgentRunStatus.FINISHED, view.run().status());
        assertEquals("covered ladders", view.run().summary());
        assertEquals(100, view.run().inputTokens());
        assertEquals(
                List.of(AgentStepKind.TOOL_CALL, AgentStepKind.TOOL_RESULT),
                view.steps().stream().map(step -> step.kind()).toList());
        assertEquals(
                1, service.view(station.id(), member.id(), run.id(), 1).steps().size());
        assertEquals(
                List.of(run.id()),
                service.list(member.id()).stream().map(r -> r.id()).toList());
        assertTrue(service.usage(station.id()).getFirst().runs() >= 1);
    }

    @Test
    void withoutAKeyNoRunStarts() {
        when(ai.connection(anyInt(), anyInt(), any(), any())).thenReturn(Optional.empty());

        assertRefused(AgentRefusal.AGENT_NEEDS_A_KEY, () -> service.start(stationSession(newMember()), questions()));
    }

    @Test
    void aSecondRunWaitsForTheFirst() {
        var session = stationSession(newMember());
        service.start(session, questions());

        assertRefused(AgentRefusal.AGENT_ALREADY_RUNNING, () -> service.start(session, questions()));
    }

    @Test
    void aRunTheSchedulerDoesNotTakeFailsAtOnce() {
        var member = newMember();
        when(scheduler.background(anyString(), any())).thenReturn(false);

        assertRefused(AgentRefusal.AGENT_NOT_STARTED, () -> service.start(stationSession(member), questions()));

        var run = service.list(member.id()).getFirst();
        assertEquals(AgentRunStatus.FAILED, run.status());
    }

    @Test
    void aRunIsOnlyShownToTheMemberWhoStartedIt() {
        var owner = newMember();
        var other = newMember();
        var run = service.start(stationSession(owner), questions());

        assertRefused(AgentRefusal.AGENT_RUN_NOT_HERE, () -> service.view(station.id(), other.id(), run.id(), 0));
        assertRefused(AgentRefusal.AGENT_RUN_NOT_HERE, () -> service.stop(station.id(), other.id(), run.id()));
        assertRefused(AgentRefusal.AGENT_RUN_NOT_HERE, () -> service.view(station.id() + 1, owner.id(), run.id(), 0));
    }

    @Test
    void stoppingAGoingRunEndsItBeforeItsNextTurn() {
        var member = newMember();
        var run = service.start(stationSession(member), questions());

        service.stop(station.id(), member.id(), run.id());
        runQueued();

        assertEquals(
                AgentRunStatus.STOPPED,
                service.view(station.id(), member.id(), run.id(), 0).run().status());
        assertTrue(model.requests().isEmpty());
    }

    @Test
    void stoppingARunNothingWorksOnAnyMoreEndsItAtOnce() {
        var member = newMember();
        int id = repository
                .insert(
                        station.id(),
                        member.id(),
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode(),
                        AiVendor.CLAUDE,
                        "m")
                .orElseThrow()
                .id();

        var stopped = service.stop(station.id(), member.id(), id);

        assertEquals(AgentRunStatus.STOPPED, stopped.status());
    }

    @Test
    void stoppingARunThatEndedChangesNothing() {
        var member = newMember();
        model.finishes("done");
        var run = service.start(stationSession(member), questions());
        runQueued();

        assertEquals(
                AgentRunStatus.FINISHED,
                service.stop(station.id(), member.id(), run.id()).status());
    }

    @Test
    void aModelThatCannotBeBuiltFailsTheRun() {
        var member = newMember();
        when(models.open(any())).thenThrow(new IllegalStateException("broken"));
        var run = service.start(stationSession(member), questions());

        runQueued();

        var view = service.view(station.id(), member.id(), run.id(), 0);
        assertEquals(AgentRunStatus.FAILED, view.run().status());
        assertEquals(AgentStepKind.ERROR, view.steps().getFirst().kind());
        assertTrue(view.steps().getFirst().details().path("internal").asBoolean());
    }

    @Test
    void aRunFailingWhileTheServerShutsDownIsBrokenOff() {
        var member = newMember();
        model.fails("interrupted");
        when(scheduler.isStopping()).thenReturn(true);
        var run = service.start(stationSession(member), questions());

        runQueued();

        assertEquals(
                AgentRunStatus.BROKEN_OFF,
                service.view(station.id(), member.id(), run.id(), 0).run().status());
    }

    @Test
    void aRunStoppedBeforeItsFirstTurnAsksTheModelNothing() {
        var member = newMember();
        var run = service.start(stationSession(member), questions());
        repository.finish(run.id(), AgentRunStatus.STOPPED, Set.of(), "");

        runQueued();

        assertTrue(model.requests().isEmpty());
        assertEquals(
                AgentRunStatus.STOPPED,
                service.view(station.id(), member.id(), run.id(), 0).run().status());
    }

    @Test
    void theRunsThisServerWorksOnAreNotMarkedBrokenOff() {
        var member = newMember();
        var run = service.start(stationSession(member), questions());

        service.markBrokenOff();

        assertEquals(
                AgentRunStatus.RUNNING,
                service.view(station.id(), member.id(), run.id(), 0).run().status());
    }

    @Test
    void theTasksMarkBrokenOffRunsAndClearOldOnes() {
        var member = newMember();
        int id = repository
                .insert(
                        station.id(),
                        member.id(),
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode(),
                        AiVendor.CLAUDE,
                        "m")
                .orElseThrow()
                .id();
        var tasks = service.scheduledTasks();

        assertEquals(
                List.of("agent-run-broken-off", "agent-run-cleanup"),
                tasks.stream().map(ScheduledTask::name).toList());
        service.markBrokenOff();
        assertEquals(
                AgentRunStatus.BROKEN_OFF, repository.find(id).orElseThrow().status());
        service.deleteOld(Instant.now().plus(Duration.ofDays(31)));
        assertTrue(repository.find(id).isEmpty());
        tasks.forEach(task -> task.work().run());
        assertEquals(Duration.ZERO, tasks.getFirst().schedule().initialDelay());
        assertEquals(Duration.ofHours(6), tasks.getLast().schedule().period());
    }
}
