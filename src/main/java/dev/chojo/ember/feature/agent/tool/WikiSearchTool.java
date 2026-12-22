/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.WikiHit;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.agent.service.AgentWikiService;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import tools.jackson.databind.JsonNode;

/** Searches the wiki the member may read, the station's own and what partners share, for documents on a topic. */
@Singleton
public class WikiSearchTool extends WikiTool {
    static final int DEFAULT_LIMIT = 10;
    static final int MAX_LIMIT = 25;

    private final AgentWikiService wiki;

    @Inject
    public WikiSearchTool(AgentWikiService wiki) {
        this.wiki = wiki;
    }

    @Override
    public String name() {
        return "wiki_search";
    }

    @Override
    public String description() {
        return "Full-text search over the wiki documents the member may read, including what partner stations share. "
                + "Returns each hit's ref, title, folder path, type, partner station and the matching passage. "
                + "Search with the words a document would use, in the language of the wiki.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder()
                .addStringProperty("query", "The words to search for")
                .addIntegerProperty("limit", "How many hits at most, 1 to " + MAX_LIMIT + ", default " + DEFAULT_LIMIT)
                .required("query")
                .build();
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        String query = arguments.path("query").asString("").strip();
        if (query.isEmpty()) return ToolOutcome.refused("A search needs a query.");
        int limit = Math.clamp(arguments.path("limit").asInt(DEFAULT_LIMIT), 1, MAX_LIMIT);
        var hits = wiki.search(context.session(), query, limit);
        var details = Json.MAPPER.createObjectNode().put("query", query).put("hits", hits.size());
        var titles = details.putArray("titles");
        hits.forEach(hit -> titles.add(hit.title()));
        if (hits.isEmpty()) return ToolOutcome.result("No document matches \"" + query + "\".", details);
        var text = new StringBuilder(DATA_NOTE).append("\n\n");
        hits.forEach(hit -> text.append(describe(hit)).append('\n'));
        return ToolOutcome.result(text.toString(), details);
    }

    private static String describe(WikiHit hit) {
        var line = new StringBuilder("- ref ")
                .append(hit.ref().text())
                .append(": title \"")
                .append(escaped(hit.title()))
                .append('"');
        if (!hit.type().isEmpty()) line.append(", type ").append(hit.type());
        if (!hit.path().isEmpty())
            line.append(", path \"").append(escaped(hit.path())).append('"');
        String station = hit.stationName();
        if (station != null)
            line.append(", shared by \"").append(escaped(station)).append('"');
        line.append("\n  <document>").append(escaped(hit.snippet())).append("</document>");
        return line.toString();
    }
}
