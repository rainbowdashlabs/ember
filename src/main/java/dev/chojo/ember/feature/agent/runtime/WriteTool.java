/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.api.StationSession;
import tools.jackson.databind.JsonNode;

/**
 * A tool that asks for a change instead of making it. In a run it answers with {@link ToolOutcome#pendingAction},
 * which records the change as waiting; the change happens through {@link #carryOut} only once the member who started
 * the run confirms it, possibly edited.
 *
 * <p>The member may send any payload with the confirmation, so {@link #carryOut} checks it as fully as the route
 * making the same change would, and checks access with the session of the confirmation, not the one of the run.
 *
 * <p>{@link #carryOut} runs inside the transaction that records the decision, while the change is locked. It writes
 * only through repositories, which join that transaction, and does no slow work outside the database. Anything that
 * reaches beyond it, such as a notification or a message to a partner, goes through
 * {@link dev.chojo.ember.util.sql.Transactions#afterCommit}, so a change that fails afterwards leaves no trace.
 */
public interface WriteTool extends AgentTool {
    @Override
    default boolean writes() {
        return true;
    }

    /**
     * Makes the change the member confirmed.
     *
     * @param session the member confirming, with the permissions they hold now
     * @param payload the change as the run recorded it, or as the member edited it
     * @return what the change produced, such as the id of what was created, as the run page shows it
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the payload does not fit or the member may not make
     *                                                     the change
     */
    JsonNode carryOut(StationSession session, JsonNode payload);
}
