/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A station's request to join a federation group hosted by another instance, kept here until the station got in
 * or the request ran out.
 *
 * @param id          the record
 * @param stationId   the asking station here
 * @param groupUid    the group
 * @param hostBaseUrl where the host is reached
 * @param createdAt   when the station asked
 * @param checkedAt   when this instance last asked the host about it, or {@code null}
 */
public record GroupJoin(
        int id,
        int stationId,
        UUID groupUid,
        String hostBaseUrl,
        Instant createdAt,
        @Nullable Instant checkedAt) {

    /** How long a request is followed up before it is given up, the time a host lets it wait. */
    public static final Duration FOLLOWED_FOR = GroupJoinRequest.MAX_WAIT;

    public static RowMapping<GroupJoin> map() {
        return row -> new GroupJoin(
                row.getInt("id"),
                row.getInt("station_id"),
                row.get("group_uid", UUID_STRING),
                row.getString("host_base_url"),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("checked_at", INSTANT_TIMESTAMP));
    }
}
