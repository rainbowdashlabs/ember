/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

/** Where an agent run stands. */
public enum AgentRunStatus {
    /** The run is still going. */
    RUNNING,
    /** The model finished the run on its own. */
    FINISHED,
    /** The person stopped the run. */
    STOPPED,
    /** A limit ended the run before the model finished it. */
    CUT_SHORT,
    /** The model could not be reached or answered with an error. */
    FAILED,
    /** The server stopped while the run was going. */
    BROKEN_OFF;

    /** Whether the run is over and nothing more will be added to it. */
    public boolean over() {
        return this != RUNNING;
    }
}
