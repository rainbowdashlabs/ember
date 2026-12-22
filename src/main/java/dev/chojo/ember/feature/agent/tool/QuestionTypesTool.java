/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import tools.jackson.databind.JsonNode;

/**
 * Describes every question type the person allowed, with the schema of its config and the rules its parts follow,
 * taken from the same prompts the single-prompt generation uses.
 */
@Singleton
public class QuestionTypesTool extends QuestionTool {
    static final String HOW_TO_READ = "Each section below describes one allowed type in the words written for a "
            + "single-prompt generation. Ignore its instructions on the number of questions and on answering with a "
            + "JSON array: hand every question to propose_question one at a time, with the title as title and the "
            + "object shown under \"config\" as config.";

    private final AiService ai;

    @Inject
    public QuestionTypesTool(AiService ai) {
        this.ai = ai;
    }

    @Override
    public String name() {
        return "question_types";
    }

    @Override
    public String description() {
        return "Describes every allowed question type: what its config looks like and which rules its parts "
                + "follow. Read it before proposing questions.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder().build();
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        var brief = brief(context);
        var text = new StringBuilder(HOW_TO_READ).append('\n');
        var details = Json.MAPPER.createObjectNode();
        var types = details.putArray("types");
        for (var type : brief.types()) {
            types.add(type.name());
            text.append("\n## ")
                    .append(type.name())
                    .append("\n")
                    .append(ai.typePrompt(type, brief.locale()).strip())
                    .append('\n');
        }
        return ToolOutcome.result(text.toString(), details);
    }
}
