/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

/** The stop flag of a running run, set by the person and read by the loop before each model turn and tool call. */
public final class AgentRunControl {
    private volatile boolean stopped;

    /** Asks the run to stop at the next model turn or tool call. */
    public void stop() {
        stopped = true;
    }

    /** Whether the person asked the run to stop. */
    public boolean stopped() {
        return stopped;
    }
}
