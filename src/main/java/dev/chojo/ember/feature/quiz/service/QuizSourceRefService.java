/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.knowledgebase.entity.KbAccessLevel;
import dev.chojo.ember.feature.knowledgebase.service.KbAccessService;
import dev.chojo.ember.feature.knowledgebase.service.KbGuards;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseFederationService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.entity.StoredQuizSource;
import dev.chojo.ember.feature.quiz.repository.QuizSourceRefRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The wiki passages a question rests on: kept when a question is saved with them, read for the question's editor and
 * handed to the AI check as context. Reading them follows the reader's wiki rights at that moment: a passage of a
 * document the reader may not open stays hidden, so a question never shows more of the wiki than the wiki would.
 *
 * <p>A source names exactly one document, the station's own or one a partner shares, with its title and the passage.
 * One of the station's own has to be the station's; a partner's is kept as it was cited.
 */
@Singleton
public class QuizSourceRefService {
    static final int MAX_SOURCES = 10;
    static final int MAX_TITLE = 300;
    static final int MAX_EXCERPT = 600;

    private static final Logger log = LoggerFactory.getLogger(QuizSourceRefService.class);

    private final QuizQuestionService questions;
    private final QuizSourceRefRepository repository;
    private final KnowledgeBaseService wiki;
    private final KbAccessService access;
    private final KnowledgeBaseFederationService partners;

    @Inject
    public QuizSourceRefService(
            QuizQuestionService questions,
            QuizSourceRefRepository repository,
            KnowledgeBaseService wiki,
            KbAccessService access,
            KnowledgeBaseFederationService partners) {
        this.questions = questions;
        this.repository = repository;
        this.wiki = wiki;
        this.access = access;
        this.partners = partners;
    }

    /**
     * Creates a question with the sources it rests on. The sources are checked before the question is created.
     *
     * @param stationId the station the question's catalog belongs to
     * @param sources   the sources, or {@code null} for none
     * @return the created question
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link QuizRefusal#QUIZ_SOURCE_NOT_FITTING} for a source
     *                                                     out of shape, {@link QuizRefusal#QUIZ_SOURCE_DOCUMENT_NOT_HERE}
     *                                                     for a document of another station
     */
    public QuizQuestion create(int stationId, CreateQuestionCommand command, @Nullable List<QuizSourceRef> sources) {
        var checked = sources == null ? List.<QuizSourceRef>of() : sources;
        if (checked.size() > MAX_SOURCES) throw QuizRefusal.QUIZ_SOURCE_NOT_FITTING.raise();
        checked.forEach(source -> check(stationId, source));
        return Transactions.call(() -> {
            var question = questions.createNewQuestion(command);
            if (!checked.isEmpty()) repository.insert(question.id(), checked);
            return question;
        });
    }

    private void check(int stationId, @Nullable QuizSourceRef source) {
        if (source == null) throw QuizRefusal.QUIZ_SOURCE_NOT_FITTING.raise();
        boolean own = source.fileId() != null && source.partnerStationUid() == null && source.partnerFileId() == null;
        boolean shared =
                source.fileId() == null && source.partnerStationUid() != null && source.partnerFileId() != null;
        boolean fits = (own || shared) && filled(source.title(), MAX_TITLE) && filled(source.excerpt(), MAX_EXCERPT);
        if (!fits) throw QuizRefusal.QUIZ_SOURCE_NOT_FITTING.raise();
        Integer fileId = source.fileId();
        if (fileId != null
                && wiki.findFile(fileId)
                        .filter(file -> file.stationId() == stationId)
                        .isEmpty()) {
            throw QuizRefusal.QUIZ_SOURCE_DOCUMENT_NOT_HERE.raise();
        }
    }

    private static boolean filled(@Nullable String text, int limit) {
        return text != null && !text.isBlank() && text.length() <= limit;
    }

    /**
     * A question's sources in their order, as far as the reader may open their documents now. A document in the
     * wiki's trash or deleted carries no file id and stays as it was cited.
     *
     * @param reader the member reading the question, whose wiki rights decide
     * @return the sources the reader may see, and how many others the question rests on
     */
    public QuestionSources sourcesFor(StationSession reader, int questionId) {
        var all = repository.findByQuestion(questionId);
        var asked = new HashMap<PartnerFile, Boolean>();
        var readable = all.stream()
                .filter(stored -> readable(reader, stored, asked))
                .map(StoredQuizSource::source)
                .toList();
        return new QuestionSources(readable, all.size() - readable.size());
    }

    /**
     * A question's sources as lines of text for an AI reading the question: the document's title and the passage,
     * only of the documents the member running the AI may open.
     *
     * @return the lines, empty for a question without sources the member may see
     */
    public String passagesOf(StationSession reader, int questionId) {
        return sourcesFor(reader, questionId).sources().stream()
                .map(source -> "- " + source.title() + ": \"" + source.excerpt() + "\"")
                .collect(Collectors.joining("\n"));
    }

    /**
     * Whether a reader may see a source: one of the station's own documents they may open, in the trash or not, one a
     * partner shares to their user type, or one whose document is deleted for good. A partner that cannot be asked
     * counts as a no.
     *
     * @param asked what each partner document already answered within this reading, so one is asked once
     */
    private boolean readable(StationSession reader, StoredQuizSource stored, Map<PartnerFile, Boolean> asked) {
        Integer fileId = stored.storedFileId();
        if (fileId != null) {
            return access.effectiveLevel(KbGuards.accessOf(reader, access), null, fileId)
                    .covers(KbAccessLevel.READ);
        }
        var source = stored.source();
        UUID partner = source.partnerStationUid();
        Integer partnerFileId = source.partnerFileId();
        if (partner == null || partnerFileId == null) return true;
        return asked.computeIfAbsent(
                new PartnerFile(partner, partnerFileId), key -> partnerAllows(reader, key.partner(), key.fileId()));
    }

    private boolean partnerAllows(StationSession reader, UUID partner, int partnerFileId) {
        try {
            partners.getFederatedKbFile(reader.stationId(), partner, partnerFileId, reader.userType());
            return true;
        } catch (RefusalResponse refused) {
            return false;
        } catch (RuntimeException unreachable) {
            log.debug("Partner {} could not be asked about a question source", partner, unreachable);
            return false;
        }
    }

    private record PartnerFile(UUID partner, int fileId) {}

    /**
     * The sources of a question as one reader sees them.
     *
     * @param sources the sources the reader may see, in their order
     * @param hidden  how many more the question rests on, in documents the reader may not open
     */
    public record QuestionSources(List<QuizSourceRef> sources, int hidden) {}
}
