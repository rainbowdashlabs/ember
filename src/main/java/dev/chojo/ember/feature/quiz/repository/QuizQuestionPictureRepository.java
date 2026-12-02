/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * The pictures a quiz question carries besides its main one.
 */
@Singleton
public class QuizQuestionPictureRepository {
    private static final String COLUMNS = "id, question_id, picture_key, created_at";

    public QuizQuestionPicture create(int questionId, UUID key) {
        return insertReturning(
                """
                INSERT INTO quiz_question_picture(question_id, picture_key)
                VALUES (:question_id, :key::UUID)
                RETURNING %s;""",
                call().bind("question_id", questionId).bind("key", key, UUID_STRING),
                QuizQuestionPicture.map(),
                COLUMNS);
    }

    /**
     * The picture with a key among the questions of one station's catalogs. A key is only ever looked
     * up through its station, so a key of another station is not found here.
     */
    public Optional<QuizQuestionPicture> findInStation(UUID key, int stationId) {
        return query("""
                        SELECT p.id, p.question_id, p.picture_key, p.created_at
                          FROM quiz_question_picture p
                          JOIN quiz_question q ON q.id = p.question_id
                          JOIN quiz_catalog c ON c.id = q.catalog_id
                         WHERE p.picture_key = :key::UUID
                           AND c.station_id = :station_id;""")
                .single(call().bind("key", key, UUID_STRING).bind("station_id", stationId))
                .map(QuizQuestionPicture.map())
                .first();
    }

    public List<QuizQuestionPicture> findByQuestion(int questionId) {
        return query("SELECT %s FROM quiz_question_picture WHERE question_id = :question_id ORDER BY id;", COLUMNS)
                .single(call().bind("question_id", questionId))
                .map(QuizQuestionPicture.map())
                .all();
    }

    /**
     * The further pictures of every question of a catalog, in the order they were added.
     */
    public List<QuizQuestionPicture> findByCatalog(int catalogId) {
        return query("""
                        SELECT p.id, p.question_id, p.picture_key, p.created_at
                          FROM quiz_question_picture p
                          JOIN quiz_question q ON q.id = p.question_id
                         WHERE q.catalog_id = :catalog_id
                         ORDER BY p.id;""")
                .single(call().bind("catalog_id", catalogId))
                .map(QuizQuestionPicture.map())
                .all();
    }

    public boolean delete(int id) {
        return deleteById("quiz_question_picture", id);
    }
}
