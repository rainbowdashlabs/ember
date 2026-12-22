/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Where a run records what it does, step by step, while it goes on. */
public interface AgentTrace {

    /**
     * Records one step.
     *
     * @param kind    what the step is
     * @param tool    the tool the step belongs to, or {@code null} for text of the model and failures of the model
     * @param details what the run page shows of the step
     */
    void step(AgentStepKind kind, @Nullable String tool, JsonNode details);

    /**
     * Adds what one model turn used, as the vendor reported it.
     *
     * @param inputTokens  the tokens sent to the model
     * @param outputTokens the tokens the model wrote
     */
    void usage(long inputTokens, long outputTokens);
}
