/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.alias;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.exists;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

@Singleton
public class QuizCatalogRepository {
    private static final String QUIZ_CATALOG_COLUMNS = """
            id, station_id, name, description, training_enabled, public_render, \
            language, source, author, license, ai_difficulty_min, ai_difficulty_max, created_at, updated_at""";
    private static final String QUIZ_CATEGORY_COLUMNS = "id, station_id, name, description, position";
    private static final String QUIZ_QUESTION_COLUMNS = """
            id, catalog_id, category_id, question_type, title, description, image_url, points, \
            auto_points, config, position, created_at, updated_at, source, difficulty, explanation""";

    public List<QuizCatalog> findByStation(int stationId) {
        return query("SELECT %s FROM quiz_catalog WHERE station_id = :station_id ORDER BY name;", QUIZ_CATALOG_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(QuizCatalog.map())
                .all();
    }

    public Optional<QuizCatalog> findById(int id) {
        return SqlSupport.findById("quiz_catalog", QUIZ_CATALOG_COLUMNS, id, QuizCatalog.map());
    }

    /**
     * The language of the station a catalog belongs to, "en" or "de", for text the server writes into its
     * questions.
     */
    public String findLanguage(int catalogId) {
        return query("""
                        SELECT s.locale FROM quiz_catalog c JOIN station s ON s.id = c.station_id
                         WHERE c.id = :id;""")
                .single(call().bind("id", catalogId))
                .map(row -> row.getString("locale"))
                .first()
                .map(StationFormat::languageOfLocale)
                .orElse(StationFormat.languageOfLocale(null));
    }

    /** Whether this station has anything somebody could actually train on. */
    public boolean hasTrainableCatalog(int stationId) {
        return exists("""
                SELECT 1 FROM quiz_catalog c
                WHERE c.station_id = :station_id
                  AND c.training_enabled = TRUE
                  AND EXISTS (SELECT 1 FROM quiz_question q WHERE q.catalog_id = c.id)
                LIMIT 1;""", call().bind("station_id", stationId));
    }

    public QuizCatalog create(
            int stationId,
            String name,
            String description,
            boolean trainingEnabled,
            CatalogMetadata metadata,
            @Nullable DifficultyRange aiDifficulty) {
        return insertReturning(
                """
                INSERT INTO quiz_catalog(station_id, name, description, training_enabled, language, source, author, license,
                                         ai_difficulty_min, ai_difficulty_max)
                VALUES (:station_id, :name, :description, :training_enabled, :language, :source, :author, :license,
                        :ai_difficulty_min, :ai_difficulty_max)
                RETURNING %s;""",
                bindMetadata(
                        call().bind("station_id", stationId)
                                .bind("name", name)
                                .bind("description", description)
                                .bind("training_enabled", trainingEnabled)
                                .bind("ai_difficulty_min", aiDifficulty == null ? null : aiDifficulty.min())
                                .bind("ai_difficulty_max", aiDifficulty == null ? null : aiDifficulty.max()),
                        metadata),
                QuizCatalog.map(),
                QUIZ_CATALOG_COLUMNS);
    }

    public boolean update(
            int id,
            String name,
            String description,
            boolean trainingEnabled,
            CatalogMetadata metadata,
            @Nullable DifficultyRange aiDifficulty) {
        return query("""
                UPDATE quiz_catalog
                SET name = :name, description = :description, training_enabled = :training_enabled,
                    language = :language, source = :source, author = :author, license = :license,
                    ai_difficulty_min = :ai_difficulty_min, ai_difficulty_max = :ai_difficulty_max, updated_at = now()
                WHERE id = :id;""")
                .single(bindMetadata(
                        call().bind("id", id)
                                .bind("name", name)
                                .bind("description", description)
                                .bind("training_enabled", trainingEnabled)
                                .bind("ai_difficulty_min", aiDifficulty == null ? null : aiDifficulty.min())
                                .bind("ai_difficulty_max", aiDifficulty == null ? null : aiDifficulty.max()),
                        metadata))
                .update()
                .changed();
    }

    private static Call bindMetadata(Call call, CatalogMetadata metadata) {
        var resolved = CatalogMetadata.orNone(metadata);
        return call.bind("language", resolved.language())
                .bind("source", resolved.source())
                .bind("author", resolved.author())
                .bind("license", resolved.license());
    }

    /**
     * Records that what a question asks changed in a way its other columns do not show, such as a new main picture,
     * so its statistics start again.
     */
    public void markContentChanged(int questionId) {
        query("UPDATE quiz_question SET content_changed_at = now(), updated_at = now() WHERE id = :id;")
                .single(call().bind("id", questionId))
                .update();
    }

    /**
     * Sets the config of a question and nothing else, for a change that does not alter what it asks, such as one
     * more accepted sample answer.
     */
    public boolean setQuestionConfig(int questionId, String config) {
        return query("UPDATE quiz_question SET config = :config::JSONB, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", questionId).bind("config", config))
                .update()
                .changed();
    }

    /** Sets why the answer of a question is right, shown once it is answered; empty for none. */
    public boolean setQuestionExplanation(int questionId, String explanation) {
        return query("UPDATE quiz_question SET explanation = :explanation, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", questionId).bind("explanation", explanation))
                .update()
                .changed();
    }

    /**
     * Sets how hard a question is, as an AI rated it or a person set it.
     *
     * @param difficulty 1 to 10, or {@code null} for not rated
     */
    public boolean setQuestionDifficulty(int questionId, @Nullable Integer difficulty) {
        return query("UPDATE quiz_question SET difficulty = :difficulty, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", questionId).bind("difficulty", difficulty))
                .update()
                .changed();
    }

    public boolean delete(int id) {
        return deleteById("quiz_catalog", id);
    }

    /**
     * Flips the {@code public_render} flag - opts the catalog into (or out of) being eligible
     * for the public QUIZ_TEASER random endpoint.
     */
    public boolean setPublicRender(int id, boolean publicRender) {
        return query("""
                UPDATE quiz_catalog
                SET public_render = :public_render, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("public_render", publicRender))
                .update()
                .changed();
    }

    /**
     * Returns catalogs of the given station whose {@code public_render} flag is on. Backs the
     * editor's catalog picker and the public quiz random endpoint.
     */
    public List<QuizCatalog> findPublicByStation(int stationId) {
        return query("""
                SELECT %s FROM quiz_catalog
                WHERE station_id = :station_id AND public_render = TRUE
                ORDER BY name;""", QUIZ_CATALOG_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(QuizCatalog.map())
                .all();
    }

    /**
     * Picks one random {@link QuizQuestion} from the given catalog ids, restricted to catalogs
     * that belong to {@code stationId} and have {@code public_render = TRUE}. The station scoping
     * stops a cell on station A from rendering questions of an unrelated station B by guessing
     * its catalog ids. Returns {@link Optional#empty()} when no eligible catalogs / questions
     * exist.
     */
    public Optional<QuizQuestion> findRandomPublicQuestion(int stationId, List<Integer> catalogIds) {
        if (catalogIds == null || catalogIds.isEmpty()) return Optional.empty();
        return query("""
                SELECT %s FROM quiz_question q
                JOIN quiz_catalog c ON c.id = q.catalog_id
                WHERE c.station_id = :station_id
                  AND c.public_render = TRUE
                  AND q.catalog_id = ANY(:catalog_ids)
                ORDER BY random()
                LIMIT 1;""", alias("q", QUIZ_QUESTION_COLUMNS))
                .single(call().bind("station_id", stationId).bind("catalog_ids", catalogIds, PostgreSqlTypes.INTEGER))
                .map(QuizQuestion.map())
                .first();
    }

    public List<QuizCategory> findCategoriesByStation(int stationId) {
        return query(
                        "SELECT %s FROM quiz_category WHERE station_id = :station_id ORDER BY position;",
                        QUIZ_CATEGORY_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(QuizCategory.map())
                .all();
    }

    public Optional<QuizCategory> findCategoryById(int id) {
        return SqlSupport.findById("quiz_category", QUIZ_CATEGORY_COLUMNS, id, QuizCategory.map());
    }

    public QuizCategory createCategory(int stationId, String name, String description, int position) {
        return insertReturning(
                """
                INSERT INTO quiz_category(station_id, name, description, position)
                VALUES (:station_id, :name, :description, :position)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name)
                        .bind("description", description)
                        .bind("position", position),
                QuizCategory.map(),
                QUIZ_CATEGORY_COLUMNS);
    }

    public boolean updateCategory(int id, String name, String description, int position) {
        return query(
                        "UPDATE quiz_category SET name = :name, description = :description, position = :position WHERE id = :id;")
                .single(call().bind("id", id)
                        .bind("name", name)
                        .bind("description", description)
                        .bind("position", position))
                .update()
                .changed();
    }

    public boolean deleteCategory(int id) {
        return deleteById("quiz_category", id);
    }

    public List<QuizQuestion> findQuestions(int catalogId) {
        return query(
                        "SELECT %s FROM quiz_question WHERE catalog_id = :catalog_id ORDER BY category_id, id;",
                        QUIZ_QUESTION_COLUMNS)
                .single(call().bind("catalog_id", catalogId))
                .map(QuizQuestion.map())
                .all();
    }

    public List<QuizQuestion> findQuestionsByCategory(int catalogId, int categoryId) {
        return query(
                        "SELECT %s FROM quiz_question WHERE catalog_id = :catalog_id AND category_id = :category_id ORDER BY id;",
                        QUIZ_QUESTION_COLUMNS)
                .single(call().bind("catalog_id", catalogId).bind("category_id", categoryId))
                .map(QuizQuestion.map())
                .all();
    }

    /**
     * The questions of a catalog in any of the given categories, in list order.
     */
    public List<QuizQuestion> findQuestionsByCategories(int catalogId, List<Integer> categoryIds) {
        return query(
                        "SELECT %s FROM quiz_question WHERE catalog_id = :catalog_id AND category_id = ANY(:category_ids) ORDER BY category_id, id;",
                        QUIZ_QUESTION_COLUMNS)
                .single(call().bind("catalog_id", catalogId).bind("category_ids", categoryIds, PostgreSqlTypes.INTEGER))
                .map(QuizQuestion.map())
                .all();
    }

    public Optional<QuizQuestion> findQuestionById(int id) {
        return SqlSupport.findById("quiz_question", QUIZ_QUESTION_COLUMNS, id, QuizQuestion.map());
    }

    public List<QuizQuestion> findQuestionsByIds(List<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        return query("SELECT %s FROM quiz_question WHERE id = ANY(:ids);", QUIZ_QUESTION_COLUMNS)
                .single(call().bind("ids", ids, PostgreSqlTypes.INTEGER))
                .map(QuizQuestion.map())
                .all();
    }

    /**
     * Creates a question written by a person.
     */
    public QuizQuestion createQuestion(
            int catalogId,
            @Nullable Integer categoryId,
            QuizQuestionType quizQuestionType,
            String title,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String config,
            int position) {
        return createQuestion(
                catalogId,
                categoryId,
                quizQuestionType,
                title,
                description,
                imageUrl,
                points,
                autoPoints,
                config,
                position,
                QuizQuestionSource.HUMAN);
    }

    public QuizQuestion createQuestion(
            int catalogId,
            @Nullable Integer categoryId,
            QuizQuestionType quizQuestionType,
            String title,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String config,
            int position,
            QuizQuestionSource source) {
        return createQuestion(
                catalogId,
                categoryId,
                quizQuestionType,
                title,
                description,
                imageUrl,
                points,
                autoPoints,
                config,
                position,
                source,
                null);
    }

    /**
     * Creates a question with how hard it is.
     *
     * @param difficulty 1 to 10, or {@code null} for not rated
     */
    public QuizQuestion createQuestion(
            int catalogId,
            @Nullable Integer categoryId,
            QuizQuestionType quizQuestionType,
            String title,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String config,
            int position,
            QuizQuestionSource source,
            @Nullable Integer difficulty) {
        return createQuestion(
                catalogId,
                categoryId,
                quizQuestionType,
                title,
                description,
                imageUrl,
                points,
                autoPoints,
                config,
                position,
                source,
                difficulty,
                "");
    }

    /**
     * Creates a question with how hard it is and why its answer is right.
     *
     * @param difficulty  1 to 10, or {@code null} for not rated
     * @param explanation why the answer is right, empty for none
     */
    public QuizQuestion createQuestion(
            int catalogId,
            @Nullable Integer categoryId,
            QuizQuestionType quizQuestionType,
            String title,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String config,
            int position,
            QuizQuestionSource source,
            @Nullable Integer difficulty,
            String explanation) {
        return insertReturning(
                """
                INSERT INTO quiz_question(catalog_id, category_id, question_type, title, description, image_url, points, auto_points, config, position, source, difficulty, explanation)
                VALUES (:catalog_id, :category_id, :question_type, :title, :description, :image_url, :points, :auto_points, :config::JSONB, :position, :source, :difficulty, :explanation)
                RETURNING %s;""",
                call().bind("catalog_id", catalogId)
                        .bind("category_id", categoryId)
                        .bind("question_type", quizQuestionType.name())
                        .bind("title", title)
                        .bind("description", description)
                        .bind("image_url", imageUrl)
                        .bind("points", points)
                        .bind("auto_points", autoPoints)
                        .bind("config", config)
                        .bind("position", position)
                        .bind("source", source.name())
                        .bind("difficulty", difficulty)
                        .bind("explanation", explanation),
                QuizQuestion.map(),
                QUIZ_QUESTION_COLUMNS);
    }

    public boolean updateQuestion(
            int id,
            @Nullable Integer categoryId,
            String title,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String config,
            int position) {
        return query("""
                UPDATE quiz_question
                SET category_id = :category_id, title = :title, description = :description,
                    image_url = :image_url, points = :points, auto_points = :auto_points,
                    config = :config::JSONB, position = :position, updated_at = now(),
                    content_changed_at = CASE
                        WHEN title IS DISTINCT FROM :title
                            OR config IS DISTINCT FROM :config::JSONB
                            OR image_url IS DISTINCT FROM :image_url
                        THEN now()
                        ELSE content_changed_at END
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("category_id", categoryId)
                        .bind("title", title)
                        .bind("description", description)
                        .bind("image_url", imageUrl)
                        .bind("points", points)
                        .bind("auto_points", autoPoints)
                        .bind("config", config)
                        .bind("position", position))
                .update()
                .changed();
    }

    /**
     * Whether a test's question set, an attempt or a printed sheet holds the question. Those keep only its id, so
     * they would show a question given another type with its new type.
     */
    public boolean isQuestionInUse(int id) {
        return query("""
                SELECT EXISTS (SELECT 1 FROM quiz_test_frozen_question WHERE question_id = :id)
                    OR EXISTS (SELECT 1 FROM quiz_test_attempt_question WHERE question_id = :id)
                    OR EXISTS (SELECT 1 FROM quiz_test_answer WHERE question_id = :id)
                    OR EXISTS (SELECT 1
                                 FROM quiz_paper_sheet sheet,
                                      jsonb_array_elements(sheet.snapshot -> 'questions') printed
                                WHERE (printed ->> 'questionId')::INT = :id) AS in_use;""")
                .single(call().bind("id", id))
                .map(row -> row.getBoolean("in_use"))
                .first()
                .orElse(false);
    }

    /**
     * Gives a question another type with the title and config written for it. The main picture is dropped from the
     * question, since none of the types a question is converted into shows one; its file stays.
     *
     * @return whether the question exists
     */
    public boolean changeType(int id, QuizQuestionType type, String title, String config) {
        return query("""
                UPDATE quiz_question
                SET question_type = :question_type, title = :title, config = :config::JSONB, image_url = NULL,
                    updated_at = now(), content_changed_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("question_type", type.name())
                        .bind("title", title)
                        .bind("config", config))
                .update()
                .changed();
    }

    /**
     * Sets the source of one question.
     *
     * @return whether the question exists
     */
    public boolean updateSource(int id, QuizQuestionSource source) {
        return query("UPDATE quiz_question SET source = :source, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("source", source.name()))
                .update()
                .changed();
    }

    /**
     * Marks the unchecked AI questions among the given ones of a catalog as checked. Questions of another
     * catalog, a person's questions and those already checked stay as they are.
     *
     * @return how many questions were marked
     */
    public int verifyQuestions(int catalogId, List<Integer> questionIds) {
        if (questionIds.isEmpty()) return 0;
        return query("""
                UPDATE quiz_question SET source = 'AI_GENERATED_VERIFIED', updated_at = now()
                WHERE catalog_id = :catalog_id AND source = 'AI_GENERATED' AND id = ANY(:ids);""")
                .single(call().bind("catalog_id", catalogId).bind("ids", questionIds, PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }

    /**
     * Moves the given questions of one catalog into another, keeping their ids. Questions of another catalog are
     * left alone.
     *
     * @return how many questions moved
     */
    public int moveQuestions(int sourceCatalogId, int targetCatalogId, List<Integer> questionIds) {
        if (questionIds.isEmpty()) return 0;
        return query("""
                UPDATE quiz_question SET catalog_id = :target_id, updated_at = now()
                WHERE catalog_id = :source_id AND id = ANY(:ids);""")
                .single(call().bind("source_id", sourceCatalogId)
                        .bind("target_id", targetCatalogId)
                        .bind("ids", questionIds, PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }

    public boolean deleteQuestion(int id) {
        return deleteById("quiz_question", id);
    }

    public int countQuestions(int catalogId) {
        return count(
                "SELECT count(*) AS cnt FROM quiz_question WHERE catalog_id = :catalog_id;",
                call().bind("catalog_id", catalogId));
    }

    public List<QuizCatalog> findTrainingCatalogs(int stationId) {
        return query(
                        "SELECT %s FROM quiz_catalog WHERE station_id = :station_id AND training_enabled = TRUE ORDER BY name;",
                        QUIZ_CATALOG_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(QuizCatalog.map())
                .all();
    }
}
