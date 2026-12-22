/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.sql.Array;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * One task the agent worked through for a member.
 *
 * @param id           the run
 * @param stationId    the station it belongs to
 * @param memberId     the member who started it and whose rights the agent acted with
 * @param toolset      which kind of task it is
 * @param input        what the member asked for in the start dialog
 * @param vendor       the provider it talked to, or {@code null} for one this instance no longer knows
 * @param model        the model it talked to
 * @param status       where it stands
 * @param limits       the limits it reached
 * @param summary      what the agent wrote at the end
 * @param inputTokens  the tokens sent to the model
 * @param outputTokens the tokens the model wrote
 * @param startedAt    when it was started
 * @param finishedAt   when it ended, or {@code null} while it goes on
 */
public record AgentRun(
        int id,
        int stationId,
        int memberId,
        AgentToolset toolset,
        JsonNode input,
        @Nullable AiVendor vendor,
        String model,
        AgentRunStatus status,
        Set<AgentLimit> limits,
        String summary,
        long inputTokens,
        long outputTokens,
        Instant startedAt,
        @Nullable Instant finishedAt) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = """
            id, station_id, member_id, toolset, input, vendor, model, status, limits_reached, summary, input_tokens,
            output_tokens, started_at, finished_at""";

    public static RowMapping<AgentRun> map() {
        return row -> new AgentRun(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("member_id"),
                row.getEnum("toolset", AgentToolset.class),
                Json.MAPPER.readTree(row.getString("input")),
                AiVendor.fromKey(row.getString("vendor")).orElse(null),
                row.getString("model"),
                row.getEnum("status", AgentRunStatus.class),
                limits(row.getArray("limits_reached")),
                row.getString("summary"),
                row.getLong("input_tokens"),
                row.getLong("output_tokens"),
                row.get("started_at", INSTANT_TIMESTAMP),
                row.get("finished_at", INSTANT_TIMESTAMP));
    }

    private static Set<AgentLimit> limits(Array array) throws SQLException {
        var limits = EnumSet.noneOf(AgentLimit.class);
        Arrays.stream((String[]) array.getArray()).map(AgentLimit::valueOf).forEach(limits::add);
        return limits;
    }
}
