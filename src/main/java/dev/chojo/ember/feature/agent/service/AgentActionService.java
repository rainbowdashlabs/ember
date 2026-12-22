/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.AgentAction;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.repository.AgentRunRepository;
import dev.chojo.ember.feature.agent.runtime.AgentToolRegistry;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * Confirms and rejects the changes write tools asked for in a run.
 *
 * <p>Only the member who started the run decides, whether the run still goes on or has ended. A confirmation carries
 * the change out through its tool with the member's current session, inside the transaction that records the
 * decision, so a change that fails leaves it waiting and two decisions on one change cannot both go through.
 */
@Singleton
public class AgentActionService {
    private final AgentRunService runs;
    private final AgentRunRepository repository;
    private final AgentToolRegistry tools;

    @Inject
    public AgentActionService(AgentRunService runs, AgentRunRepository repository, AgentToolRegistry tools) {
        this.runs = runs;
        this.repository = repository;
        this.tools = tools;
    }

    /**
     * Carries out a change of the member's run.
     *
     * @param position the position of the step that holds the change
     * @param edited   the change as the member edited it, or {@code null} to carry it out as asked for
     * @return the change as it was carried out, with what it produced
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_RUN_NOT_HERE} for a run that is
     *                                                     gone or somebody else's,
     *                                                     {@link AgentRefusal#AGENT_ACTION_NOT_HERE} for a position
     *                                                     without a change,
     *                                                     {@link AgentRefusal#AGENT_ACTION_DECIDED} once decided,
     *                                                     {@link AgentRefusal#AGENT_ACTION_NOT_ALLOWED} when the
     *                                                     member may no longer use the tool, and whatever the tool
     *                                                     refuses about the change
     */
    public AgentAction confirm(StationSession session, int runId, int position, @Nullable JsonNode edited) {
        return Transactions.call(() -> {
            var action = pending(session, runId, position);
            var tool =
                    tools.writeTool(action.tool(), session).orElseThrow(AgentRefusal.AGENT_ACTION_NOT_ALLOWED::raise);
            JsonNode payload = edited == null || edited.isNull() ? action.payload() : edited;
            JsonNode result = tool.carryOut(session, payload);
            repository.decide(runId, position, AgentActionState.CONFIRMED, payload, result);
            return reread(runId, position);
        });
    }

    /**
     * Turns down a change of the member's run; nothing happens.
     *
     * @return the change as it now stands
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link AgentRefusal#AGENT_RUN_NOT_HERE} for a run that is
     *                                                     gone or somebody else's,
     *                                                     {@link AgentRefusal#AGENT_ACTION_NOT_HERE} for a position
     *                                                     without a change,
     *                                                     {@link AgentRefusal#AGENT_ACTION_DECIDED} once decided
     */
    public AgentAction reject(StationSession session, int runId, int position) {
        return Transactions.call(() -> {
            var action = pending(session, runId, position);
            repository.decide(runId, position, AgentActionState.REJECTED, action.payload(), null);
            return reread(runId, position);
        });
    }

    private AgentAction pending(StationSession session, int runId, int position) {
        runs.ownRun(session.stationId(), session.member().id(), runId);
        var action = repository.lockAction(runId, position).orElseThrow(AgentRefusal.AGENT_ACTION_NOT_HERE::raise);
        if (action.state() != AgentActionState.PENDING) throw AgentRefusal.AGENT_ACTION_DECIDED.raise();
        return action;
    }

    private AgentAction reread(int runId, int position) {
        return repository.lockAction(runId, position).orElseThrow();
    }
}
