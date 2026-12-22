/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.entity.StoredQuizSource;
import jakarta.inject.Singleton;

import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/** The wiki passages questions rest on. */
@Singleton
public class QuizSourceRefRepository {

    /**
     * Keeps a question's sources in the order given.
     *
     * @param questionId the question, which holds none yet
     */
    public void insert(int questionId, List<QuizSourceRef> sources) {
        for (int position = 0; position < sources.size(); position++) {
            var source = sources.get(position);
            query("""
                    INSERT INTO quiz_question_source_ref(question_id, position, kb_file_id, partner_station_uid,
                                                         partner_file_id, document_title, file_version, station_name,
                                                         excerpt)
                    VALUES (:question_id, :position, :kb_file_id, :partner_station_uid::UUID, :partner_file_id,
                            :document_title, :file_version, :station_name, :excerpt);""")
                    .single(call().bind("question_id", questionId)
                            .bind("position", position + 1)
                            .bind("kb_file_id", source.fileId())
                            .bind("partner_station_uid", source.partnerStationUid(), UUID_STRING)
                            .bind("partner_file_id", source.partnerFileId())
                            .bind("document_title", source.title())
                            .bind("file_version", source.version())
                            .bind("station_name", source.stationName())
                            .bind("excerpt", source.excerpt()))
                    .insert();
        }
    }

    /**
     * A question's sources in their order. A document of the station that sits in the wiki's trash is read without
     * its file id, like one that is deleted for good, so nothing links to a page that cannot open it; the document it
     * still names is kept beside it, so whether a reader may see it can still be asked.
     */
    public List<StoredQuizSource> findByQuestion(int questionId) {
        return query("""
                SELECT f.id AS kb_file_id, s.kb_file_id AS stored_file_id, s.partner_station_uid, s.partner_file_id,
                       s.document_title, s.file_version, s.station_name, s.excerpt
                FROM quiz_question_source_ref s
                         LEFT JOIN kb_file f ON f.id = s.kb_file_id AND f.deleted_at IS NULL
                WHERE s.question_id = :question_id
                ORDER BY s.position;""")
                .single(call().bind("question_id", questionId))
                .map(StoredQuizSource.map())
                .all();
    }
}
