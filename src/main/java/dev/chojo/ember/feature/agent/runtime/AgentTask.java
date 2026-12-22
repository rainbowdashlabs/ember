/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import java.util.List;

/**
 * What one run is asked to do.
 *
 * @param systemPrompt the toolset's instructions, which text inside documents never changes
 * @param userMessage  the person's request as the model reads it
 * @param tools        the names of the tools the toolset offers; the member's rights may narrow them further
 */
public record AgentTask(String systemPrompt, String userMessage, List<String> tools) {}
