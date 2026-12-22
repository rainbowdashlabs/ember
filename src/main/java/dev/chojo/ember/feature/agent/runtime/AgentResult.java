/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;

import java.util.Set;

/**
 * How a run ended.
 *
 * @param status  why it ended
 * @param limits  the limits it reached, also those that did not end it, such as the reading limit
 * @param summary the model's own summary when it finished, otherwise empty
 */
public record AgentResult(AgentRunStatus status, Set<AgentLimit> limits, String summary) {}
