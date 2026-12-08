/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Reads what the statistics of a catalog's questions are made of: the answers handed in to tests and the training
 * counts, each only from since the question's content last changed. Nothing is stored for them.
 */
@Singleton
public class QuizStatisticsRepository {

    /** Since when each question of a catalog counts answers. */
    public List<ContentSince> contentSince(int catalogId) {
        return query("SELECT id, content_changed_at FROM quiz_question WHERE catalog_id = :catalog_id;")
                .single(call().bind("catalog_id", catalogId))
                .map(row -> new ContentSince(row.getInt("id"), row.get("content_changed_at", INSTANT_TIMESTAMP)))
                .all();
    }

    /**
     * The answers to the catalog's questions in attempts handed in since each question's content last changed. The
     * answer itself comes along only for the types whose choices or wrong entries are counted.
     */
    public List<HandedInAnswer> handedInAnswers(int catalogId) {
        return query("""
                SELECT a.question_id,
                       CASE WHEN q.question_type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE', 'FILL_IN_THE_BLANK', 'CONNECT')
                            THEN a.answer::TEXT END AS answer,
                       a.points::DOUBLE PRECISION AS points, a.graded
                FROM quiz_test_answer a
                JOIN quiz_test_attempt t ON t.id = a.attempt_id
                JOIN quiz_question q ON q.id = a.question_id
                WHERE q.catalog_id = :catalog_id
                  AND t.status IN ('SUBMITTED', 'GRADED')
                  AND t.submitted_at >= q.content_changed_at;""")
                .single(call().bind("catalog_id", catalogId))
                .map(row -> new HandedInAnswer(
                        row.getInt("question_id"),
                        row.getString("answer"),
                        row.getObject("points", Double.class),
                        row.getBoolean("graded")))
                .all();
    }

    /** The training answers to the catalog's questions given since each question's content last changed. */
    public List<TrainingCounts> trainingCounts(int catalogId) {
        return query("""
                SELECT p.question_id,
                       sum(p.right_count) AS right_count,
                       sum(p.partly_count) AS partly_count,
                       sum(p.wrong_count) AS wrong_count
                FROM quiz_training_progress p
                JOIN quiz_question q ON q.id = p.question_id
                WHERE q.catalog_id = :catalog_id AND p.last_answered_at >= q.content_changed_at
                GROUP BY p.question_id;""")
                .single(call().bind("catalog_id", catalogId))
                .map(row -> new TrainingCounts(
                        row.getInt("question_id"),
                        row.getInt("right_count"),
                        row.getInt("partly_count"),
                        row.getInt("wrong_count")))
                .all();
    }

    /**
     * @param questionId the question
     * @param since      when its content last changed
     */
    public record ContentSince(int questionId, Instant since) {}

    /**
     * @param questionId the question
     * @param answer     the answer as handed in, as JSON; absent for a type whose answers are not counted
     * @param points     the points it earned, absent while it is not graded
     * @param graded     whether it is graded
     */
    public record HandedInAnswer(
            int questionId,
            @Nullable String answer,
            @Nullable Double points,
            boolean graded) {}

    /**
     * @param questionId the question
     * @param right      training answers that were right
     * @param partly     training answers that were partly right
     * @param wrong      training answers that were wrong
     */
    public record TrainingCounts(int questionId, int right, int partly, int wrong) {}
}
