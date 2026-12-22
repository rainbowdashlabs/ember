/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.runtime.AgentTask;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * What a toolset hands over to start a run.
 *
 * @param toolset the kind of task
 * @param input   what the member asked for in the start dialog, kept with the run
 * @param vendor  the provider to talk to
 * @param model   the model asked for, or {@code null} for the station's chosen one
 * @param locale  the language the prompts and the results are written in
 * @param task    the instructions, the request and the tools of the run
 * @param kept    what the toolset's tools read from the run's context, such as its brief, each under its own type
 */
public record AgentStart(
        AgentToolset toolset,
        JsonNode input,
        AiVendor vendor,
        @Nullable String model,
        String locale,
        AgentTask task,
        List<Object> kept) {}
