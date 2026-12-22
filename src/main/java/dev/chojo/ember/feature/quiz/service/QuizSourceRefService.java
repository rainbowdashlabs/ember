/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.repository.QuizSourceRefRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.stream.Collectors;

/**
 * The wiki passages a question rests on: kept when a question is saved with them, read for the question's editor and
 * handed to the AI check as context.
 *
 * <p>A source names exactly one document, the station's own or one a partner shares, with its title and the passage.
 * One of the station's own has to be the station's; a partner's is kept as it was cited.
 */
@Singleton
public class QuizSourceRefService {
    static final int MAX_SOURCES = 10;
    static final int MAX_TITLE = 300;
    static final int MAX_EXCERPT = 600;

    private final QuizQuestionService questions;
    private final QuizSourceRefRepository repository;
    private final KnowledgeBaseService wiki;

    @Inject
    public QuizSourceRefService(
            QuizQuestionService questions, QuizSourceRefRepository repository, KnowledgeBaseService wiki) {
        this.questions = questions;
        this.repository = repository;
        this.wiki = wiki;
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

    /** A question's sources in their order; a document in the wiki's trash or deleted carries no file id. */
    public List<QuizSourceRef> sourcesOf(int questionId) {
        return repository.findByQuestion(questionId);
    }

    /**
     * A question's sources as lines of text for an AI reading the question: the document's title and the passage.
     *
     * @return the lines, empty for a question without sources
     */
    public String passagesOf(int questionId) {
        return sourcesOf(questionId).stream()
                .map(source -> "- " + source.title() + ": \"" + source.excerpt() + "\"")
                .collect(Collectors.joining("\n"));
    }
}
