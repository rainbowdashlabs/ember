/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * The last host change of each group this instance hosts or hosted: the roster the old host sealed naming the
 * new host, and while a handover to another instance waits for its answer, what travels with it.
 */
@Singleton
public class GroupHandoverRepository {
    private static final String COLUMNS =
            "group_uid, new_host_base_url, roster_payload, roster_signature, state_payload, pending, handed_over_at";

    /**
     * A host change.
     *
     * @param groupUid        the group
     * @param newHostBaseUrl  where the host after the change is reached
     * @param rosterPayload   the roster the old host sealed, naming the new host
     * @param rosterSignature the old host station's signature over it
     * @param statePayload    what travels to the new host while the handover waits, or {@code null}
     * @param pending         whether the new host has not confirmed yet
     * @param handedOverAt    when the change was made
     */
    public record Handover(
            UUID groupUid,
            String newHostBaseUrl,
            String rosterPayload,
            String rosterSignature,
            @Nullable String statePayload,
            boolean pending,
            Instant handedOverAt) {}

    /**
     * Records a done host change, replacing an earlier record of the same group.
     *
     * @param groupUid        the group
     * @param newHostBaseUrl  where the new host is reached
     * @param rosterPayload   the roster that names it, as it travels
     * @param rosterSignature its signature
     */
    public void record(UUID groupUid, String newHostBaseUrl, String rosterPayload, String rosterSignature) {
        save(groupUid, newHostBaseUrl, rosterPayload, rosterSignature, null, false);
    }

    /**
     * Records a handover to another instance that waits for its answer.
     *
     * @param groupUid        the group
     * @param newHostBaseUrl  where the new host is reached
     * @param rosterPayload   the roster that names it
     * @param rosterSignature its signature
     * @param statePayload    what travels to the new host
     */
    public void recordPending(
            UUID groupUid, String newHostBaseUrl, String rosterPayload, String rosterSignature, String statePayload) {
        save(groupUid, newHostBaseUrl, rosterPayload, rosterSignature, statePayload, true);
    }

    private void save(
            UUID groupUid,
            String newHostBaseUrl,
            String rosterPayload,
            String rosterSignature,
            @Nullable String statePayload,
            boolean pending) {
        query("""
                INSERT INTO federation_group_handover(group_uid, new_host_base_url, roster_payload, roster_signature,
                                                      state_payload, pending)
                VALUES (:group_uid::UUID, :url, :payload, :signature, :state, :pending)
                ON CONFLICT (group_uid) DO UPDATE
                SET new_host_base_url = excluded.new_host_base_url, roster_payload = excluded.roster_payload,
                    roster_signature = excluded.roster_signature, state_payload = excluded.state_payload,
                    pending = excluded.pending, handed_over_at = now();""")
                .single(call().bind("group_uid", groupUid, UUID_STRING)
                        .bind("url", newHostBaseUrl)
                        .bind("payload", rosterPayload)
                        .bind("signature", rosterSignature)
                        .bind("state", statePayload)
                        .bind("pending", pending))
                .insert();
    }

    /**
     * The host change of a group.
     *
     * @param groupUid the group
     * @return the change, or empty when none is recorded
     */
    public Optional<Handover> find(UUID groupUid) {
        return query("SELECT %s FROM federation_group_handover WHERE group_uid = :group_uid::UUID;", COLUMNS)
                .single(call().bind("group_uid", groupUid, UUID_STRING))
                .map(row -> new Handover(
                        row.get("group_uid", UUID_STRING),
                        row.getString("new_host_base_url"),
                        row.getString("roster_payload"),
                        row.getString("roster_signature"),
                        row.getString("state_payload"),
                        row.getBoolean("pending"),
                        row.get("handed_over_at", INSTANT_TIMESTAMP)))
                .first();
    }

    /**
     * The handovers that wait for their answer.
     *
     * @return the groups whose handover waits
     */
    public List<UUID> findPending() {
        return query("SELECT group_uid FROM federation_group_handover WHERE pending ORDER BY handed_over_at;")
                .single()
                .map(row -> row.get("group_uid", UUID_STRING))
                .all();
    }

    /**
     * Forgets the host change of a group: once this instance hosts it again, or when a handover was refused.
     *
     * @param groupUid the group
     */
    public void forget(UUID groupUid) {
        query("DELETE FROM federation_group_handover WHERE group_uid = :group_uid::UUID;")
                .single(call().bind("group_uid", groupUid, UUID_STRING))
                .delete();
    }

    /**
     * Removes the done host changes made before the given moment.
     *
     * @param before the latest change removed
     * @return how many were removed
     */
    public int deleteBefore(Instant before) {
        return query("DELETE FROM federation_group_handover WHERE NOT pending AND handed_over_at < :before;")
                .single(call().bind("before", before, INSTANT_TIMESTAMP))
                .delete()
                .rows();
    }
}
