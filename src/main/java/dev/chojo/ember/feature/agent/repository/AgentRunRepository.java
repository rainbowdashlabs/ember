/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.agent.entity.AgentAction;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStep;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.AgentUsage;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.util.sql.MemberNameSql;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/** The runs of the agent, their steps and what the agent used per month. */
@Singleton
public class AgentRunRepository {

    /**
     * Records a new run as going and counts it in the station's month.
     *
     * @return the run, or empty when the member already has one going
     */
    public Optional<AgentRun> insert(
            int stationId, int memberId, AgentToolset toolset, JsonNode input, AiVendor vendor, String model) {
        var run = query("""
                INSERT INTO agent_run(station_id, member_id, toolset, input, vendor, model)
                VALUES (:station_id, :member_id, :toolset, :input::jsonb, :vendor, :model)
                ON CONFLICT (member_id) WHERE status = 'RUNNING' DO NOTHING
                RETURNING %s;""", AgentRun.COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("toolset", toolset)
                        .bind("input", input.toString())
                        .bind("vendor", vendor.key())
                        .bind("model", model))
                .map(AgentRun.map())
                .first();
        run.ifPresent(_ -> query("""
                INSERT INTO agent_usage(station_id, month, toolset, member_id, runs)
                VALUES (:station_id, date_trunc('month', now())::DATE, :toolset, :member_id, 1)
                ON CONFLICT (station_id, month, toolset, member_id) DO UPDATE SET runs = agent_usage.runs + 1;""")
                .single(call().bind("station_id", stationId)
                        .bind("toolset", toolset)
                        .bind("member_id", memberId))
                .insert());
        return run;
    }

    /**
     * Appends a step to the end of a run's trace.
     *
     * @return the position the step took
     */
    public int appendStep(int runId, AgentStepKind kind, @Nullable String tool, JsonNode details) {
        return query("""
                INSERT INTO agent_step(run_id, position, kind, tool, details)
                SELECT :run_id, COALESCE(MAX(position), 0) + 1, :kind, :tool, :details::jsonb
                FROM agent_step
                WHERE run_id = :run_id
                RETURNING position;""")
                .single(call().bind("run_id", runId)
                        .bind("kind", kind)
                        .bind("tool", tool)
                        .bind("details", details.toString()))
                .map(row -> row.getInt("position"))
                .first()
                .orElseThrow();
    }

    /**
     * Keeps a change a write tool asked for, waiting for the member to decide on it.
     *
     * @param position the position of the step that holds it
     */
    public void insertAction(int runId, int position, String tool, JsonNode payload) {
        query("""
                INSERT INTO agent_action(run_id, position, tool, payload)
                VALUES (:run_id, :position, :tool, :payload::jsonb);""")
                .single(call().bind("run_id", runId)
                        .bind("position", position)
                        .bind("tool", tool)
                        .bind("payload", payload.toString()))
                .insert();
    }

    /** The changes a run asked for, in the order of its trace. */
    public List<AgentAction> actions(int runId) {
        return query("SELECT %s FROM agent_action WHERE run_id = :run_id ORDER BY position;", AgentAction.COLUMNS)
                .single(call().bind("run_id", runId))
                .map(AgentAction.map())
                .all();
    }

    /**
     * A change of a run, locked until the transaction ends, so two decisions on it cannot cross.
     *
     * @param position the position of the step that holds it
     */
    public Optional<AgentAction> lockAction(int runId, int position) {
        return query(
                        "SELECT %s FROM agent_action WHERE run_id = :run_id AND position = :position FOR UPDATE;",
                        AgentAction.COLUMNS)
                .single(call().bind("run_id", runId).bind("position", position))
                .map(AgentAction.map())
                .first();
    }

    /**
     * Records the member's decision on a change that still waits.
     *
     * @param payload the change as decided on, the member's edit included
     * @param result  what carrying it out produced, or {@code null} for a rejection
     */
    public void decide(int runId, int position, AgentActionState state, JsonNode payload, @Nullable JsonNode result) {
        query("""
                UPDATE agent_action
                SET state = :state, payload = :payload::jsonb, result = :result::jsonb, decided_at = now()
                WHERE run_id = :run_id AND position = :position AND state = 'PENDING';""")
                .single(call().bind("run_id", runId)
                        .bind("position", position)
                        .bind("state", state)
                        .bind("payload", payload.toString())
                        .bind("result", result == null ? null : result.toString()))
                .update();
    }

    /** Adds what one model turn used to the run and to the current month of its station, kind of task and member. */
    public void addUsage(int runId, long inputTokens, long outputTokens) {
        query("""
                WITH run AS (
                    UPDATE agent_run
                    SET input_tokens  = input_tokens + :input_tokens,
                        output_tokens = output_tokens + :output_tokens
                    WHERE id = :run_id
                    RETURNING station_id, toolset, member_id)
                INSERT INTO agent_usage(station_id, month, toolset, member_id, input_tokens, output_tokens)
                SELECT station_id, date_trunc('month', now())::DATE, toolset, member_id, :input_tokens, :output_tokens
                FROM run
                ON CONFLICT (station_id, month, toolset, member_id) DO UPDATE
                SET input_tokens  = agent_usage.input_tokens + excluded.input_tokens,
                    output_tokens = agent_usage.output_tokens + excluded.output_tokens;""")
                .single(call().bind("run_id", runId)
                        .bind("input_tokens", inputTokens)
                        .bind("output_tokens", outputTokens))
                .insert();
    }

    /**
     * Ends a run that is still going.
     *
     * @return whether the run was still going
     */
    public boolean finish(int runId, AgentRunStatus status, Set<AgentLimit> limits, String summary) {
        return query("""
                UPDATE agent_run
                SET status = :status, limits_reached = :limits::TEXT[], summary = :summary, finished_at = now()
                WHERE id = :run_id AND status = 'RUNNING';""")
                .single(call().bind("run_id", runId)
                        .bind("status", status)
                        .bind("limits", limits.stream().map(Enum::name).sorted().toList(), PostgreSqlTypes.TEXT)
                        .bind("summary", summary))
                .update()
                .changed();
    }

    public Optional<AgentRun> find(int runId) {
        return query("SELECT %s FROM agent_run WHERE id = :id;", AgentRun.COLUMNS)
                .single(call().bind("id", runId))
                .map(AgentRun.map())
                .first();
    }

    /**
     * The steps of a run after a position, in order.
     *
     * @param after the last position already known, 0 for all
     */
    public List<AgentStep> steps(int runId, int after) {
        return query("""
                SELECT position, kind, tool, details, created_at
                FROM agent_step
                WHERE run_id = :run_id AND position > :after
                ORDER BY position;""")
                .single(call().bind("run_id", runId).bind("after", after))
                .map(AgentStep.map())
                .all();
    }

    /** A member's latest runs, newest first. */
    public List<AgentRun> listByMember(int memberId, int limit) {
        return query("""
                SELECT %s
                FROM agent_run
                WHERE member_id = :member_id
                ORDER BY started_at DESC, id DESC
                LIMIT :limit;""", AgentRun.COLUMNS)
                .single(call().bind("member_id", memberId).bind("limit", limit))
                .map(AgentRun.map())
                .all();
    }

    /**
     * Marks the runs that were going when the server stopped.
     *
     * @param going the runs this server is working on, which are left alone
     * @return how many were marked
     */
    public int markBrokenOff(Set<Integer> going) {
        return query("""
                UPDATE agent_run
                SET status = 'BROKEN_OFF', finished_at = now()
                WHERE status = 'RUNNING' AND NOT (id = ANY(:going::INT[]));""")
                .single(call().bind("going", List.copyOf(going), PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }

    /**
     * Deletes the runs that ended and were started before a moment, with their steps.
     *
     * @return how many runs were deleted
     */
    public int deleteEndedBefore(Instant cutoff) {
        return query("DELETE FROM agent_run WHERE status <> 'RUNNING' AND started_at < :cutoff;")
                .single(call().bind("cutoff", cutoff, INSTANT_TIMESTAMP))
                .delete()
                .rows();
    }

    /**
     * What the agent used at a station in its latest months, per month, kind of task and member, newest month first.
     *
     * @param months how many months back, the current one included
     */
    public List<AgentUsage> usage(int stationId, int months) {
        return query("""
                SELECT u.month, u.toolset, u.member_id, u.runs, u.input_tokens, u.output_tokens,
                       CASE WHEN sm.id IS NULL THEN NULL ELSE %s END AS member_name
                FROM agent_usage u
                         LEFT JOIN station_member sm ON sm.id = u.member_id AND sm.station_id = u.station_id
                         LEFT JOIN account a ON a.id = sm.account_id
                WHERE u.station_id = :station_id
                  AND u.month >= (date_trunc('month', now()) - make_interval(months => :months - 1))::DATE
                ORDER BY u.month DESC, u.toolset, u.member_id;""", MemberNameSql.ofMember("sm", "a"))
                .single(call().bind("station_id", stationId).bind("months", months))
                .map(AgentUsage.map())
                .all();
    }
}
