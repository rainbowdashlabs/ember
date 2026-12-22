/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.repository.AgentConventionRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * The convention documents of the agent: the wiki document holding a station's rules for the texts a kind of task
 * writes, chosen per run, with a default per kind of task that the start page preselects.
 *
 * <p>A document is only ever read as the member asking, so a default the member may not read is, for them, no
 * default at all, and a run never reads a convention its member could not open.
 */
@Singleton
public class AgentConventionService {
    private final AgentConventionRepository repository;
    private final AgentWikiService wiki;

    @Inject
    public AgentConventionService(AgentConventionRepository repository, AgentWikiService wiki) {
        this.repository = repository;
        this.wiki = wiki;
    }

    /**
     * The station's default for a kind of task, as the member sees it.
     *
     * @return the document, or empty when none is set or the member may not read it
     */
    public Optional<Convention> defaultFor(StationSession session, AgentToolset toolset) {
        return readableDefault(session, toolset).map(Convention::of);
    }

    /**
     * Sets or clears the station's default for a kind of task.
     *
     * @param ref the document as a ref, or {@code null} to clear the default
     * @return the default as it now stands
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_DOCUMENT_NOT_KNOWN} for a ref
     *                                                     that names no document, or the wiki's refusal for one the
     *                                                     member may not read
     */
    public Optional<Convention> set(StationSession session, AgentToolset toolset, @Nullable String ref) {
        if (ref == null || ref.isBlank()) {
            repository.clear(session.stationId(), toolset);
            return Optional.empty();
        }
        var document = wiki.document(session, parse(ref));
        repository.set(session.stationId(), toolset, document.ref().text());
        return Optional.of(Convention.of(document));
    }

    /**
     * The convention a run reads: the one the member chose. The start page preselects the default, so a run without
     * one is a run the member wanted without rules.
     *
     * @param chosen the document the member chose as a ref, or {@code null} for none
     * @return the document, or empty when none was chosen
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_DOCUMENT_NOT_KNOWN} for a ref
     *                                                     that names no document, or the wiki's refusal for one the
     *                                                     member may not read
     */
    public Optional<WikiDocument> forRun(StationSession session, @Nullable String chosen) {
        if (chosen == null || chosen.isBlank()) return Optional.empty();
        return Optional.of(wiki.document(session, parse(chosen)));
    }

    private Optional<WikiDocument> readableDefault(StationSession session, AgentToolset toolset) {
        var ref = repository.find(session.stationId(), toolset).flatMap(WikiDocumentRef::parse);
        if (ref.isEmpty()) return Optional.empty();
        try {
            return Optional.of(wiki.document(session, ref.get()));
        } catch (RefusalResponse unreadable) {
            return Optional.empty();
        }
    }

    private static WikiDocumentRef parse(String ref) {
        return WikiDocumentRef.parse(ref.strip()).orElseThrow(AgentRefusal.AGENT_DOCUMENT_NOT_KNOWN::raise);
    }

    /**
     * A convention document as the start dialog and the AI settings show it.
     *
     * @param ref   the document as the agent names it
     * @param title its title
     */
    public record Convention(String ref, String title) {
        static Convention of(WikiDocument document) {
            return new Convention(document.ref().text(), document.title());
        }
    }
}
