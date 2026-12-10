/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.feature.quiz.service.LiveQuizSession;
import dev.chojo.ember.feature.quiz.service.LiveQuizSignals;
import dev.chojo.ember.feature.quiz.service.LiveQuizStream;
import io.javalin.http.sse.SseClient;
import org.jspecify.annotations.Nullable;

/**
 * A live quiz stream written as server-sent events. Sends are one at a time, because the heartbeat and a change can
 * arrive together and two events written into each other are neither.
 */
final class SseLiveQuizStream implements LiveQuizStream {
    private final SseClient client;

    private SseLiveQuizStream(SseClient client) {
        this.client = client;
    }

    /**
     * Hands an opened stream to the hub, which drops it again once the page closes.
     *
     * @param memberId the participant whose phone opened it, or null for the projector
     */
    static void attach(LiveQuizSignals signals, LiveQuizSession session, @Nullable Integer memberId, SseClient client) {
        var stream = new SseLiveQuizStream(client);
        client.keepAlive();
        var listener = signals.join(session, memberId, stream);
        client.onClose(() -> signals.leave(session.id(), listener));
    }

    @Override
    public synchronized boolean send(String event, Object data) {
        if (client.terminated()) return false;
        client.sendEvent(event, data);
        return !client.terminated();
    }

    @Override
    public synchronized void close() {
        if (!client.terminated()) client.close();
    }
}
