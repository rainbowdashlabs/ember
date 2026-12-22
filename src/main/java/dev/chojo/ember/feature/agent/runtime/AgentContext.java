/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.api.StationSession;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The run a tool call belongs to: the member it acts as, the language it is written in, what it may still read, and
 * what tools remember between their calls.
 *
 * <p>The session is the one the run was started with, so the run holds the permissions the member had at that
 * moment and tools check access with them as the routes would.
 */
public final class AgentContext {
    private final StationSession session;
    private final String locale;
    private final ReadBudget readBudget;
    private final Map<Class<?>, Object> state = new ConcurrentHashMap<>();

    /**
     * @param session    the member the run acts as
     * @param locale     the language the prompts and the results are written in, {@code de} or {@code en}
     * @param readBudget what the run may read of the documents
     */
    public AgentContext(StationSession session, String locale, ReadBudget readBudget) {
        this.session = session;
        this.locale = locale;
        this.readBudget = readBudget;
    }

    public StationSession session() {
        return session;
    }

    public int stationId() {
        return session.stationId();
    }

    public String locale() {
        return locale;
    }

    public ReadBudget readBudget() {
        return readBudget;
    }

    /**
     * What tools keep about this run between their calls, such as the documents read so far, one object per type.
     *
     * @param type    the type of what is kept, which is also its key
     * @param initial makes the first one when nothing of that type is kept yet
     * @return the kept object
     */
    public <T> T state(Class<T> type, Supplier<T> initial) {
        return type.cast(state.computeIfAbsent(type, _ -> initial.get()));
    }
}
