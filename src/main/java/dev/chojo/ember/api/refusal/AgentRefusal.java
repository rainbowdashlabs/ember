/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api.refusal;

import io.javalin.http.HttpStatus;

/**
 * The named refusals of {@link Refusal.Area#AGENT}: the AI agent and its runs.
 *
 * <p>A new refusal of this area goes at the end with the next free number, which is one above
 * the highest number here and in {@link RetiredRefusals}.
 */
public enum AgentRefusal implements Refusal {
    /** A run that is not here, or that somebody else started. One code, so runs of others cannot be counted. */
    AGENT_RUN_NOT_HERE(1, HttpStatus.NOT_FOUND, "That run of the AI agent is not here"),

    /** A second run started while the member's first one is still going. */
    AGENT_ALREADY_RUNNING(
            2, HttpStatus.CONFLICT, "A run of the AI agent is already going. Wait for it to end or stop it first"),

    /** A run started with a vendor neither the member nor the station holds a key for. */
    AGENT_NEEDS_A_KEY(3, HttpStatus.BAD_REQUEST, "There is no key for this AI provider"),

    /** A run the server could not start, as when it is shutting down. */
    AGENT_NOT_STARTED(4, HttpStatus.SERVICE_UNAVAILABLE, "The AI agent could not be started. Try again in a moment");

    private final Definition definition;

    AgentRefusal(int number, HttpStatus status, String message) {
        this.definition = new Definition(Area.AGENT, number, status, message);
    }

    @Override
    public Definition definition() {
        return definition;
    }
}
