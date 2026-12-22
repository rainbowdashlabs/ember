/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

/** What one step in the trace of an agent run records. */
public enum AgentStepKind {
    /** Text the model wrote beside or instead of a tool call. */
    THOUGHT,
    /** A tool the model asked for, with its arguments. */
    TOOL_CALL,
    /** What a tool found, as a summary rather than the text handed to the model. */
    TOOL_RESULT,
    /** Something the run produced for a person to review, such as a question. */
    PROPOSAL,
    /** A change a write tool wants to make, waiting for the person to confirm or reject it. */
    PENDING_ACTION,
    /** A failure of a tool or of the model. */
    ERROR
}
