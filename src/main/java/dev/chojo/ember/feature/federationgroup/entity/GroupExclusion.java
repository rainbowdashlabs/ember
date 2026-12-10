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
 * A member station's mark that it does not want a group pair with another member. It keeps the pair from
 * being made in both directions.
 *
 * @param groupId            the group on this instance
 * @param stationUid         the member that set the mark
 * @param excludedStationUid the member it does not want to be paired with
 * @param createdAt          when the mark was set
 */
public record GroupExclusion(int groupId, UUID stationUid, UUID excludedStationUid, Instant createdAt) {

    public static RowMapping<GroupExclusion> map() {
        return row -> new GroupExclusion(
                row.getInt("group_id"),
                row.get("station_uid", UUID_STRING),
                row.get("excluded_station_uid", UUID_STRING),
                row.get("created_at", INSTANT_TIMESTAMP));
    }

    /**
     * Whether the mark stands between the two stations, whichever of them set it.
     *
     * @param one   a station
     * @param other another station
     * @return true when the mark is between these two
     */
    public boolean separates(UUID one, UUID other) {
        return (stationUid.equals(one) && excludedStationUid.equals(other))
                || (stationUid.equals(other) && excludedStationUid.equals(one));
    }
}
