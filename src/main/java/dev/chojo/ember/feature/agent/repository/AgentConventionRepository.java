/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.repository;

import dev.chojo.ember.feature.agent.entity.AgentToolset;
import jakarta.inject.Singleton;

import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** The convention document a station preselects per kind of agent task, stored as the ref the agent names it by. */
@Singleton
public class AgentConventionRepository {

    public Optional<String> find(int stationId, AgentToolset toolset) {
        return query("SELECT document_ref FROM agent_convention WHERE station_id = :station_id AND toolset = :toolset;")
                .single(call().bind("station_id", stationId).bind("toolset", toolset))
                .map(row -> row.getString("document_ref"))
                .first();
    }

    public void set(int stationId, AgentToolset toolset, String documentRef) {
        query("""
                INSERT INTO agent_convention(station_id, toolset, document_ref)
                VALUES (:station_id, :toolset, :document_ref)
                ON CONFLICT (station_id, toolset) DO UPDATE SET document_ref = excluded.document_ref;""")
                .single(call().bind("station_id", stationId)
                        .bind("toolset", toolset)
                        .bind("document_ref", documentRef))
                .insert();
    }

    public void clear(int stationId, AgentToolset toolset) {
        query("DELETE FROM agent_convention WHERE station_id = :station_id AND toolset = :toolset;")
                .single(call().bind("station_id", stationId).bind("toolset", toolset))
                .delete();
    }
}
