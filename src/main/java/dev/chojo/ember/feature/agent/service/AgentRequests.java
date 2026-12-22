/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** What the start dialogs of the agents share: the topic, the note, the picked documents and the request lines. */
final class AgentRequests {
    static final int MAX_DOCUMENTS = 20;
    static final int MAX_TOPIC = 500;
    static final int MAX_NOTE = 1000;

    private AgentRequests() {}

    /**
     * The text of a field, stripped, empty when not given.
     *
     * @param limit the most characters it may hold
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_REQUEST_TOO_LONG} above it
     */
    static String text(@Nullable String value, int limit) {
        String text = Objects.requireNonNullElse(value, "").strip();
        if (text.length() > limit) throw AgentRefusal.AGENT_REQUEST_TOO_LONG.raise();
        return text;
    }

    /**
     * The documents the member picked, each once.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_REQUEST_TOO_LONG} for too many,
     *                                                     {@link AgentRefusal#AGENT_DOCUMENT_NOT_KNOWN} for a ref
     *                                                     that names none
     */
    static List<WikiDocumentRef> documents(@Nullable List<String> refs) {
        if (refs == null) return List.of();
        if (refs.size() > MAX_DOCUMENTS) throw AgentRefusal.AGENT_REQUEST_TOO_LONG.raise();
        return refs.stream()
                .map(ref -> WikiDocumentRef.parse(ref).orElseThrow(AgentRefusal.AGENT_DOCUMENT_NOT_KNOWN::raise))
                .distinct()
                .toList();
    }

    /** The lines of a request template, {@code key=text} each, by their key. */
    static Map<String, String> lines(String template) {
        return template.lines()
                .filter(line -> line.contains("="))
                .collect(Collectors.toMap(
                        line -> line.substring(0, line.indexOf('=')).strip(),
                        line -> line.substring(line.indexOf('=') + 1).strip(),
                        (first, second) -> first));
    }
}
