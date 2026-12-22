/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestFrozenQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestSection;
import dev.chojo.ember.feature.quiz.entity.QuizTestSectionSource;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.exists;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

@Singleton
public class QuizTestRepository {

    private static final String TEST_COLUMNS =
            "t.id, t.station_id, t.title, t.description, t.status, t.time_limit, t.shuffle, t.forced, t.start_at, t.end_at, t.created_by, t.created_at, t.updated_at, t.restriction_mode, EXISTS(SELECT 1 FROM quiz_test_restriction r WHERE r.test_id = t.id) AS restricted";
    private static final String TEST_COLUMNS_BARE =
            "id, station_id, title, description, status, time_limit, shuffle, forced, start_at, end_at, created_by, created_at, updated_at, restriction_mode, EXISTS(SELECT 1 FROM quiz_test_restriction r WHERE r.test_id = id) AS restricted";
    private static final String TEST_VISIBLE_FOR_MEMBER =
            RestrictionSql.visibleFor(RestrictionType.QUIZ_TEST, "t.id", ":member_id", ":is_manager");
    private static final String QUIZ_TEST_SECTION_COLUMNS = "id, test_id, title, description, position";
    private static final String QUIZ_TEST_SECTION_SOURCE_COLUMNS =
            "id, section_id, catalog_id, question_count, min_difficulty, max_difficulty, ARRAY(SELECT c.category_id FROM quiz_test_section_source_category c"
                    + " WHERE c.source_id = quiz_test_section_source.id ORDER BY c.category_id) AS category_ids";
    private static final String QUIZ_TEST_ATTEMPT_COLUMNS =
            "id, test_id, member_id, status, started_at, submitted_at, graded_at, graded_by, total_points, max_points,"
                    + " EXISTS(SELECT 1 FROM quiz_paper_sheet sheet WHERE sheet.attempt_id = quiz_test_attempt.id)"
                    + " AS on_paper, background_count, link_token_hash IS NOT NULL AS link_bound";
    private static final String QUIZ_TEST_ATTEMPT_QUESTION_COLUMNS =
            "id, attempt_id, question_id, section_id, position";
    private static final String QUIZ_TEST_ANSWER_COLUMNS =
            "id, attempt_id, question_id, section_id, answer, points, graded, position, ai_points, ai_reason, ai_beyond_samples, ai_proposed_at, ai_parts::TEXT AS ai_parts";
    private static final String QUIZ_TEST_FROZEN_QUESTION_COLUMNS = "id, test_id, question_id, section_id, position";

    public List<QuizTest> findByStation(int stationId) {
        return query("""
                SELECT %s
                FROM quiz_test t
                WHERE t.station_id = :station_id
                ORDER BY t.created_at DESC;""", TEST_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(QuizTest.map())
                .all();
    }

    /**
     * The station's tests a member may see: all of them for a test manager, otherwise those whose
     * restrictions take the member in.
     *
     * @param manager whether the member manages tests, taken from their resolved permissions
     */
    public List<QuizTest> findByStationForMember(int stationId, int memberId, boolean manager) {
        return query("""
                SELECT %s
                FROM quiz_test t
                WHERE t.station_id = :station_id
                  AND %s
                ORDER BY t.created_at DESC;""", TEST_COLUMNS, TEST_VISIBLE_FOR_MEMBER)
                .single(call().bind("station_id", stationId)
                        .bind("member_id", memberId)
                        .bind("is_manager", manager))
                .map(QuizTest.map())
                .all();
    }

    public Optional<QuizTest> findById(int id) {
        return query("""
                SELECT %s
                FROM quiz_test t
                WHERE t.id = :id;""", TEST_COLUMNS)
                .single(call().bind("id", id))
                .map(QuizTest.map())
                .first();
    }

    public List<QuizTest> findForcedPending(int stationId, int memberId) {
        return query("""
                SELECT %s
                FROM quiz_test t
                WHERE t.station_id = :station_id
                  AND t.forced = TRUE
                  AND t.status = 'ACTIVE'
                  AND (t.start_at IS NULL OR t.start_at <= now())
                  AND (t.end_at IS NULL OR t.end_at >= now() OR EXISTS (
                      SELECT 1 FROM quiz_test_member_access access
                      WHERE access.test_id = t.id AND access.member_id = :member_id
                        AND (access.closes_at IS NULL OR access.closes_at > now())))
                  AND NOT exists (
                      SELECT 1 FROM quiz_test_attempt a
                      WHERE a.test_id = t.id AND a.member_id = :member_id
                        AND a.status IN ('SUBMITTED', 'GRADED'))
                ORDER BY t.title;""", TEST_COLUMNS)
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(QuizTest.map())
                .all();
    }

    public QuizTest create(
            int stationId,
            String title,
            String description,
            @Nullable Integer timeLimit,
            boolean shuffle,
            boolean forced,
            int createdBy) {
        return create(stationId, title, description, timeLimit, shuffle, forced, null, null, createdBy);
    }

    /**
     * Creates a test open from {@code startAt} until {@code endAt}; either may be left out.
     */
    public QuizTest create(
            int stationId,
            String title,
            String description,
            @Nullable Integer timeLimit,
            boolean shuffle,
            boolean forced,
            @Nullable Instant startAt,
            @Nullable Instant endAt,
            int createdBy) {
        return insertReturning(
                """
                INSERT INTO quiz_test(station_id, title, description, time_limit, shuffle, forced, start_at, end_at, created_by)
                VALUES (:station_id, :title, :description, :time_limit, :shuffle, :forced, :start_at, :end_at, :created_by)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("title", title)
                        .bind("description", description)
                        .bind("time_limit", timeLimit)
                        .bind("shuffle", shuffle)
                        .bind("forced", forced)
                        .bind("start_at", startAt, INSTANT_TIMESTAMP)
                        .bind("end_at", endAt, INSTANT_TIMESTAMP)
                        .bind("created_by", createdBy),
                QuizTest.map(),
                TEST_COLUMNS_BARE);
    }

    public boolean update(
            int id,
            String title,
            String description,
            @Nullable Integer timeLimit,
            boolean shuffle,
            boolean forced,
            @Nullable Instant startAt,
            @Nullable Instant endAt) {
        return query("""
                UPDATE quiz_test
                SET title = :title, description = :description, time_limit = :time_limit,
                    shuffle = :shuffle, forced = :forced, start_at = :start_at, end_at = :end_at,
                    updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("title", title)
                        .bind("description", description)
                        .bind("time_limit", timeLimit)
                        .bind("shuffle", shuffle)
                        .bind("forced", forced)
                        .bind("start_at", startAt, INSTANT_TIMESTAMP)
                        .bind("end_at", endAt, INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    public boolean updateStatus(int id, TestStatus status) {
        return query("UPDATE quiz_test SET status = :status, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("status", status.name()))
                .update()
                .changed();
    }

    public boolean delete(int id) {
        return deleteById("quiz_test", id);
    }

    public int countAttempts(int testId) {
        return count(
                "SELECT count(*) AS cnt FROM quiz_test_attempt WHERE test_id = :test_id;",
                call().bind("test_id", testId));
    }

    public List<QuizTestSection> findSections(int testId) {
        return query(
                        "SELECT %s FROM quiz_test_section WHERE test_id = :test_id ORDER BY position;",
                        QUIZ_TEST_SECTION_COLUMNS)
                .single(call().bind("test_id", testId))
                .map(QuizTestSection.map())
                .all();
    }

    public QuizTestSection createSection(int testId, String title, String description, int position) {
        return insertReturning(
                """
                INSERT INTO quiz_test_section(test_id, title, description, position)
                VALUES (:test_id, :title, :description, :position)
                RETURNING %s;""",
                call().bind("test_id", testId)
                        .bind("title", title)
                        .bind("description", description)
                        .bind("position", position),
                QuizTestSection.map(),
                QUIZ_TEST_SECTION_COLUMNS);
    }

    public boolean updateSection(int id, String title, String description, int position) {
        return query(
                        "UPDATE quiz_test_section SET title = :title, description = :description, position = :position WHERE id = :id;")
                .single(call().bind("id", id)
                        .bind("title", title)
                        .bind("description", description)
                        .bind("position", position))
                .update()
                .changed();
    }

    public boolean deleteSection(int id) {
        return deleteById("quiz_test_section", id);
    }

    public void deleteSectionsByTest(int testId) {
        query("DELETE FROM quiz_test_section WHERE test_id = :test_id;")
                .single(call().bind("test_id", testId))
                .delete();
    }

    public List<QuizTestSectionSource> findSources(int sectionId) {
        return query(
                        "SELECT %s FROM quiz_test_section_source WHERE section_id = :section_id;",
                        QUIZ_TEST_SECTION_SOURCE_COLUMNS)
                .single(call().bind("section_id", sectionId))
                .map(QuizTestSectionSource.map())
                .all();
    }

    /**
     * Creates a question source drawing from the given categories of its catalog, or from the whole catalog
     * when none are given.
     */
    public QuizTestSectionSource createSource(
            int sectionId, int catalogId, List<Integer> categoryIds, int questionCount) {
        return createSource(sectionId, catalogId, categoryIds, questionCount, DifficultyRange.ANY);
    }

    /**
     * Creates a question source drawing from the given categories of its catalog, or from the whole catalog when
     * none are given, and only questions inside the range of difficulty.
     */
    public QuizTestSectionSource createSource(
            int sectionId, int catalogId, List<Integer> categoryIds, int questionCount, DifficultyRange range) {
        var source = insertReturning(
                """
                INSERT INTO quiz_test_section_source(section_id, catalog_id, question_count, min_difficulty, max_difficulty)
                VALUES (:section_id, :catalog_id, :question_count, :min_difficulty, :max_difficulty)
                RETURNING %s;""",
                call().bind("section_id", sectionId)
                        .bind("catalog_id", catalogId)
                        .bind("question_count", questionCount)
                        .bind("min_difficulty", range.min())
                        .bind("max_difficulty", range.max()),
                QuizTestSectionSource.map(),
                QUIZ_TEST_SECTION_SOURCE_COLUMNS);
        if (categoryIds.isEmpty()) return source;
        query("""
                INSERT INTO quiz_test_section_source_category(source_id, category_id)
                SELECT :source_id, category_id FROM unnest(:category_ids) AS category_id;""")
                .single(call().bind("source_id", source.id())
                        .bind("category_ids", List.copyOf(new LinkedHashSet<>(categoryIds)), PostgreSqlTypes.INTEGER))
                .insert();
        return SqlSupport.findById(
                        "quiz_test_section_source",
                        QUIZ_TEST_SECTION_SOURCE_COLUMNS,
                        source.id(),
                        QuizTestSectionSource.map())
                .orElse(source);
    }

    /**
     * The titles of the active tests with a source drawing from the catalog that could draw a question of the given
     * category: a source naming no category draws from all of them.
     *
     * @param categoryId the question's category, none when absent
     */
    public List<String> activeTestsDrawing(int catalogId, @Nullable Integer categoryId) {
        return query("""
                SELECT DISTINCT t.title
                FROM quiz_test t
                JOIN quiz_test_section s ON s.test_id = t.id
                JOIN quiz_test_section_source src ON src.section_id = s.id
                WHERE t.status = 'ACTIVE'
                  AND src.catalog_id = :catalog_id
                  AND (NOT EXISTS (SELECT 1 FROM quiz_test_section_source_category c WHERE c.source_id = src.id)
                       OR EXISTS (SELECT 1 FROM quiz_test_section_source_category c
                                  WHERE c.source_id = src.id AND c.category_id = :category_id))
                ORDER BY t.title;""")
                .single(call().bind("catalog_id", catalogId).bind("category_id", categoryId))
                .map(row -> row.getString("title"))
                .all();
    }

    public boolean deleteSource(int id) {
        return deleteById("quiz_test_section_source", id);
    }

    public void deleteSourcesBySection(int sectionId) {
        query("DELETE FROM quiz_test_section_source WHERE section_id = :section_id;")
                .single(call().bind("section_id", sectionId))
                .delete();
    }

    public List<QuizTestAttempt> findAttempts(int testId) {
        return query(
                        "SELECT %s FROM quiz_test_attempt WHERE test_id = :test_id ORDER BY started_at DESC;",
                        QUIZ_TEST_ATTEMPT_COLUMNS)
                .single(call().bind("test_id", testId))
                .map(QuizTestAttempt.map())
                .all();
    }

    /** A member's graded attempts at the station's tests, with each test's title, the latest hand-in first. */
    public List<GradedAttempt> findGradedAttempts(int memberId, int stationId) {
        return query("""
                        SELECT %s, (SELECT title FROM quiz_test t WHERE t.id = quiz_test_attempt.test_id) AS test_title
                        FROM quiz_test_attempt
                        WHERE member_id = :member_id
                          AND status = 'GRADED'
                          AND test_id IN (SELECT id FROM quiz_test WHERE station_id = :station_id)
                        ORDER BY submitted_at DESC, id DESC;""", QUIZ_TEST_ATTEMPT_COLUMNS)
                .single(call().bind("member_id", memberId).bind("station_id", stationId))
                .map(row -> new GradedAttempt(QuizTestAttempt.map().map(row), row.getString("test_title")))
                .all();
    }

    /** The questions of an attempt whose content changed after it was handed in. */
    public List<Integer> findQuestionsChangedAfterHandIn(int attemptId) {
        return query("""
                        SELECT aq.question_id
                        FROM quiz_test_attempt_question aq
                        JOIN quiz_test_attempt a ON a.id = aq.attempt_id
                        JOIN quiz_question q ON q.id = aq.question_id
                        WHERE aq.attempt_id = :attempt_id AND q.content_changed_at > a.submitted_at
                        ORDER BY aq.position;""")
                .single(call().bind("attempt_id", attemptId))
                .map(row -> row.getInt("question_id"))
                .all();
    }

    /**
     * @param attempt   the graded attempt
     * @param testTitle the title of its test
     */
    public record GradedAttempt(QuizTestAttempt attempt, String testTitle) {}

    public Optional<QuizTestAttempt> findAttempt(int testId, int memberId) {
        return query(
                        "SELECT %s FROM quiz_test_attempt WHERE test_id = :test_id AND member_id = :member_id;",
                        QUIZ_TEST_ATTEMPT_COLUMNS)
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .map(QuizTestAttempt.map())
                .first();
    }

    public boolean questionExists(int questionId) {
        return exists("SELECT 1 FROM quiz_question WHERE id = :id;", call().bind("id", questionId));
    }

    /** The token of the link a test is taken by without a login, empty while it has none. */
    public Optional<String> findLinkToken(int testId) {
        return query("SELECT link_token FROM quiz_test WHERE id = :id AND link_token IS NOT NULL;")
                .single(call().bind("id", testId))
                .map(row -> row.getString("link_token"))
                .first();
    }

    /** Sets or, with null, removes the link token of a test. */
    public boolean setLinkToken(int testId, @Nullable String token) {
        return query("UPDATE quiz_test SET link_token = :token, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", testId).bind("token", token))
                .update()
                .changed();
    }

    /** The test a link token opens. */
    public Optional<QuizTest> findByLinkToken(String token) {
        return query("SELECT %s FROM quiz_test WHERE link_token = :token;", TEST_COLUMNS_BARE)
                .single(call().bind("token", token))
                .map(QuizTest.map())
                .first();
    }

    /**
     * Binds a running attempt to the phone holding the token of this hash, unless another phone holds it already.
     *
     * @return whether the attempt is now bound to this hash
     */
    public boolean bindAttempt(int attemptId, String tokenHash) {
        return query("""
                UPDATE quiz_test_attempt SET link_token_hash = :hash
                WHERE id = :id AND link_token_hash IS NULL AND status = 'IN_PROGRESS';""")
                .single(call().bind("id", attemptId).bind("hash", tokenHash))
                .update()
                .changed();
    }

    /**
     * Moves a running attempt to the device holding the token of this hash, whichever device held it before, so the
     * test goes on there with its answers.
     *
     * @return whether the attempt was still being written and is now bound to this hash
     */
    public boolean moveAttempt(int attemptId, String tokenHash) {
        return query("""
                UPDATE quiz_test_attempt SET link_token_hash = :hash
                WHERE id = :id AND status = 'IN_PROGRESS';""")
                .single(call().bind("id", attemptId).bind("hash", tokenHash))
                .update()
                .changed();
    }

    /** Frees a member's attempt at a test from the phone it was bound to. */
    public boolean releaseAttempt(int testId, int memberId) {
        return query("""
                UPDATE quiz_test_attempt SET link_token_hash = NULL
                WHERE test_id = :test_id AND member_id = :member_id AND link_token_hash IS NOT NULL;""")
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .update()
                .changed();
    }

    /** Counts one more time the page of a running attempt went to the background; a handed in one stays. */
    public boolean countBackground(int attemptId) {
        return query("""
                UPDATE quiz_test_attempt SET background_count = background_count + 1
                WHERE id = :id AND status = 'IN_PROGRESS';""").single(call().bind("id", attemptId)).update().changed();
    }

    public Optional<QuizTestAttempt> findAttemptById(int id) {
        return SqlSupport.findById("quiz_test_attempt", QUIZ_TEST_ATTEMPT_COLUMNS, id, QuizTestAttempt.map());
    }

    public QuizTestAttempt createAttempt(int testId, int memberId, double maxPoints) {
        return insertReturning(
                """
                INSERT INTO quiz_test_attempt(test_id, member_id, max_points)
                VALUES (:test_id, :member_id, :max_points)
                ON CONFLICT (test_id, member_id) DO NOTHING
                RETURNING %s;""",
                call().bind("test_id", testId).bind("member_id", memberId).bind("max_points", maxPoints),
                QuizTestAttempt.map(),
                QUIZ_TEST_ATTEMPT_COLUMNS);
    }

    /**
     * Creates an attempt shuffled with a given seed, for answers entered from a sheet printed with it.
     */
    public QuizTestAttempt createAttempt(int testId, int memberId, double maxPoints, long seed) {
        return insertReturning(
                """
                INSERT INTO quiz_test_attempt(test_id, member_id, max_points, seed)
                VALUES (:test_id, :member_id, :max_points, :seed)
                ON CONFLICT (test_id, member_id) DO NOTHING
                RETURNING %s;""",
                call().bind("test_id", testId)
                        .bind("member_id", memberId)
                        .bind("max_points", maxPoints)
                        .bind("seed", seed),
                QuizTestAttempt.map(),
                QUIZ_TEST_ATTEMPT_COLUMNS);
    }

    /**
     * The seed an attempt shuffles the answers of its questions with.
     */
    public long findSeed(int attemptId) {
        return query("SELECT seed FROM quiz_test_attempt WHERE id = :id;")
                .single(call().bind("id", attemptId))
                .map(row -> row.getLong("seed"))
                .first()
                .orElse(0L);
    }

    public boolean submitAttempt(int id) {
        return query(
                        "UPDATE quiz_test_attempt SET status = 'SUBMITTED', submitted_at = now() WHERE id = :id AND status = 'IN_PROGRESS';")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    /**
     * Opens a handed in attempt again: its clock starts anew, its result and every grade of its answers are dropped,
     * and the answers themselves stay so they can be changed. The phone it was bound to lets go of it.
     *
     * @return whether the attempt was handed in and is now being written again
     */
    public boolean reopenAttempt(int id) {
        return query("""
                WITH cleared AS (
                    UPDATE quiz_test_answer
                    SET points = NULL, graded = FALSE, ai_points = NULL, ai_reason = NULL,
                        ai_beyond_samples = FALSE, ai_proposed_at = NULL, ai_parts = NULL
                    WHERE attempt_id = :id
                      AND EXISTS (SELECT 1 FROM quiz_test_attempt WHERE id = :id AND status <> 'IN_PROGRESS')
                )
                UPDATE quiz_test_attempt
                SET status = 'IN_PROGRESS', started_at = now(), submitted_at = NULL, graded_at = NULL,
                    graded_by = NULL, total_points = 0, link_token_hash = NULL
                WHERE id = :id AND status <> 'IN_PROGRESS';""").single(call().bind("id", id)).update().changed();
    }

    /** Removes an attempt with its answers, so its member starts the test from the beginning. */
    public boolean deleteAttempt(int id) {
        return query("DELETE FROM quiz_test_attempt WHERE id = :id;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    public void updateAttemptMaxPoints(int id, double maxPoints) {
        query("UPDATE quiz_test_attempt SET max_points = :max_points WHERE id = :id;")
                .single(call().bind("id", id).bind("max_points", maxPoints))
                .update()
                .changed();
    }

    public boolean gradeAttempt(int id, double totalPoints, int gradedBy) {
        return query("""
                UPDATE quiz_test_attempt
                SET status = 'GRADED', total_points = :total_points, graded_at = now(), graded_by = :graded_by
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("total_points", totalPoints).bind("graded_by", gradedBy))
                .update()
                .changed();
    }

    public List<QuizTestAttemptQuestion> findAttemptQuestions(int attemptId) {
        return query(
                        "SELECT %s FROM quiz_test_attempt_question WHERE attempt_id = :attempt_id ORDER BY position;",
                        QUIZ_TEST_ATTEMPT_QUESTION_COLUMNS)
                .single(call().bind("attempt_id", attemptId))
                .map(QuizTestAttemptQuestion.map())
                .all();
    }

    public void createAttemptQuestion(int attemptId, int questionId, @Nullable Integer sectionId, int position) {
        query("""
                INSERT INTO quiz_test_attempt_question(attempt_id, question_id, section_id, position)
                VALUES (:attempt_id, :question_id, :section_id, :position);""")
                .single(call().bind("attempt_id", attemptId)
                        .bind("question_id", questionId)
                        .bind("section_id", sectionId)
                        .bind("position", position))
                .insert();
    }

    public List<QuizTestAnswer> findAnswers(int attemptId) {
        return query(
                        "SELECT %s FROM quiz_test_answer WHERE attempt_id = :attempt_id ORDER BY position;",
                        QUIZ_TEST_ANSWER_COLUMNS)
                .single(call().bind("attempt_id", attemptId))
                .map(QuizTestAnswer.map())
                .all();
    }

    public Optional<QuizTestAnswer> findAnswerById(int id) {
        return SqlSupport.findById("quiz_test_answer", QUIZ_TEST_ANSWER_COLUMNS, id, QuizTestAnswer.map());
    }

    /**
     * Keeps an answer as raw JSON; {@code {}} stands for a question left blank, which every grading reads
     * as earning nothing.
     */
    public void upsertAnswerJson(int attemptId, int questionId, String answer, int position) {
        query("""
                INSERT INTO quiz_test_answer(attempt_id, question_id, answer, position)
                VALUES (:attempt_id, :question_id, :answer::JSONB, :position)
                ON CONFLICT (attempt_id, question_id) DO UPDATE SET answer = excluded.answer, position = excluded.position,
                    ai_points = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_points END,
                    ai_reason = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_reason END,
                    ai_beyond_samples = quiz_test_answer.ai_beyond_samples AND quiz_test_answer.answer IS NOT DISTINCT FROM excluded.answer,
                    ai_proposed_at = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_proposed_at END,
                    ai_parts = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_parts END;""")
                .single(call().bind("attempt_id", attemptId)
                        .bind("question_id", questionId)
                        .bind("answer", answer)
                        .bind("position", position))
                .insert();
    }

    public void upsertAnswer(int attemptId, int questionId, Integer sectionId, QuizAnswerValue answer, int position) {
        query("""
                INSERT INTO quiz_test_answer(attempt_id, question_id, section_id, answer, position)
                VALUES (:attempt_id, :question_id, :section_id, :answer::JSONB, :position)
                ON CONFLICT (attempt_id, question_id) DO UPDATE SET answer = excluded.answer, section_id = excluded.section_id, position = excluded.position,
                    ai_points = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_points END,
                    ai_reason = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_reason END,
                    ai_beyond_samples = quiz_test_answer.ai_beyond_samples AND quiz_test_answer.answer IS NOT DISTINCT FROM excluded.answer,
                    ai_proposed_at = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_proposed_at END,
                    ai_parts = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_parts END;""")
                .single(call().bind("attempt_id", attemptId)
                        .bind("question_id", questionId)
                        .bind("section_id", sectionId)
                        .bind("answer", answer == null ? null : answer.toJson())
                        .bind("position", position))
                .insert();
    }

    public void saveAnswer(int attemptId, int questionId, @Nullable QuizAnswerValue answer) {
        query("""
                INSERT INTO quiz_test_answer(attempt_id, question_id, answer)
                VALUES (:attempt_id, :question_id, :answer::jsonb)
                ON CONFLICT (attempt_id, question_id) DO UPDATE SET answer = EXCLUDED.answer,
                    ai_points = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_points END,
                    ai_reason = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_reason END,
                    ai_beyond_samples = quiz_test_answer.ai_beyond_samples AND quiz_test_answer.answer IS NOT DISTINCT FROM excluded.answer,
                    ai_proposed_at = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_proposed_at END,
                    ai_parts = CASE WHEN quiz_test_answer.answer IS DISTINCT FROM excluded.answer THEN NULL ELSE quiz_test_answer.ai_parts END;""")
                .single(call().bind("attempt_id", attemptId)
                        .bind("question_id", questionId)
                        .bind("answer", answer == null ? null : answer.toJson()))
                .insert();
    }

    /**
     * Keeps what an AI proposed for an answer, beside the answer and without grading it, as long as the answer is
     * still the one the AI read and no person has graded it meanwhile. Gaps and enumerations are graded as they are
     * handed in, so a proposal for them is kept beside those points.
     *
     * @param read the answer as the AI read it
     * @return whether the proposal was kept
     */
    public boolean proposeGrade(int answerId, String read, double points, String reason, boolean beyondSamples) {
        return proposeGrade(answerId, read, points, reason, beyondSamples, null);
    }

    /**
     * Keeps what an AI proposed for an answer as {@link #proposeGrade(int, String, double, String, boolean)} does,
     * with the parts of a gap text or an enumeration it found right.
     *
     * @param parts which parts the AI found right, by gap or written line; null for an answer not taken in parts
     */
    public boolean proposeGrade(
            int answerId,
            String read,
            double points,
            String reason,
            boolean beyondSamples,
            @Nullable List<Boolean> parts) {
        return query("""
                UPDATE quiz_test_answer
                SET ai_points = :points, ai_reason = :reason, ai_beyond_samples = :beyond, ai_proposed_at = now(),
                    ai_parts = :parts::JSONB
                WHERE id = :id AND answer = :read::JSONB
                  AND (NOT graded OR EXISTS (SELECT 1 FROM quiz_question q
                                             WHERE q.id = quiz_test_answer.question_id
                                               AND q.question_type IN ('FILL_IN_THE_BLANK', 'ENUMERATION')));""")
                .single(call().bind("id", answerId)
                        .bind("read", read)
                        .bind("points", points)
                        .bind("reason", reason)
                        .bind("beyond", beyondSamples)
                        .bind("parts", parts == null ? null : Json.MAPPER.writeValueAsString(parts)))
                .update()
                .changed();
    }

    /**
     * The answers of the given attempts an AI can propose points for: free answers and pictures with text still to be
     * graded by a person, and gaps typed in without a word list and enumerations that the grader did not find fully
     * right and that have no proposal yet.
     */
    public List<QuizTestAnswer> findAnswersForAiGrading(List<Integer> attemptIds) {
        if (attemptIds.isEmpty()) return List.of();
        return query("""
                SELECT a.id, a.attempt_id, a.question_id, a.section_id, a.answer, a.points, a.graded, a.position,
                       a.ai_points, a.ai_reason, a.ai_beyond_samples, a.ai_proposed_at, a.ai_parts::TEXT AS ai_parts
                FROM quiz_test_answer a
                JOIN quiz_question q ON q.id = a.question_id
                WHERE a.attempt_id = ANY(:ids)
                  AND ((NOT a.graded AND q.question_type IN ('FREE_ANSWER', 'IMAGE_TEXT'))
                    OR (q.question_type = 'FILL_IN_THE_BLANK'
                        AND a.ai_proposed_at IS NULL
                        AND COALESCE(a.points, 0) < q.points
                        AND COALESCE(jsonb_array_length(CASE WHEN jsonb_typeof(q.config -> 'distractors') = 'array'
                                                             THEN q.config -> 'distractors' END), 0) = 0)
                    OR (q.question_type = 'ENUMERATION'
                        AND a.ai_proposed_at IS NULL
                        AND COALESCE(a.points, 0) < q.points))
                ORDER BY a.attempt_id, a.position;""")
                .single(call().bind("ids", attemptIds, PostgreSqlTypes.INTEGER))
                .map(QuizTestAnswer.map())
                .all();
    }

    public boolean gradeAnswer(int answerId, double points) {
        return query("UPDATE quiz_test_answer SET points = :points, graded = TRUE WHERE id = :id;")
                .single(call().bind("id", answerId).bind("points", points))
                .update()
                .changed();
    }

    public void grantMemberAccess(int testId, int memberId, @Nullable Instant closesAt) {
        query("""
                INSERT INTO quiz_test_member_access(test_id, member_id, closes_at)
                VALUES (:test_id, :member_id, :closes_at)
                ON CONFLICT (test_id, member_id) DO UPDATE SET closes_at = :closes_at, opened_at = now();""")
                .single(call().bind("test_id", testId)
                        .bind("member_id", memberId)
                        .bind("closes_at", closesAt, INSTANT_TIMESTAMP))
                .insert();
    }

    /** Every direct grant of a test to a current member of the station, with its closing time, open or run out. */
    public List<MemberGrant> findMemberGrants(int testId, int stationId) {
        return query("""
                        SELECT access.member_id, access.closes_at FROM quiz_test_member_access access
                        JOIN station_member sm ON sm.id = access.member_id
                        WHERE access.test_id = :test_id AND sm.station_id = :station_id AND sm.former = FALSE;""")
                .single(call().bind("test_id", testId).bind("station_id", stationId))
                .map(row -> new MemberGrant(row.getInt("member_id"), row.get("closes_at", INSTANT_TIMESTAMP)))
                .all();
    }

    /**
     * @param memberId the member let in
     * @param closesAt when the grant ends, absent for never
     */
    public record MemberGrant(int memberId, @Nullable Instant closesAt) {}

    /** The current members of a station granted a test directly whose grant is still open. */
    public Set<Integer> findMembersWithAccess(int testId, int stationId) {
        return query("""
                        SELECT access.member_id FROM quiz_test_member_access access
                        JOIN station_member sm ON sm.id = access.member_id
                        WHERE access.test_id = :test_id AND sm.station_id = :station_id AND sm.former = FALSE
                          AND (access.closes_at IS NULL OR access.closes_at > now());""")
                .single(call().bind("test_id", testId).bind("station_id", stationId))
                .map(row -> row.getInt("member_id"))
                .all()
                .stream()
                .collect(Collectors.toSet());
    }

    /** The attempt a phone holds by the hash of its token, at whichever test it runs. */
    public Optional<QuizTestAttempt> findAttemptByLinkHash(String tokenHash) {
        return query("SELECT %s FROM quiz_test_attempt WHERE link_token_hash = :hash;", QUIZ_TEST_ATTEMPT_COLUMNS)
                .single(call().bind("hash", tokenHash))
                .map(QuizTestAttempt.map())
                .first();
    }

    public boolean hasMemberAccess(int testId, int memberId) {
        return exists("""
                SELECT 1 FROM quiz_test_member_access
                WHERE test_id = :test_id AND member_id = :member_id
                AND (closes_at IS NULL OR closes_at > now());""", call().bind("test_id", testId).bind("member_id", memberId));
    }

    public void revokeMemberAccess(int testId, int memberId) {
        query("DELETE FROM quiz_test_member_access WHERE test_id = :test_id AND member_id = :member_id;")
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .delete();
    }

    public List<QuizTestFrozenQuestion> findFrozenQuestions(int testId) {
        return query(
                        "SELECT %s FROM quiz_test_frozen_question WHERE test_id = :test_id ORDER BY position;",
                        QUIZ_TEST_FROZEN_QUESTION_COLUMNS)
                .single(call().bind("test_id", testId))
                .map(QuizTestFrozenQuestion.map())
                .all();
    }

    public void createFrozenQuestion(int testId, int questionId, Integer sectionId, int position) {
        query("""
                INSERT INTO quiz_test_frozen_question(test_id, question_id, section_id, position)
                VALUES (:test_id, :question_id, :section_id, :position);""")
                .single(call().bind("test_id", testId)
                        .bind("question_id", questionId)
                        .bind("section_id", sectionId)
                        .bind("position", position))
                .insert();
    }

    public void deleteFrozenQuestions(int testId) {
        query("DELETE FROM quiz_test_frozen_question WHERE test_id = :test_id;")
                .single(call().bind("test_id", testId))
                .delete();
    }

    public void deleteFrozenQuestionAtPosition(int testId, int position) {
        query("DELETE FROM quiz_test_frozen_question WHERE test_id = :test_id AND position = :position;")
                .single(call().bind("test_id", testId).bind("position", position))
                .delete();
    }

    public boolean updateRestrictionMode(int testId, RestrictionMode mode) {
        return query("UPDATE quiz_test SET restriction_mode = :mode WHERE id = :id;")
                .single(call().bind("mode", mode.name()).bind("id", testId))
                .update()
                .changed();
    }
}
