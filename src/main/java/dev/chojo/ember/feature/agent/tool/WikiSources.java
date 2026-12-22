/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.ProposedQuestion;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The wiki passages something the agent writes rests on. A source names a document by the ref wiki_read gave it and
 * quotes a passage of it; it is taken only when the run read that document and the passage stands word for word in
 * what was read, so no source points at text the agent never saw.
 */
final class WikiSources {
    static final int MIN_PASSAGE = 10;
    static final int MAX_PASSAGE = 600;

    private WikiSources() {}

    /**
     * The argument a tool takes its sources in.
     *
     * @param description what the sources are for, written for the model
     */
    static JsonArraySchema parameter(String description) {
        var source = JsonObjectSchema.builder()
                .addStringProperty("ref", "The document's ref, as wiki_read named it")
                .addStringProperty(
                        "passage", "The passage quoted word for word, at most " + MAX_PASSAGE + " characters")
                .required("ref", "passage")
                .build();
        return JsonArraySchema.builder().description(description).items(source).build();
    }

    /**
     * The sources the model named, with a problem added for each that is not taken.
     *
     * @param node     the sources argument, a list
     * @param problems where a source that is not taken leaves the reason, written for the model
     */
    static List<ProposedQuestion.Source> of(JsonNode node, AgentContext context, List<String> problems) {
        if (node.isMissingNode() || node.isNull()) return List.of();
        if (!node.isArray()) {
            problems.add("The sources have to be a list.");
            return List.of();
        }
        var log = context.state(WikiReadLog.class, WikiReadLog::new);
        var sources = new ArrayList<ProposedQuestion.Source>();
        for (var entry : node) {
            sourceOf(entry, log).ifPresentOrElse(sources::add, () -> problems.add(problemOf(entry, log)));
        }
        return sources;
    }

    private static Optional<ProposedQuestion.Source> sourceOf(JsonNode entry, WikiReadLog log) {
        var ref = WikiDocumentRef.parse(entry.path("ref").asString(""));
        String passage = passageOf(entry);
        if (ref.isEmpty() || passage.length() < MIN_PASSAGE || passage.length() > MAX_PASSAGE) return Optional.empty();
        return log.find(ref.get())
                .filter(read -> normalized(read.readText()).contains(normalized(passage)))
                .map(read -> ProposedQuestion.Source.of(read.document(), passage));
    }

    private static String problemOf(JsonNode entry, WikiReadLog log) {
        String refText = entry.path("ref").asString("");
        var ref = WikiDocumentRef.parse(refText);
        String passage = passageOf(entry);
        if (ref.isEmpty()) return "The source ref \"" + refText + "\" is not one wiki_read named.";
        if (log.find(ref.get()).isEmpty()) return "The source " + refText + " was never read; read it first.";
        if (passage.length() < MIN_PASSAGE || passage.length() > MAX_PASSAGE) {
            return "A source passage has to be " + MIN_PASSAGE + " to " + MAX_PASSAGE + " characters long.";
        }
        return "The passage given for " + refText + " is not in what was read of it; quote it word for word.";
    }

    private static String passageOf(JsonNode entry) {
        return WikiTool.unescaped(entry.path("passage").asString("")).strip();
    }

    /** Text in lower case with its runs of white space made one space, so a quote is found despite line breaks. */
    static String normalized(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }
}
