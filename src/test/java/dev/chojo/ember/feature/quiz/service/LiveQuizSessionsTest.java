/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Running live quizzes are found by id and by code, and dropped once nobody touched them for an hour. */
class LiveQuizSessionsTest {
    private static final LiveQuizSession.Setup SETUP =
            new LiveQuizSession.Setup(3, 4, "Knoten", List.of(7, 8), 30, true);

    private final MutableClock clock = new MutableClock();
    private final LiveQuizSessions sessions = new LiveQuizSessions(clock);

    @Test
    void aSessionIsFoundByIdAndByItsCodeInAnyCase() {
        var session = sessions.open(SETUP);

        assertEquals(LiveQuizSessions.CODE_LENGTH, session.code().length());
        assertTrue(sessions.byId(session.id()).isPresent());
        assertTrue(sessions.byCode(" " + session.code().toLowerCase(Locale.ROOT) + " ")
                .isPresent());
        assertEquals(List.of(7, 8), session.questionIds());
        assertEquals("Knoten", session.title());
    }

    @Test
    void everyRunningSessionHasACodeOfItsOwn() {
        var codes = new HashSet<String>();
        for (int i = 0; i < 200; i++) codes.add(sessions.open(SETUP).code());

        assertEquals(200, codes.size());
    }

    @Test
    void aClosedSessionIsFoundNeitherByIdNorByCode() {
        var session = sessions.open(SETUP);

        sessions.close(session);

        assertFalse(sessions.byId(session.id()).isPresent());
        assertFalse(sessions.byCode(session.code()).isPresent());
    }

    @Test
    void aSessionNobodyTouchedForAnHourIsDroppedWhileAUsedOneStays() {
        var idle = sessions.open(SETUP);
        var used = sessions.open(SETUP);
        clock.advance(Duration.ofMinutes(50));
        sessions.byCode(used.code());
        clock.advance(Duration.ofMinutes(11));

        sessions.scheduledTasks().getFirst().work().run();

        assertFalse(sessions.byId(idle.id()).isPresent());
        assertTrue(sessions.byId(used.id()).isPresent());
    }

    @Test
    void theSweepRunsEveryMinuteUnderItsOwnName() {
        var task = new LiveQuizSessions().scheduledTasks().getFirst();

        assertEquals("live-quiz-idle-sweep", task.name());
        assertEquals(Duration.ofMinutes(1), task.schedule().period());
    }

    @Test
    void aMemberJoinsOnceAndIsFoundByTheHashOfTheirToken() {
        var session = sessions.open(SETUP);

        assertTrue(session.join(5, "Lena M.", "hash-a"));
        assertFalse(session.join(5, "Lena M.", "hash-b"));

        assertTrue(session.hasJoined(5));
        assertEquals(5, session.participant("hash-a").orElseThrow().memberId());
        assertTrue(session.participant("hash-b").isEmpty());
        assertEquals(List.of(new LiveQuizSession.LiveQuizParticipant(5, "Lena M.")), session.participants());
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-09T18:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }

    @Test
    void pointsFollowTheShareAndShrinkWithTimeWhereSpeedCounts() {
        var fast = sessions.open(new LiveQuizSession.Setup(3, 4, "Knoten", List.of(7), 30, true));
        fast.join(5, "Lena M.", "a");
        fast.join(6, "Tom W.", "b");
        var question = mock(QuizQuestion.class);
        when(question.id()).thenReturn(7);
        fast.ask(0, question, clock.instant());
        clock.advance(Duration.ofSeconds(15));

        fast.answer(5, 7, "{}", 1, clock.instant());
        fast.answer(6, 7, "{}", 0.5, clock.instant());
        fast.reveal(null);

        var ranking = fast.snapshot().ranking();
        assertEquals(1250, ranking.getFirst().total());
        assertEquals(625, ranking.get(1).total());
    }
}
