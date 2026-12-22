/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.util.Json;
import tools.jackson.databind.JsonNode;

/**
 * What a tool answered.
 *
 * @param content  the text handed back to the model
 * @param recorded what the trace records the answer as: a tool result, a proposal, a pending action or an error
 * @param details  what the trace shows of the answer, as values the run page words itself rather than the text the
 *                 model read
 * @param ends     whether the answer ends the run
 */
public record ToolOutcome(String content, AgentStepKind recorded, JsonNode details, boolean ends) {

    /**
     * An answer the model reads and the trace summarises.
     *
     * @param content the text handed to the model
     * @param details what the run page shows of it
     */
    public static ToolOutcome result(String content, JsonNode details) {
        return new ToolOutcome(content, AgentStepKind.TOOL_RESULT, details, false);
    }

    /**
     * Something the run produced for the person to review.
     *
     * @param content  the confirmation handed to the model
     * @param proposal what is proposed, as the run page and the review show it
     */
    public static ToolOutcome proposal(String content, JsonNode proposal) {
        return new ToolOutcome(content, AgentStepKind.PROPOSAL, proposal, false);
    }

    /**
     * A change that waits for the person to confirm it before it happens.
     *
     * @param content the note handed to the model that the change waits for confirmation
     * @param action  the change, as the run page shows it for confirming
     */
    public static ToolOutcome pendingAction(String content, JsonNode action) {
        return new ToolOutcome(content, AgentStepKind.PENDING_ACTION, action, false);
    }

    /**
     * An answer that refuses what the model asked for, so it can correct itself in its next turn.
     *
     * @param content why it was refused, written for the model
     */
    public static ToolOutcome refused(String content) {
        return new ToolOutcome(
                content, AgentStepKind.ERROR, Json.MAPPER.createObjectNode().put("reason", content), false);
    }

    /**
     * The end of the run.
     *
     * @param summary what the model wrote about what it covered and what it left out
     */
    public static ToolOutcome finish(String summary) {
        return new ToolOutcome(
                "Finished.",
                AgentStepKind.TOOL_RESULT,
                Json.MAPPER.createObjectNode().put("summary", summary),
                true);
    }
}
