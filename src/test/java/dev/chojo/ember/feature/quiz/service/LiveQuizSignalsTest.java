/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every stream of a live quiz receives what its page shows when it opens and on every change, is told once the quiz
 * ended, and is dropped once its page is gone.
 */
class LiveQuizSignalsTest {
    private final LiveQuizSessions sessions = new LiveQuizSessions();
    private final LiveQuizSignals signals =
            new LiveQuizSignals(sessions, new LiveQuizViews(new QuizQuestionSanitizer()));
    private final LiveQuizSession session =
            sessions.open(new LiveQuizSession.Setup(3, 4, "Knoten", List.of(7), 30, false));

    @Test
    void theProjectorAndAPhoneEachReceiveTheirOwnState() {
        var projector = new Recorder(true);
        var phone = new Recorder(true);
        signals.join(session, null, projector);
        signals.join(session, 5, phone);

        signals.publish(session);

        assertEquals(List.of("state", "state"), projector.events);
        assertInstanceOf(LiveQuizViews.LiveQuizHostState.class, projector.data.getLast());
        assertInstanceOf(LiveQuizViews.LiveQuizPhoneState.class, phone.data.getLast());
        assertEquals(2, signals.openFor(session.id()));
    }

    @Test
    void anEndedQuizIsAnnouncedOnceAndItsStreamsDropped() {
        var phone = new Recorder(true);
        signals.join(session, 5, phone);

        signals.ended(session.id());
        signals.ended(session.id());

        assertEquals(List.of("state", "ended"), phone.events);
        assertTrue(phone.closed);
        assertEquals(0, signals.openFor(session.id()));
    }

    @Test
    void aStreamThatCannotBeWrittenIsDroppedAndAClosedPageLeaves() {
        var gone = new Recorder(false);
        var open = new Recorder(true);
        signals.join(session, 5, gone);
        var listener = signals.join(session, 6, open);
        assertEquals(1, signals.openFor(session.id()));

        signals.leave(session.id(), listener);

        assertEquals(0, signals.openFor(session.id()));
    }

    @Test
    void aStreamKeepsTheNewestStateWhenAnOlderOneArrivesLate() {
        var phone = new Recorder(true);
        var listener = signals.join(session, 5, phone);

        signals.deliver(session.id(), listener, "newer", 7);
        signals.deliver(session.id(), listener, "older", 6);
        signals.deliver(session.id(), listener, "again", 7);

        assertEquals(List.of("newer", "again"), phone.data.subList(1, phone.data.size()));
    }

    @Test
    void theHeartbeatPingsRunningQuizzesAndEndsTheStreamsOfGoneOnes() {
        var running = new Recorder(true);
        var other = sessions.open(new LiveQuizSession.Setup(3, 4, "Stiche", List.of(7), 30, false));
        var dropped = new Recorder(true);
        signals.join(session, 5, running);
        signals.join(other, 5, dropped);
        sessions.close(other);

        var task = signals.scheduledTasks().getFirst();
        task.work().run();

        assertEquals("ping", running.events.getLast());
        assertEquals("ended", dropped.events.getLast());
        assertEquals("live-quiz-stream-heartbeat", task.name());
        assertEquals(Duration.ofSeconds(20), task.schedule().period());
    }

    private static final class Recorder implements LiveQuizStream {
        private final boolean alive;
        private final List<String> events = new ArrayList<>();
        private final List<Object> data = new ArrayList<>();
        private boolean closed;

        private Recorder(boolean alive) {
            this.alive = alive;
        }

        @Override
        public boolean send(String event, Object payload) {
            events.add(event);
            data.add(payload);
            return alive;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
