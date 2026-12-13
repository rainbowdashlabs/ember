/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionReport;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionReportRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

/**
 * The notes members leave on a question while training.
 *
 * <p>A note has no state of its own: it exists while something about the question is unsettled and
 * is deleted once whoever maintains the catalog has acknowledged it. That keeps the list on a
 * catalog a list of open business rather than an archive nobody reads.
 */
@Singleton
public class QuizQuestionReportService {
    private static final Logger log = LoggerFactory.getLogger(QuizQuestionReportService.class);
    /** The longest a note is kept, from a member or an AI check; anything beyond is cut off. */
    public static final int MAX_NOTE_LENGTH = 2000;

    private final QuizQuestionReportRepository reportRepository;
    private final MemberNameResolver names;

    @Inject
    public QuizQuestionReportService(QuizQuestionReportRepository reportRepository, MemberNameResolver names) {
        this.reportRepository = reportRepository;
        this.names = names;
    }

    /**
     * Records what a member says is wrong with a question.
     *
     * @param memberId who is saying it, or {@code null} when the member cannot be resolved
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the note is empty, because a note without a
     *                                             reason gives whoever reads it nothing to act on
     */
    public QuizQuestionReport report(int questionId, @Nullable Integer memberId, String note) {
        String trimmed = note != null ? note.trim() : "";
        if (trimmed.isEmpty()) throw QuizRefusal.QUIZ_QUESTION_NOTE_EMPTY.raise();
        if (trimmed.length() > MAX_NOTE_LENGTH) trimmed = trimmed.substring(0, MAX_NOTE_LENGTH);

        var report = reportRepository.create(questionId, memberId, trimmed);
        log.info("Question {} was reported by member {}", questionId, memberId);
        return named(report);
    }

    /**
     * The open notes on the questions of one catalog, oldest first, each under what its reporter is called now.
     *
     * @param catalogId the catalog
     * @return the notes
     */
    public List<QuizQuestionReport> findByCatalog(int catalogId) {
        return reportRepository.findByCatalog(catalogId).stream()
                .map(this::named)
                .toList();
    }

    /** A note under what its reporter is called now, empty for an AI finding or a member who has left. */
    private QuizQuestionReport named(QuizQuestionReport report) {
        Integer member = report.reportedBy();
        if (member == null) return report;
        String name = names.called(member);
        return report.named(name == null ? "" : name);
    }

    public Optional<Integer> findCatalogOfReport(int reportId) {
        return reportRepository.findCatalogOfReport(reportId);
    }

    /**
     * Acknowledges the named notes of a question at once, as saving a question that answers them does. A named note
     * of another question is left alone.
     */
    public void resolve(int questionId, @Nullable List<Integer> reportIds) {
        if (reportIds == null || reportIds.isEmpty()) return;
        int removed = reportRepository.deleteOfQuestion(questionId, List.copyOf(reportIds));
        log.info("Saving question {} acknowledged {} of its reports", questionId, removed);
    }

    /** Acknowledges a note, which is what removes it. */
    public boolean acknowledge(int reportId) {
        boolean deleted = reportRepository.delete(reportId);
        if (deleted) {
            log.info("Question report {} was acknowledged", reportId);
        } else {
            log.warn("Acknowledging question report {} affected zero rows", reportId);
        }
        return deleted;
    }
}
