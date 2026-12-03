/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A picture of a quiz question besides its main one. The question's config names the pictures it uses
 * by their key, and the file is stored under that key, so neither has to change when a station moves
 * and its rows get new ids.
 *
 * @param id         the picture's row id
 * @param questionId the question it belongs to
 * @param key        the random key the config names it by, also its storage key
 * @param createdAt  when it was uploaded
 */
public record QuizQuestionPicture(int id, int questionId, UUID key, Instant createdAt) {

    public static RowMapping<QuizQuestionPicture> map() {
        return row -> new QuizQuestionPicture(
                row.getInt("id"),
                row.getInt("question_id"),
                row.get("picture_key", UUID_STRING),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
