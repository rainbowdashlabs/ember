/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Singleton;
import tools.jackson.databind.JsonNode;

import java.util.stream.Collectors;

/** Shows the catalog the questions are for: its name, description, categories, the limits and the titles it holds. */
@Singleton
public class CatalogOverviewTool extends QuestionTool {
    static final int LISTED_TITLES = 300;

    @Override
    public String name() {
        return "catalog_overview";
    }

    @Override
    public String description() {
        return "Shows the catalog the questions are for: its name and description, the categories with their ids, "
                + "how many questions to propose, the difficulty range, the allowed types and the titles of the "
                + "questions it already holds, which must not be repeated.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder().build();
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        var brief = brief(context);
        var text = new StringBuilder("Catalog: ").append(brief.catalogName()).append('\n');
        if (!brief.catalogDescription().isBlank()) {
            text.append("Description: ").append(brief.catalogDescription()).append('\n');
        }
        text.append("Questions to propose: ")
                .append(brief.count())
                .append("\nDifficulty: levels ")
                .append(brief.difficultyMin())
                .append(" to ")
                .append(brief.difficultyMax())
                .append(" of 10\nAllowed types: ")
                .append(brief.types().stream().map(Enum::name).collect(Collectors.joining(", ")))
                .append("\nQuestions without a wiki source: ")
                .append(brief.generalKnowledge() ? "allowed, marked as general knowledge" : "not allowed")
                .append('\n');
        Integer category = brief.categoryId();
        if (category != null)
            text.append("Default category id: ").append(category).append('\n');
        if (!brief.categories().isEmpty()) text.append("Categories:\n");
        brief.categories().forEach(each -> text.append("- id ")
                .append(each.id())
                .append(": ")
                .append(each.name())
                .append('\n'));
        var titles = brief.existingTitles();
        text.append("Questions the catalog holds (").append(titles.size()).append("):\n");
        titles.stream()
                .limit(LISTED_TITLES)
                .forEach(title -> text.append("- ").append(title).append('\n'));
        if (titles.size() > LISTED_TITLES) {
            text.append("... and ").append(titles.size() - LISTED_TITLES).append(" more\n");
        }
        var details = Json.MAPPER
                .createObjectNode()
                .put("catalog", brief.catalogName())
                .put("questions", titles.size());
        return ToolOutcome.result(text.toString(), details);
    }
}
