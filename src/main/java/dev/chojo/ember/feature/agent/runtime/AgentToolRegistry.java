/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.station.service.StationService;
import dev.langchain4j.agent.tool.ToolSpecification;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Every tool the agent knows, bound in the tool multibinder, and the choice of those a run is offered.
 *
 * <p>The finish tool is part of every run, since without it the model has no way to end one.
 */
@Singleton
public class AgentToolRegistry {
    private static final Pattern TOOL_NAME = Pattern.compile("[a-z][a-z0-9_]{0,63}");

    private final Map<String, AgentTool> tools = new HashMap<>();
    private final StationService stations;

    @Inject
    public AgentToolRegistry(Set<AgentTool> bound, StationService stations) {
        this.stations = stations;
        for (var tool : bound) register(tool);
        register(new FinishTool());
    }

    private void register(AgentTool tool) {
        if (!TOOL_NAME.matcher(tool.name()).matches()) {
            throw new IllegalStateException(
                    "Agent tool name is not lower case words joined by underscores: " + tool.name());
        }
        if (tools.putIfAbsent(tool.name(), tool) != null) {
            throw new IllegalStateException("Two agent tools are named " + tool.name());
        }
    }

    /**
     * The tools of a toolset the member of a run may use, with finish always among them.
     *
     * @param names   the tools the toolset names; a name no tool carries is left out
     * @param context the run, whose member and station decide what is offered
     * @return the tools offered, in the order named, finish last
     */
    public List<AgentTool> offered(Collection<String> names, AgentContext context) {
        var offered = names.stream()
                .distinct()
                .filter(name -> !FinishTool.NAME.equals(name))
                .map(tools::get)
                .filter(tool -> tool != null && usableBy(tool, context.session()))
                .toList();
        return Stream.concat(offered.stream(), Stream.of(tools.get(FinishTool.NAME)))
                .toList();
    }

    /**
     * The write tool of a name, when the member of a session may use it now.
     *
     * @param name    the tool's name, as a pending action records it
     * @param session the member about to confirm a change of the tool
     * @return the tool, or empty when no write tool carries the name or the member lacks its permission or modules
     */
    public Optional<WriteTool> writeTool(String name, StationSession session) {
        return Optional.ofNullable(tools.get(name))
                .filter(WriteTool.class::isInstance)
                .map(WriteTool.class::cast)
                .filter(tool -> usableBy(tool, session));
    }

    private boolean usableBy(AgentTool tool, StationSession session) {
        boolean permitted = tool.permission().map(session::hasPermission).orElse(true);
        return permitted
                && tool.modules().stream().allMatch(module -> stations.isModuleEnabled(session.stationId(), module));
    }

    /**
     * The tools as the model is shown them.
     *
     * @param offered the tools a run is offered
     * @return one specification per tool, with its name, description and arguments
     */
    public static List<ToolSpecification> specifications(List<AgentTool> offered) {
        return offered.stream()
                .map(tool -> ToolSpecification.builder()
                        .name(tool.name())
                        .description(tool.description())
                        .parameters(tool.parameters())
                        .build())
                .toList();
    }
}
