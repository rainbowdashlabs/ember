/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import java.util.List;

/**
 * A run with the steps of its trace a poll has not seen yet.
 *
 * @param run   the run as it stands
 * @param steps   the steps after the position the poll named, in order
 * @param actions every change the run asked for, whether it still waits or not, since a decision changes an earlier one
 */
public record AgentRunView(AgentRun run, List<AgentStep> steps, List<AgentAction> actions) {}
