/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

/** One open stream of a live quiz to the projector or to one phone. */
public interface LiveQuizStream {

    /**
     * Sends one named event.
     *
     * @param event the event's name
     * @param data  what it carries, written as JSON
     * @return false once the page is gone, which takes the stream out of the hub
     */
    boolean send(String event, Object data);

    /** Closes the connection, once the quiz it belongs to has ended. */
    void close();
}
