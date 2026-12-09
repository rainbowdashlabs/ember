/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * A group this instance hosts as discovery lists it, with what its card shows beyond the group itself.
 *
 * @param group           the group
 * @param hostStationId   the station hosting it, on this instance
 * @param hostStationName the name of the station hosting it
 * @param memberCount     how many stations are members
 */
public record ListedGroup(FederationGroup group, int hostStationId, String hostStationName, int memberCount) {

    public static RowMapping<ListedGroup> map() {
        var groups = FederationGroup.map();
        return row -> new ListedGroup(
                groups.map(row),
                row.getInt("host_station_id"),
                row.getString("host_station_name"),
                row.getInt("member_count"));
    }
}
