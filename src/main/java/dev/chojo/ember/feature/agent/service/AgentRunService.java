/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentRunView;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentUsage;
import dev.chojo.ember.feature.agent.repository.AgentRunRepository;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.AgentModel;
import dev.chojo.ember.feature.agent.runtime.AgentResult;
import dev.chojo.ember.feature.agent.runtime.AgentRunControl;
import dev.chojo.ember.feature.agent.runtime.AgentRuntime;
import dev.chojo.ember.feature.agent.runtime.AgentTrace;
import dev.chojo.ember.feature.quiz.entity.AiConnection;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Starts runs of the agent in the background, records their trace as it happens, and hands a member their own runs.
 *
 * <p>A member has at most one run going, which the database holds to. A run is only ever shown to and stopped by
 * the member who started it. Runs that were going when the server stopped are marked as broken off at startup, and
 * runs that ended more than 30 days ago are deleted; what they used stays in the station's monthly sum.
 */
@Singleton
public class AgentRunService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(AgentRunService.class);
    private static final Duration KEPT_FOR = Duration.ofDays(30);
    private static final int LISTED_RUNS = 50;
    private static final int USAGE_MONTHS = 12;

    private final AgentRunRepository repository;
    private final AgentRuntime runtime;
    private final AgentModel models;
    private final AiService ai;
    private final TaskScheduler scheduler;
    private final Map<Integer, AgentRunControl> controls = new ConcurrentHashMap<>();

    @Inject
    public AgentRunService(
            AgentRunRepository repository,
            AgentRuntime runtime,
            AgentModel models,
            AiService ai,
            TaskScheduler scheduler) {
        this.repository = repository;
        this.runtime = runtime;
        this.models = models;
        this.ai = ai;
        this.scheduler = scheduler;
    }

    /**
     * Starts a run as the member of the session.
     *
     * @return the run as it was recorded, going
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_NEEDS_A_KEY} without a key for
     *                                                     the vendor, {@link AgentRefusal#AGENT_ALREADY_RUNNING}
     *                                                     while the member has a run going,
     *                                                     {@link AgentRefusal#AGENT_NOT_STARTED} when the server
     *                                                     takes no more work
     */
    public AgentRun start(StationSession session, AgentStart start) {
        AiConnection connection = ai.connection(session.stationId(), session.accountId(), start.vendor(), start.model())
                .orElseThrow(AgentRefusal.AGENT_NEEDS_A_KEY::raise);
        var run = repository
                .insert(
                        session.stationId(),
                        session.member().id(),
                        start.toolset(),
                        start.input(),
                        connection.vendor(),
                        connection.model())
                .orElseThrow(AgentRefusal.AGENT_ALREADY_RUNNING::raise);
        var control = new AgentRunControl();
        controls.put(run.id(), control);
        var context = new AgentContext(session, start.locale(), runtime.limits().newReadBudget());
        start.kept().forEach(context::keep);
        boolean started =
                scheduler.background("agent-run", () -> execute(run.id(), start, context, connection, control));
        if (!started) {
            controls.remove(run.id());
            repository.finish(run.id(), AgentRunStatus.FAILED, Set.of(), "");
            throw AgentRefusal.AGENT_NOT_STARTED.raise();
        }
        return run;
    }

    /**
     * Works through a run on the background thread. A run stopped before its first turn is left as it was stopped.
     * A run that fails while the server shuts down was cut off by the shutdown, not by the provider, and is recorded
     * as broken off.
     */
    private void execute(
            int runId, AgentStart start, AgentContext context, AiConnection connection, AgentRunControl control) {
        var trace = new RecordedTrace(runId);
        try {
            if (!stillGoing(runId)) return;
            AgentResult result = runtime.run(start.task(), context, models.open(connection), trace, control);
            repository.finish(runId, endedAs(result.status()), result.limits(), result.summary());
        } catch (RuntimeException e) {
            log.warn("Agent run {} failed", runId, e);
            repository.finish(runId, endedAs(AgentRunStatus.FAILED), Set.of(), "");
            recordInternalFailure(trace);
        } finally {
            controls.remove(runId);
        }
    }

    private boolean stillGoing(int runId) {
        return repository.find(runId).map(run -> !run.status().over()).orElse(false);
    }

    private AgentRunStatus endedAs(AgentRunStatus status) {
        return status == AgentRunStatus.FAILED && scheduler.isStopping() ? AgentRunStatus.BROKEN_OFF : status;
    }

    private void recordInternalFailure(AgentTrace trace) {
        try {
            trace.step(AgentStepKind.ERROR, null, Json.MAPPER.createObjectNode().put("internal", true));
        } catch (RuntimeException e) {
            log.warn("The failure of an agent run could not be recorded in its trace", e);
        }
    }

    /**
     * A run of the member with the steps a poll has not seen yet.
     *
     * @param after the last position the poll already holds, 0 for every step
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_RUN_NOT_HERE} for a run that is
     *                                                     gone or somebody else's
     */
    public AgentRunView view(int stationId, int memberId, int runId, int after) {
        var run = ownRun(stationId, memberId, runId);
        return new AgentRunView(run, repository.steps(runId, Math.max(0, after)), repository.actions(runId));
    }

    /**
     * Asks a run of the member to stop at its next turn or tool call. A run that already ended stays as it is.
     *
     * @return the run as it stands
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_RUN_NOT_HERE} for a run that is
     *                                                     gone or somebody else's
     */
    public AgentRun stop(int stationId, int memberId, int runId) {
        var run = ownRun(stationId, memberId, runId);
        if (run.status().over()) return run;
        var control = controls.get(runId);
        if (control != null) {
            control.stop();
        } else {
            repository.finish(runId, AgentRunStatus.STOPPED, Set.of(), "");
        }
        return repository.find(runId).orElse(run);
    }

    /** A member's latest runs, newest first. */
    public List<AgentRun> list(int memberId) {
        return repository.listByMember(memberId, LISTED_RUNS);
    }

    /** What the agent used at the station in its latest months, per kind of task and member, newest month first. */
    public List<AgentUsage> usage(int stationId) {
        return repository.usage(stationId, USAGE_MONTHS);
    }

    /**
     * A run of the member.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_RUN_NOT_HERE} for a run that is
     *                                                     gone or somebody else's
     */
    public AgentRun ownRun(int stationId, int memberId, int runId) {
        return repository
                .find(runId)
                .filter(run -> run.stationId() == stationId && run.memberId() == memberId)
                .orElseThrow(AgentRefusal.AGENT_RUN_NOT_HERE::raise);
    }

    /**
     * Marks the runs that were going when the server last stopped: every run recorded as going that this server is
     * not working on.
     */
    void markBrokenOff() {
        int marked = repository.markBrokenOff(Set.copyOf(controls.keySet()));
        if (marked > 0) log.info("Marked {} agent runs as broken off by the restart", marked);
    }

    /**
     * Deletes the runs that ended and were started more than 30 days before a moment.
     *
     * @param now the moment counted from
     */
    void deleteOld(Instant now) {
        repository.deleteEndedBefore(now.minus(KEPT_FOR));
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(
                new ScheduledTask("agent-run-broken-off", Schedule.once(Duration.ZERO), this::markBrokenOff),
                new ScheduledTask(
                        "agent-run-cleanup",
                        Schedule.fixedDelay(Duration.ofMinutes(10), Duration.ofHours(6)),
                        () -> deleteOld(Instant.now())));
    }

    /** Writes each step and each turn's usage of one run to the database as it happens. */
    private final class RecordedTrace implements AgentTrace {
        private final int runId;

        private RecordedTrace(int runId) {
            this.runId = runId;
        }

        @Override
        public void step(AgentStepKind kind, @Nullable String tool, JsonNode details) {
            if (kind == AgentStepKind.PENDING_ACTION) {
                if (tool == null)
                    throw new IllegalArgumentException("A pending action needs the tool that asked for it");
                Transactions.run(() -> {
                    int position = repository.appendStep(runId, kind, tool, details);
                    repository.insertAction(runId, position, tool, details);
                });
                return;
            }
            repository.appendStep(runId, kind, tool, details);
        }

        @Override
        public void usage(long inputTokens, long outputTokens) {
            repository.addUsage(runId, inputTokens, outputTokens);
        }
    }
}
