/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.RandomTokens;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The live quizzes running on this instance, found by the id the projector uses or the code phones join with.
 *
 * <p>Sessions live in memory only, because a session is short and keeps nothing of its own once it ends. A
 * session nobody touched for an hour is dropped by a sweep every minute. Codes are six characters of the readable
 * alphabet and unique among the running sessions.
 */
@Singleton
public class LiveQuizSessions implements TaskSource {
    static final int CODE_LENGTH = 6;
    static final Duration IDLE_LIMIT = Duration.ofHours(1);
    private static final Duration SWEEP = Duration.ofMinutes(1);
    private static final Logger log = LoggerFactory.getLogger(LiveQuizSessions.class);

    private final Map<UUID, LiveQuizSession> byId = new ConcurrentHashMap<>();
    private final Map<String, LiveQuizSession> byCode = new ConcurrentHashMap<>();
    private final Clock clock;

    @Inject
    public LiveQuizSessions() {
        this(Clock.systemUTC());
    }

    public LiveQuizSessions(Clock clock) {
        this.clock = clock;
    }

    /** Opens a session with a fresh id and a code no running session holds. */
    public LiveQuizSession open(LiveQuizSession.Setup setup) {
        while (true) {
            var code = RandomTokens.readableCode(CODE_LENGTH);
            var session = new LiveQuizSession(
                    UUID.randomUUID(), code, setup, ThreadLocalRandom.current().nextLong(), clock.instant());
            if (byCode.putIfAbsent(code, session) == null) {
                byId.put(session.id(), session);
                log.info("Opened live quiz {} at station {}", session.id(), setup.stationId());
                return session;
            }
        }
    }

    /** Whether a session with this id still runs, without counting the question as a use. */
    public boolean isOpen(UUID id) {
        return byId.containsKey(id);
    }

    /** The running session with this id, touched as used. */
    public Optional<LiveQuizSession> byId(UUID id) {
        return touched(byId.get(id));
    }

    /** The running session phones join with this code, in any case, touched as used. */
    public Optional<LiveQuizSession> byCode(String code) {
        return touched(byCode.get(code.strip().toUpperCase(Locale.ROOT)));
    }

    private Optional<LiveQuizSession> touched(LiveQuizSession session) {
        if (session == null) return Optional.empty();
        session.touch(clock.instant());
        return Optional.of(session);
    }

    /** Ends a session, after which neither its id nor its code leads anywhere. */
    public void close(LiveQuizSession session) {
        byId.remove(session.id());
        byCode.remove(session.code(), session);
        log.info("Closed live quiz {}", session.id());
    }

    /** Drops every session nobody touched within the idle limit. */
    void dropIdle() {
        var limit = clock.instant().minus(IDLE_LIMIT);
        List.copyOf(byId.values()).stream()
                .filter(session -> session.idleSince(limit))
                .forEach(this::close);
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask("live-quiz-idle-sweep", Schedule.fixedRate(SWEEP, SWEEP), this::dropIdle));
    }
}
