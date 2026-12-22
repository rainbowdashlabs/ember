/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A change a write tool of the agent asked for, waiting for the member to confirm it.
 *
 * @param runId     the run it was asked for in
 * @param position  the position of its step in the run's trace
 * @param tool      the tool that asked for it, which decides how it is carried out
 * @param payload   the change as asked for, or as the member edited it when confirming
 * @param state     where it stands
 * @param result    what carrying it out produced, or {@code null} until it is confirmed
 * @param decidedAt when it was confirmed or rejected, or {@code null} while it waits
 */
public record AgentAction(
        int runId,
        int position,
        String tool,
        JsonNode payload,
        AgentActionState state,
        @Nullable JsonNode result,
        @Nullable Instant decidedAt) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "run_id, position, tool, payload, state, result, decided_at";

    public static RowMapping<AgentAction> map() {
        return row -> {
            String result = row.getString("result");
            return new AgentAction(
                    row.getInt("run_id"),
                    row.getInt("position"),
                    row.getString("tool"),
                    Json.MAPPER.readTree(row.getString("payload")),
                    row.getEnum("state", AgentActionState.class),
                    result == null ? null : Json.MAPPER.readTree(result),
                    row.get("decided_at", INSTANT_TIMESTAMP));
        };
    }
}
