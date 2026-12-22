/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import tools.jackson.databind.JsonNode;

import java.util.Optional;
import java.util.Set;

/** Ends the run with the model's summary of what it covered and what it left out. Offered to every run. */
final class FinishTool implements AgentTool {
    static final String NAME = "finish";
    private static final int SUMMARY_LIMIT = 2000;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Ends the task. Call it once everything asked for is done, or nothing more can be done. "
                + "The summary names what was covered and what was left out and why, in the language of the task.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder()
                .addStringProperty("summary", "What was covered and what was left out, in a few sentences")
                .required("summary")
                .build();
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
        String summary = arguments.path("summary").asString("").strip();
        return ToolOutcome.finish(summary.length() > SUMMARY_LIMIT ? summary.substring(0, SUMMARY_LIMIT) : summary);
    }
}
