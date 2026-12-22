/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

/** A limit of an agent run that was reached. */
public enum AgentLimit {
    /** The run asked the model as often as it may. */
    TURNS,
    /** The run took as long as it may. */
    TIME,
    /** The run read as much of the documents as it may. */
    READING
}
