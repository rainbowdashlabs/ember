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
    /** An answer's question, its points and grading, and the answer itself only for the types whose content is counted. */
    private static final String HANDED_IN_ANSWER_COLUMNS = """
            a.question_id,
            CASE WHEN q.question_type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE', 'FILL_IN_THE_BLANK', 'CONNECT')
                 THEN a.answer::TEXT END AS answer,
            a.points::DOUBLE PRECISION AS points, a.graded""";

    /** Every answer of a handed in attempt, with its attempt as {@code t} and its question as {@code q}. */
    private static final String HANDED_IN_ANSWERS = """
            FROM quiz_test_answer a
            JOIN quiz_test_attempt t ON t.id = a.attempt_id
            JOIN quiz_question q ON q.id = a.question_id
            WHERE t.status IN ('SUBMITTED', 'GRADED')""";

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
                SELECT %s
                %s
                  AND q.catalog_id = :catalog_id
                  AND t.submitted_at >= q.content_changed_at;""", HANDED_IN_ANSWER_COLUMNS, HANDED_IN_ANSWERS)
                .single(call().bind("catalog_id", catalogId))
                .map(row -> new HandedInAnswer(
                        row.getInt("question_id"),
                        row.getString("answer"),
                        row.getObject("points", Double.class),
                        row.getBoolean("graded")))
                .all();
    }

    /**
     * The answers of a test's handed in attempts, each marked whether it still counts: handed in since its question's
     * content last changed. The answer itself comes along only for the types whose choices or wrong entries are
     * counted.
     */
    public List<TestAnswer> testAnswers(int testId) {
        return query("""
                SELECT %s, t.submitted_at >= q.content_changed_at AS counts
                %s
                  AND t.test_id = :test_id;""", HANDED_IN_ANSWER_COLUMNS, HANDED_IN_ANSWERS)
                .single(call().bind("test_id", testId))
                .map(row -> new TestAnswer(
                        new HandedInAnswer(
                                row.getInt("question_id"),
                                row.getString("answer"),
                                row.getObject("points", Double.class),
                                row.getBoolean("graded")),
                        row.getBoolean("counts")))
                .all();
    }

    /** How many attempts at a test were handed in and graded, and the average share of points of the graded ones. */
    public AttemptTally attemptTally(int testId) {
        return query("""
                SELECT count(*) FILTER (WHERE status IN ('SUBMITTED', 'GRADED')) AS handed_in,
                       count(*) FILTER (WHERE status = 'GRADED') AS graded,
                       avg(total_points / NULLIF(max_points, 0))
                           FILTER (WHERE status = 'GRADED')::DOUBLE PRECISION AS average_share
                FROM quiz_test_attempt
                WHERE test_id = :test_id;""")
                .single(call().bind("test_id", testId))
                .map(row -> new AttemptTally(
                        row.getInt("handed_in"), row.getInt("graded"), row.getObject("average_share", Double.class)))
                .first()
                .orElse(new AttemptTally(0, 0, null));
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
     * @param answer the answer
     * @param counts whether it was handed in since its question's content last changed
     */
    public record TestAnswer(HandedInAnswer answer, boolean counts) {}

    /**
     * @param handedIn     attempts handed in, graded or not
     * @param graded       attempts graded
     * @param averageShare the average share of points of the graded attempts, 0 to 1; absent without any
     */
    public record AttemptTally(
            int handedIn, int graded, @Nullable Double averageShare) {}

    /**
     * @param questionId the question
     * @param right      training answers that were right
     * @param partly     training answers that were partly right
     * @param wrong      training answers that were wrong
     */
    public record TrainingCounts(int questionId, int right, int partly, int wrong) {}
}
