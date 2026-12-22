/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStep;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.AgentUsageMonth;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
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
        run.ifPresent(
                _ -> query("""
                INSERT INTO agent_usage(station_id, month, runs)
                VALUES (:station_id, date_trunc('month', now())::DATE, 1)
                ON CONFLICT (station_id, month) DO UPDATE SET runs = agent_usage.runs + 1;""").single(call().bind("station_id", stationId)).insert());
        return run;
    }

    /** Appends a step to the end of a run's trace. */
    public void appendStep(int runId, AgentStepKind kind, @Nullable String tool, JsonNode details) {
        query("""
                INSERT INTO agent_step(run_id, position, kind, tool, details)
                SELECT :run_id, COALESCE(MAX(position), 0) + 1, :kind, :tool, :details::jsonb
                FROM agent_step
                WHERE run_id = :run_id;""")
                .single(call().bind("run_id", runId)
                        .bind("kind", kind)
                        .bind("tool", tool)
                        .bind("details", details.toString()))
                .insert();
    }

    /** Adds what one model turn used to the run and to the station's current month. */
    public void addUsage(int runId, long inputTokens, long outputTokens) {
        query("""
                WITH run AS (
                    UPDATE agent_run
                    SET input_tokens  = input_tokens + :input_tokens,
                        output_tokens = output_tokens + :output_tokens
                    WHERE id = :run_id
                    RETURNING station_id)
                INSERT INTO agent_usage(station_id, month, input_tokens, output_tokens)
                SELECT station_id, date_trunc('month', now())::DATE, :input_tokens, :output_tokens
                FROM run
                ON CONFLICT (station_id, month) DO UPDATE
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
     * What the agent used at a station in its latest months, newest first.
     *
     * @param months how many months at most
     */
    public List<AgentUsageMonth> usage(int stationId, int months) {
        return query("""
                SELECT month, runs, input_tokens, output_tokens
                FROM agent_usage
                WHERE station_id = :station_id
                ORDER BY month DESC
                LIMIT :months;""")
                .single(call().bind("station_id", stationId).bind("months", months))
                .map(AgentUsageMonth.map())
                .all();
    }
}
