/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionReport;
import dev.chojo.ember.feature.quiz.entity.QuizReportSource;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * The notes members leave on quiz questions. Reads join the reporter's name rather than storing it,
 * so a member who renames themselves is named correctly on notes they wrote earlier.
 */
@Singleton
public class QuizQuestionReportRepository {
    private static final String REPORT_COLUMNS =
            "r.id, r.question_id, m.display_name AS reporter_name, r.note, r.created_at, r.source";

    public QuizQuestionReport create(int questionId, Integer memberId, String note) {
        return create(questionId, memberId, note, QuizReportSource.MEMBER);
    }

    /** Records a note of the given source; an AI finding has no member behind it. */
    public QuizQuestionReport create(int questionId, @Nullable Integer memberId, String note, QuizReportSource source) {
        return insertReturning(
                """
                WITH inserted AS (
                    INSERT INTO quiz_question_report(question_id, reported_by, note, source)
                    VALUES (:question_id, :reported_by, :note, :source)
                    RETURNING id, question_id, reported_by, note, created_at, source
                )
                SELECT %s FROM inserted r
                LEFT JOIN station_member m ON m.id = r.reported_by;""",
                call().bind("question_id", questionId)
                        .bind("reported_by", memberId)
                        .bind("note", note)
                        .bind("source", source.name()),
                QuizQuestionReport.map(),
                REPORT_COLUMNS);
    }

    /** Every open note on the questions of one catalog, oldest first. */
    public List<QuizQuestionReport> findByCatalog(int catalogId) {
        return query("""
                SELECT %s FROM quiz_question_report r
                JOIN quiz_question q ON q.id = r.question_id
                LEFT JOIN station_member m ON m.id = r.reported_by
                WHERE q.catalog_id = :catalog_id
                ORDER BY r.created_at;""", REPORT_COLUMNS)
                .single(call().bind("catalog_id", catalogId))
                .map(QuizQuestionReport.map())
                .all();
    }

    /**
     * The catalog a note belongs to, which is what the permission check needs before anybody may
     * read or acknowledge it.
     */
    public Optional<Integer> findCatalogOfReport(int reportId) {
        return query("""
                SELECT q.catalog_id FROM quiz_question_report r
                JOIN quiz_question q ON q.id = r.question_id
                WHERE r.id = :id;""")
                .single(call().bind("id", reportId))
                .map(row -> row.getInt("catalog_id"))
                .first();
    }

    public boolean delete(int id) {
        return deleteById("quiz_question_report", id);
    }

    /**
     * Replaces the open notes an AI check left on a question with the findings of a new check, in one statement,
     * so a failure leaves the old ones.
     */
    public void replaceAiFindings(int questionId, List<String> notes) {
        query("""
                WITH dropped AS (
                    DELETE FROM quiz_question_report WHERE question_id = :question_id AND source = 'AI'
                )
                INSERT INTO quiz_question_report(question_id, reported_by, note, source)
                SELECT :question_id, NULL, note, 'AI' FROM unnest(:notes) AS note;""")
                .single(call().bind("question_id", questionId).bind("notes", notes, PostgreSqlTypes.TEXT))
                .insert();
    }

    /**
     * Removes the named reports of one question; a named report of another question stays.
     *
     * @return how many were removed
     */
    public int deleteOfQuestion(int questionId, List<Integer> reportIds) {
        if (reportIds.isEmpty()) return 0;
        return query("DELETE FROM quiz_question_report WHERE question_id = :question_id AND id = ANY(:ids);")
                .single(call().bind("question_id", questionId).bind("ids", reportIds, PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }
}
