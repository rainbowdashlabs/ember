/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A station removed from a federation group this instance hosts, which may not come back until a manager
 * lifts the ban.
 *
 * @param groupId     the group
 * @param stationUid  the removed station
 * @param stationName its name when it was removed
 * @param bannedBy    the manager station that removed it
 * @param createdAt   when it was removed
 */
public record GroupBan(int groupId, UUID stationUid, String stationName, UUID bannedBy, Instant createdAt) {

    public static RowMapping<GroupBan> map() {
        return row -> new GroupBan(
                row.getInt("group_id"),
                row.get("station_uid", UUID_STRING),
                row.getString("station_name"),
                row.get("banned_by", UUID_STRING),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
