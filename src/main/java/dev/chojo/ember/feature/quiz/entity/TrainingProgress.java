/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * What one member has shown they know of one question, in the boxes of a learning card box.
 *
 * @param memberId       the member who trains
 * @param questionId     the question
 * @param box            the box, 1 for not known yet to 5 for well known
 * @param rightCount     how often it was answered right
 * @param partlyCount    how often it was answered partly right
 * @param wrongCount     how often it was answered wrong
 * @param lastAnsweredAt when it was last answered
 * @param dueAt          from when it is due again
 */
public record TrainingProgress(
        int memberId,
        int questionId,
        int box,
        int rightCount,
        int partlyCount,
        int wrongCount,
        Instant lastAnsweredAt,
        Instant dueAt) {
    public static final int FIRST_BOX = 1;
    public static final int LAST_BOX = 5;

    /** How long a question waits in each box before it is due again, from the first box to the last. */
    private static final List<Duration> WAIT =
            List.of(Duration.ZERO, Duration.ofDays(3), Duration.ofDays(7), Duration.ofDays(14), Duration.ofDays(30));

    /** The days a question waits in the given box before it is due again. */
    public static int waitDays(int box) {
        return (int) WAIT.get(Math.clamp(box, FIRST_BOX, LAST_BOX) - 1).toDays();
    }

    /** The progress of a question never answered before, which an answer then moves on from. */
    public static TrainingProgress first(int memberId, int questionId, Instant now) {
        return new TrainingProgress(memberId, questionId, FIRST_BOX, 0, 0, 0, now, now);
    }

    /**
     * The progress after one more answer: right climbs a box, partly right stays, wrong falls back to the first box.
     * The question is due again after the wait of the box it lands in.
     */
    public TrainingProgress after(TrainingOutcome outcome, Instant now) {
        int next =
                switch (outcome) {
                    case RIGHT -> Math.min(box + 1, LAST_BOX);
                    case PARTLY -> box;
                    case WRONG -> FIRST_BOX;
                };
        return new TrainingProgress(
                memberId,
                questionId,
                next,
                rightCount + (outcome == TrainingOutcome.RIGHT ? 1 : 0),
                partlyCount + (outcome == TrainingOutcome.PARTLY ? 1 : 0),
                wrongCount + (outcome == TrainingOutcome.WRONG ? 1 : 0),
                now,
                now.plus(WAIT.get(next - 1)));
    }

    public static RowMapping<TrainingProgress> map() {
        return row -> new TrainingProgress(
                row.getInt("member_id"),
                row.getInt("question_id"),
                row.getInt("box"),
                row.getInt("right_count"),
                row.getInt("partly_count"),
                row.getInt("wrong_count"),
                row.get("last_answered_at", INSTANT_TIMESTAMP),
                row.get("due_at", INSTANT_TIMESTAMP));
    }
}
