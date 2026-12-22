/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.agent.service.AgentWikiService;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import tools.jackson.databind.JsonNode;

/**
 * Reads a wiki document in pages, as far as the run's reading budget allows. PDFs and presentations are read from
 * the text extracted when they were uploaded; a document without text is answered with a note that it has none.
 *
 * <p>Every later page of a document comes from the text its first read fetched, so the parts a run read always
 * belong to one version of it, even when somebody edits it while the run goes on.
 */
@Singleton
public class WikiReadTool extends WikiTool {
    private final AgentWikiService wiki;

    @Inject
    public WikiReadTool(AgentWikiService wiki) {
        this.wiki = wiki;
    }

    @Override
    public String name() {
        return "wiki_read";
    }

    @Override
    public String description() {
        return "Reads the text of a wiki document by its ref, one page at a time. Returns the title, folder path, "
                + "type and the characters from offset on. Read further pages with the offset it names. Reading is "
                + "limited per task, so read what the task needs rather than everything.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder()
                .addStringProperty("ref", "The document's ref, as a search or listing named it")
                .addIntegerProperty("offset", "The first character to read, default 0")
                .addIntegerProperty("length", "How many characters to read at most, default one page")
                .required("ref")
                .build();
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        var ref = WikiDocumentRef.parse(arguments.path("ref").asString(""));
        if (ref.isEmpty()) return ToolOutcome.refused("The ref is not one a search or listing named.");
        var log = context.state(WikiReadLog.class, WikiReadLog::new);
        var document = log.find(ref.get())
                .map(WikiReadLog.ReadDocument::document)
                .orElseGet(() -> wiki.document(context.session(), ref.get()));
        String text = document.text();
        if (text.isBlank()) {
            return ToolOutcome.result(
                    DATA_NOTE + "\n\nThe document \"" + escaped(document.title())
                            + "\" has no readable text, as for a picture or a scanned PDF.",
                    details(document, 0, 0));
        }
        int offset = Math.max(0, arguments.path("offset").asInt(0));
        if (offset >= text.length()) {
            return ToolOutcome.refused(
                    "The document has " + text.length() + " characters; offset " + offset + " is past its end.");
        }
        var budget = context.readBudget();
        int length = arguments.path("length").asInt(budget.pageCharacters());
        int granted = budget.take(Math.min(Math.max(1, length), text.length() - offset));
        if (granted == 0) {
            return ToolOutcome.refused(
                    "The reading limit of this task is used up. Work with what was read and " + "finish.");
        }
        int end = offset + granted;
        log.record(document, offset, end);
        return ToolOutcome.result(page(document, offset, end), details(document, offset, end));
    }

    private static String page(WikiDocument document, int from, int to) {
        String total = String.valueOf(document.text().length());
        var text = new StringBuilder(DATA_NOTE)
                .append("\n\n<document ref=\"")
                .append(document.ref().text())
                .append("\" title=\"")
                .append(escaped(document.title()))
                .append("\" type=\"")
                .append(document.type())
                .append('"');
        Integer version = document.version();
        if (version != null) text.append(" version=\"").append(version).append('"');
        if (!document.path().isEmpty())
            text.append(" path=\"").append(escaped(document.path())).append('"');
        String station = document.stationName();
        if (station != null)
            text.append(" sharedBy=\"").append(escaped(station)).append('"');
        text.append(">\n")
                .append(escaped(document.text().substring(from, to)))
                .append("\n</document>\n\nCharacters ")
                .append(from)
                .append(" to ")
                .append(to)
                .append(" of ")
                .append(total)
                .append('.');
        if (to < document.text().length())
            text.append(" Continue with offset ").append(to).append('.');
        return text.toString();
    }

    private static JsonNode details(WikiDocument document, int from, int to) {
        var details = Json.MAPPER
                .createObjectNode()
                .put("ref", document.ref().text())
                .put("title", document.title())
                .put("from", from)
                .put("to", to)
                .put("total", document.text().length());
        String station = document.stationName();
        if (station != null) details.put("sharedBy", station);
        return details;
    }
}
