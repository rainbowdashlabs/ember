/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

/** Where a change a write tool asked for stands. */
public enum AgentActionState {
    /** Waiting for the member to confirm or reject it. */
    PENDING,
    /** Confirmed and carried out. */
    CONFIRMED,
    /** Turned down; nothing happened. */
    REJECTED
}
