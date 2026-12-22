/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The wiki documents a run has read, and which parts of them, kept on the run's context. A tool that names its
 * sources checks them against this log, so the agent can only cite what it actually read.
 */
public final class WikiReadLog {
    private final Map<WikiDocumentRef, ReadDocument> documents = new ConcurrentHashMap<>();

    /**
     * Records that a part of a document was read.
     *
     * @param from the first character read
     * @param to   the character after the last one read
     */
    public void record(WikiDocument document, int from, int to) {
        documents
                .computeIfAbsent(document.ref(), _ -> new ReadDocument(document, new ArrayList<>()))
                .parts()
                .add(new Part(from, to));
    }

    /** A document the run read, with the parts it read. */
    public Optional<ReadDocument> find(WikiDocumentRef ref) {
        return Optional.ofNullable(documents.get(ref));
    }

    /** Every document the run read. */
    public Collection<ReadDocument> all() {
        return List.copyOf(documents.values());
    }

    /**
     * A document the run read.
     *
     * @param document the document as it was read
     * @param parts    the parts read, in the order they were read
     */
    public record ReadDocument(WikiDocument document, List<Part> parts) {

        /** The text of the parts read, in the order of the document, overlapping parts once. */
        public String readText() {
            String text = document.text();
            var sorted = parts.stream()
                    .sorted((first, second) -> Integer.compare(first.from(), second.from()))
                    .toList();
            var read = new StringBuilder();
            int reached = 0;
            for (var part : sorted) {
                int from = Math.max(part.from(), reached);
                int to = Math.min(part.to(), text.length());
                if (from < to) {
                    if (!read.isEmpty() && part.from() > reached) read.append('\n');
                    read.append(text, from, to);
                }
                reached = Math.max(reached, to);
            }
            return read.toString();
        }
    }

    /**
     * A part of a document that was read.
     *
     * @param from the first character
     * @param to   the character after the last
     */
    public record Part(int from, int to) {}
}
