/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.feature.federationgroup.entity.GroupJoin;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** The requests stations here sent to join groups hosted elsewhere, until they got in or gave up. */
@Singleton
public class GroupJoinRepository {
    private static final String COLUMNS = "id, station_id, group_uid, host_base_url, created_at, checked_at";

    /**
     * Records that a station asked to join. Asking again starts the record over.
     *
     * @param stationId   the asking station
     * @param groupUid    the group
     * @param hostBaseUrl where the host is reached
     * @return the record
     */
    public GroupJoin open(int stationId, UUID groupUid, String hostBaseUrl) {
        return insertReturning(
                """
                INSERT INTO federation_group_join(station_id, group_uid, host_base_url)
                VALUES (:station_id, :group_uid::UUID, :host_base_url)
                ON CONFLICT (station_id, group_uid) DO UPDATE
                SET host_base_url = excluded.host_base_url, created_at = now(), checked_at = NULL
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("group_uid", groupUid, UUID_STRING)
                        .bind("host_base_url", hostBaseUrl),
                GroupJoin.map(),
                COLUMNS);
    }

    /**
     * The open requests to join a group.
     *
     * @param groupUid the group
     * @return the requests stations here sent to it
     */
    public List<GroupJoin> findOpen(UUID groupUid) {
        return query("SELECT %s FROM federation_group_join WHERE group_uid = :group_uid::UUID ORDER BY id;", COLUMNS)
                .single(call().bind("group_uid", groupUid, UUID_STRING))
                .map(GroupJoin.map())
                .all();
    }

    /**
     * The open requests a station sent to groups hosted elsewhere.
     *
     * @param stationId the station
     * @return its open requests, the newest first
     */
    public List<GroupJoin> findOfStation(int stationId) {
        return query(
                        "SELECT %s FROM federation_group_join WHERE station_id = :station_id ORDER BY created_at DESC, id;",
                        COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(GroupJoin.map())
                .all();
    }

    /**
     * The open requests last asked about before the given moment, or never.
     *
     * @param checkedBefore the moment a request counts as due again
     * @return the due requests, the longest unchecked first
     */
    public List<GroupJoin> findDue(Instant checkedBefore) {
        return query("""
                SELECT %s FROM federation_group_join
                WHERE checked_at IS NULL OR checked_at < :before
                ORDER BY checked_at NULLS FIRST, id;""", COLUMNS)
                .single(call().bind("before", checkedBefore, INSTANT_TIMESTAMP))
                .map(GroupJoin.map())
                .all();
    }

    /**
     * Notes that the host was just asked about a request.
     *
     * @param id the record
     */
    public void markChecked(int id) {
        query("UPDATE federation_group_join SET checked_at = now() WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * Closes a station's request to join a group, once it got in or it is over.
     *
     * @param stationId the station
     * @param groupUid  the group
     */
    public void close(int stationId, UUID groupUid) {
        query("DELETE FROM federation_group_join WHERE station_id = :station_id AND group_uid = :group_uid::UUID;")
                .single(call().bind("station_id", stationId).bind("group_uid", groupUid, UUID_STRING))
                .delete();
    }

    /**
     * Gives up the requests sent before the given moment.
     *
     * @param createdBefore the latest request given up
     * @return how many were given up
     */
    public int closeOpenedBefore(Instant createdBefore) {
        return query("DELETE FROM federation_group_join WHERE created_at < :before;")
                .single(call().bind("before", createdBefore, INSTANT_TIMESTAMP))
                .delete()
                .rows();
    }
}
