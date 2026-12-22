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
 * @param steps the steps after the position the poll named, in order
 */
public record AgentRunView(AgentRun run, List<AgentStep> steps) {}
