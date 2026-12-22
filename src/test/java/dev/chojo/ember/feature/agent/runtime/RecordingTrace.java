/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

/** A trace that keeps every step and the summed usage in memory. */
public final class RecordingTrace implements AgentTrace {
    private final List<Step> steps = new ArrayList<>();
    private long inputTokens;
    private long outputTokens;

    @Override
    public void step(AgentStepKind kind, @Nullable String tool, JsonNode details) {
        steps.add(new Step(kind, tool, details));
    }

    @Override
    public void usage(long input, long output) {
        inputTokens += input;
        outputTokens += output;
    }

    public List<Step> steps() {
        return steps;
    }

    public List<AgentStepKind> kinds() {
        return steps.stream().map(Step::kind).toList();
    }

    public long inputTokens() {
        return inputTokens;
    }

    public long outputTokens() {
        return outputTokens;
    }

    /** One recorded step. */
    public record Step(AgentStepKind kind, @Nullable String tool, JsonNode details) {}
}
