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
 * One step in the trace of a run.
 *
 * @param position  where it stands in the run, counted from 1
 * @param kind      what the step is
 * @param tool      the tool it belongs to, or {@code null} for text and failures of the model
 * @param details   what the run page shows of it
 * @param createdAt when it was recorded
 */
public record AgentStep(
        int position, AgentStepKind kind, @Nullable String tool, JsonNode details, Instant createdAt) {

    public static RowMapping<AgentStep> map() {
        return row -> new AgentStep(
                row.getInt("position"),
                row.getEnum("kind", AgentStepKind.class),
                row.getString("tool"),
                Json.MAPPER.readTree(row.getString("details")),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
