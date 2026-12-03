/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.quiz.entity.QuizPaperSheet;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * The printed sheets of quiz tests.
 */
@Singleton
public class QuizPaperSheetRepository {
    private static final String COLUMNS =
            "id, test_id, code, member_id, printed_by, printed_at, snapshot::text AS snapshot, attempt_id, voided_at";

    public QuizPaperSheet create(
            int testId, String code, @Nullable Integer memberId, @Nullable Integer printedBy, String snapshot) {
        return insertReturning(
                """
                INSERT INTO quiz_paper_sheet(test_id, code, member_id, printed_by, snapshot)
                VALUES (:test_id, :code, :member_id, :printed_by, :snapshot::JSONB)
                RETURNING %s;""",
                call().bind("test_id", testId)
                        .bind("code", code)
                        .bind("member_id", memberId)
                        .bind("printed_by", printedBy)
                        .bind("snapshot", snapshot),
                QuizPaperSheet.map(),
                COLUMNS);
    }

    public Optional<QuizPaperSheet> findByCode(String code) {
        return query("SELECT %s FROM quiz_paper_sheet WHERE code = :code;", COLUMNS)
                .single(call().bind("code", code))
                .map(QuizPaperSheet.map())
                .first();
    }

    public List<QuizPaperSheet> findByTest(int testId) {
        return query("SELECT %s FROM quiz_paper_sheet WHERE test_id = :test_id ORDER BY id;", COLUMNS)
                .single(call().bind("test_id", testId))
                .map(QuizPaperSheet.map())
                .all();
    }

    public boolean setAttempt(int id, int attemptId) {
        return query("UPDATE quiz_paper_sheet SET attempt_id = :attempt_id WHERE id = :id AND attempt_id IS NULL;")
                .single(call().bind("id", id).bind("attempt_id", attemptId))
                .update()
                .changed();
    }

    /**
     * Deletes sheets by their codes, for a print whose document could not be built.
     */
    public void deleteByCodes(List<String> codes) {
        query("DELETE FROM quiz_paper_sheet WHERE code = ANY(:codes);")
                .single(call().bind("codes", codes, PostgreSqlTypes.TEXT))
                .delete();
    }

    public boolean voidSheet(int id) {
        return query("UPDATE quiz_paper_sheet SET voided_at = now() WHERE id = :id AND voided_at IS NULL;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }
}
