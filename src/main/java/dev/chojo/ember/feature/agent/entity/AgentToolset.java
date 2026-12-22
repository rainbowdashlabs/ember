/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import java.util.List;

/** The kinds of task the agent works through, each with its own tools, instructions and start dialog. */
public enum AgentToolset {
    /** Proposes quiz questions for a catalog from the wiki. */
    QUESTIONS("wiki_search", "wiki_list", "wiki_read", "catalog_overview", "question_types", "propose_question");

    private final List<String> tools;

    AgentToolset(String... tools) {
        this.tools = List.of(tools);
    }

    /** The names of the tools a run of this kind is offered, as far as the member may use them. */
    public List<String> tools() {
        return tools;
    }
}
