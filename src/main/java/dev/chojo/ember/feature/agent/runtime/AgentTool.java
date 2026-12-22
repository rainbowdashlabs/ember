/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import tools.jackson.databind.JsonNode;

import java.util.Optional;
import java.util.Set;

/**
 * One thing the agent can do, offered to the model by name with a description and the schema of its arguments.
 *
 * <p>A tool is bound in the tool multibinder and offered only to a run whose toolset names it and whose member could
 * do the same through the UI: the member holds {@link #permission()} and the station runs every one of
 * {@link #modules()}. A tool checks access inside {@link #run} the same way its route does, because the agent acts as
 * the member who started it and never sees more than that person.
 *
 * <p>A tool that {@link #writes()} never changes anything on its own: it answers with a pending action, which the
 * person confirms or rejects on the run page.
 */
public interface AgentTool {

    /** The name the model calls the tool by, lower case words joined by underscores, unique among the tools. */
    String name();

    /** What the tool does and when to use it, written for the model. */
    String description();

    /** The arguments the tool takes. */
    JsonObjectSchema parameters();

    /** The permission a member needs to be offered the tool, or none when every member of the station may. */
    Optional<StationPermission> permission();

    /** The modules the station has to run for the tool to be offered. */
    Set<StationModule> modules();

    /** Whether the tool asks for a change outside its own run, which then waits for the person to confirm it. */
    boolean writes();

    /**
     * Does what the model asked for.
     *
     * @param context   the run the call belongs to, with the member it acts as
     * @param arguments the arguments the model sent, an object
     * @return what the model is handed back and what the trace records
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the member may not do what was asked; the model is
     *                                                     handed the refusal and may try something else
     */
    ToolOutcome run(AgentContext context, JsonNode arguments);
}
