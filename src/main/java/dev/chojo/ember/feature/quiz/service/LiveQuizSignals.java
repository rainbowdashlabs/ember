/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The open streams of every running live quiz: the projector's and each phone's.
 *
 * <p>Whenever a session changes, every stream of it is sent a {@code state} event with what its page shows: the
 * projector the {@link LiveQuizViews.LiveQuizHostState}, a phone the {@link LiveQuizViews.LiveQuizPhoneState} of its participant.
 * Two changes made at once build their states in either order, so a stream is never sent a state older than the
 * last one it received. A session that ended is sent {@code ended} once and its streams are closed and dropped.
 * Every stream is sent a {@code ping} every 20 seconds, which keeps proxies from closing a quiet connection and lets
 * a page notice a stream that went silent; the same beat finds the sessions that ended without anybody pressing the
 * button.
 */
@Singleton
public class LiveQuizSignals implements TaskSource {
    public static final String STATE = "state";
    public static final String ENDED = "ended";
    private static final String ALIVE = "ok";
    private static final Duration HEARTBEAT = Duration.ofSeconds(20);

    private final Map<UUID, Set<Listener>> listeners = new ConcurrentHashMap<>();
    private final LiveQuizSessions sessions;
    private final LiveQuizViews views;

    @Inject
    public LiveQuizSignals(LiveQuizSessions sessions, LiveQuizViews views) {
        this.sessions = sessions;
        this.views = views;
    }

    /**
     * Takes in a newly opened stream and sends it the session's state at once.
     *
     * @param session  the session
     * @param memberId the participant whose phone opened it, or null for the projector
     * @param stream   the stream
     * @return the handle to drop it with once its page closes
     */
    public Listener join(LiveQuizSession session, @Nullable Integer memberId, LiveQuizStream stream) {
        var listener = new Listener(memberId, stream);
        listeners
                .computeIfAbsent(session.id(), id -> ConcurrentHashMap.newKeySet())
                .add(listener);
        sendState(session, listener);
        return listener;
    }

    /** Drops a stream whose page closed. */
    public void leave(UUID sessionId, Listener listener) {
        listeners.computeIfPresent(sessionId, (id, open) -> {
            open.remove(listener);
            return open.isEmpty() ? null : open;
        });
    }

    /** Sends every stream of the session what its page shows now. */
    public void publish(LiveQuizSession session) {
        for (var listener : List.copyOf(listeners.getOrDefault(session.id(), Set.of()))) {
            sendState(session, listener);
        }
    }

    /** Sends {@code ended} to every stream of an ended session, closes them and drops them. */
    public void ended(UUID sessionId) {
        var open = listeners.remove(sessionId);
        if (open == null) return;
        for (var listener : open) {
            listener.stream().send(ENDED, ALIVE);
            listener.stream().close();
        }
    }

    /** How many streams are open for a session. */
    public int openFor(UUID sessionId) {
        return listeners.getOrDefault(sessionId, Set.of()).size();
    }

    /** Sends a stream the state its page shows now, unless it was sent a newer one already. */
    private void sendState(LiveQuizSession session, Listener listener) {
        Object state;
        long version;
        var memberId = listener.memberId();
        if (memberId == null) {
            var host = views.host(session);
            state = host;
            version = host.version();
        } else {
            var phone = views.phone(session, memberId);
            state = phone;
            version = phone.version();
        }
        deliver(session.id(), listener, state, version);
    }

    /** Sends a stream a state of the version given, unless it was sent a newer one already. */
    void deliver(UUID sessionId, Listener listener, Object state, long version) {
        synchronized (listener) {
            if (version < listener.sent) return;
            listener.sent = version;
            send(sessionId, listener, STATE, state);
        }
    }

    /** Pings every open stream, and ends the streams of sessions that are gone. */
    void heartbeat() {
        for (var entry : Map.copyOf(listeners).entrySet()) {
            if (!sessions.isOpen(entry.getKey())) {
                ended(entry.getKey());
                continue;
            }
            for (var listener : List.copyOf(entry.getValue())) send(entry.getKey(), listener, "ping", ALIVE);
        }
    }

    private void send(UUID sessionId, Listener listener, String event, Object data) {
        if (!listener.stream().send(event, data)) leave(sessionId, listener);
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "live-quiz-stream-heartbeat", Schedule.fixedRate(HEARTBEAT, HEARTBEAT), this::heartbeat));
    }

    /** One open stream, with the version of the last state it was sent. */
    public static final class Listener {
        private final @Nullable Integer memberId;
        private final LiveQuizStream stream;
        private long sent = -1;

        /**
         * @param memberId the participant whose phone opened it, or null for the projector
         * @param stream   the stream
         */
        Listener(@Nullable Integer memberId, LiveQuizStream stream) {
            this.memberId = memberId;
            this.stream = stream;
        }

        @Nullable
        Integer memberId() {
            return memberId;
        }

        LiveQuizStream stream() {
            return stream;
        }
    }
}
