/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.CatalogProgress;
import dev.chojo.ember.feature.quiz.entity.TrainingProgress;
import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/** The training progress of members, one row per member and question. */
@Singleton
public class QuizTrainingRepository {
    /**
     * The progress of a member on one question. The counts start again at zero when the question's content changed
     * after the last answer, so its statistics hold only answers to what it asks now; the box stays.
     */
    public Optional<TrainingProgress> find(int memberId, int questionId) {
        return query("""
                SELECT p.member_id, p.question_id, p.box,
                       CASE WHEN p.last_answered_at < q.content_changed_at THEN 0 ELSE p.right_count END AS right_count,
                       CASE WHEN p.last_answered_at < q.content_changed_at THEN 0 ELSE p.partly_count END AS partly_count,
                       CASE WHEN p.last_answered_at < q.content_changed_at THEN 0 ELSE p.wrong_count END AS wrong_count,
                       p.last_answered_at, p.due_at
                FROM quiz_training_progress p
                JOIN quiz_question q ON q.id = p.question_id
                WHERE p.member_id = :member_id AND p.question_id = :question_id;""")
                .single(call().bind("member_id", memberId).bind("question_id", questionId))
                .map(TrainingProgress.map())
                .first();
    }

    /** The progress of a member on the questions of one catalog. */
    public List<TrainingProgress> findInCatalog(int memberId, int catalogId) {
        return query("""
                SELECT p.member_id, p.question_id, p.box, p.right_count, p.partly_count, p.wrong_count,
                       p.last_answered_at, p.due_at
                FROM quiz_training_progress p
                JOIN quiz_question q ON q.id = p.question_id
                WHERE p.member_id = :member_id AND q.catalog_id = :catalog_id;""")
                .single(call().bind("member_id", memberId).bind("catalog_id", catalogId))
                .map(TrainingProgress.map())
                .all();
    }

    /**
     * How far a member has got in each training catalog of a station, counted in one query: the questions never
     * answered, those in each box, and those due now with the never answered ones among them.
     */
    public List<CatalogProgress> countByCatalog(int stationId, int memberId) {
        return query("""
                SELECT c.id AS catalog_id,
                       count(q.id) FILTER (WHERE p.question_id IS NULL) AS unseen,
                       count(q.id) FILTER (WHERE p.box = 1) AS box1,
                       count(q.id) FILTER (WHERE p.box = 2) AS box2,
                       count(q.id) FILTER (WHERE p.box = 3) AS box3,
                       count(q.id) FILTER (WHERE p.box = 4) AS box4,
                       count(q.id) FILTER (WHERE p.box = 5) AS box5,
                       count(q.id) FILTER (WHERE p.question_id IS NULL OR p.due_at <= now()) AS due,
                       coalesce(array_agg(DISTINCT q.difficulty ORDER BY q.difficulty)
                                FILTER (WHERE q.difficulty IS NOT NULL), '{}') AS levels
                FROM quiz_catalog c
                LEFT JOIN quiz_question q ON q.catalog_id = c.id
                LEFT JOIN quiz_training_progress p ON p.question_id = q.id AND p.member_id = :member_id
                WHERE c.station_id = :station_id AND c.training_enabled
                GROUP BY c.id
                ORDER BY c.id;""")
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(row -> new CatalogProgress(
                        row.getInt("catalog_id"),
                        row.getInt("unseen"),
                        List.of(
                                row.getInt("box1"),
                                row.getInt("box2"),
                                row.getInt("box3"),
                                row.getInt("box4"),
                                row.getInt("box5")),
                        row.getInt("due"),
                        List.of((Integer[]) row.getArray("levels").getArray()),
                        List.of()))
                .all();
    }

    /** The categories the questions of each training catalog of a station fall into, by catalog id. */
    public Map<Integer, List<CatalogProgress.TrainingCategory>> trainingCategories(int stationId) {
        var byCatalog = new HashMap<Integer, List<CatalogProgress.TrainingCategory>>();
        query("""
                SELECT q.catalog_id, k.id, k.name, count(*) AS questions
                FROM quiz_question q
                JOIN quiz_catalog c ON c.id = q.catalog_id
                JOIN quiz_category k ON k.id = q.category_id
                WHERE c.station_id = :station_id AND c.training_enabled
                GROUP BY q.catalog_id, k.id, k.name, k.position
                ORDER BY k.position, k.name;""")
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(
                        row.getInt("catalog_id"),
                        new CatalogProgress.TrainingCategory(
                                row.getInt("id"), row.getString("name"), row.getInt("questions"))))
                .all()
                .forEach(entry -> byCatalog
                        .computeIfAbsent(entry.getKey(), key -> new ArrayList<>())
                        .add(entry.getValue()));
        return byCatalog;
    }

    public void save(TrainingProgress progress) {
        query("""
                INSERT INTO quiz_training_progress(member_id, question_id, box, right_count, partly_count, wrong_count,
                                                   last_answered_at, due_at)
                VALUES (:member_id, :question_id, :box, :right_count, :partly_count, :wrong_count, :last_answered_at,
                        :due_at)
                ON CONFLICT (member_id, question_id) DO UPDATE
                SET box = excluded.box, right_count = excluded.right_count, partly_count = excluded.partly_count,
                    wrong_count = excluded.wrong_count, last_answered_at = excluded.last_answered_at,
                    due_at = excluded.due_at;""")
                .single(call().bind("member_id", progress.memberId())
                        .bind("question_id", progress.questionId())
                        .bind("box", progress.box())
                        .bind("right_count", progress.rightCount())
                        .bind("partly_count", progress.partlyCount())
                        .bind("wrong_count", progress.wrongCount())
                        .bind("last_answered_at", progress.lastAnsweredAt(), INSTANT_TIMESTAMP)
                        .bind("due_at", progress.dueAt(), INSTANT_TIMESTAMP))
                .insert();
    }
}
