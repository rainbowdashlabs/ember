/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.agent.entity.QuestionBrief;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.AgentTool;
import dev.chojo.ember.feature.station.entity.StationModule;

import java.util.Optional;
import java.util.Set;

/**
 * What the question agent's own tools share: the permission to use the question agent, the quiz module, and the
 * brief the run was started with, which holds the catalog and the person's limits.
 */
abstract class QuestionTool implements AgentTool {

    @Override
    public Optional<StationPermission> permission() {
        return Optional.of(StationPermission.AI_AGENT_QUESTIONS);
    }

    @Override
    public Set<StationModule> modules() {
        return Set.of(StationModule.QUIZ);
    }

    @Override
    public boolean writes() {
        return false;
    }

    /**
     * The brief of the run.
     *
     * @throws IllegalStateException when the run was started without one, which only a wrong toolset does
     */
    static QuestionBrief brief(AgentContext context) {
        return context.find(QuestionBrief.class)
                .orElseThrow(() -> new IllegalStateException("The run carries no question brief"));
    }
}
