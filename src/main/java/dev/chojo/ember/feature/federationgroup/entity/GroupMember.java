/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A member station of a federation group, as the roster carries it.
 *
 * @param groupId             the group on this instance
 * @param stationUid          the member station
 * @param remoteHost          where its instance is reached, or {@code null} when it lives here
 * @param stationName         its name as it last sent it
 * @param stationPublicKey    its federation key, which group pairs with it are made with
 * @param role                what it may do in the group
 * @param joinedAt            when it joined
 * @param membershipSignature its own signature over the group uid, its uid and its key
 * @param lastSeenAt          on the host, when its instance last fetched the roster or called about the group
 */
public record GroupMember(
        int groupId,
        UUID stationUid,
        @Nullable String remoteHost,
        String stationName,
        String stationPublicKey,
        GroupRole role,
        Instant joinedAt,
        String membershipSignature,
        Instant lastSeenAt) {

    public static RowMapping<GroupMember> map() {
        return row -> new GroupMember(
                row.getInt("group_id"),
                row.get("station_uid", UUID_STRING),
                row.getString("remote_host"),
                row.getString("station_name"),
                row.getString("station_public_key"),
                row.getEnum("role", GroupRole.class),
                row.get("joined_at", INSTANT_TIMESTAMP),
                row.getString("membership_signature"),
                row.get("last_seen_at", INSTANT_TIMESTAMP));
    }

    /**
     * Whether the member station lives on this instance.
     *
     * @return true when it has no remote host
     */
    public boolean local() {
        return remoteHost == null;
    }

    /**
     * Whether the member station manages the group.
     *
     * @return true for a manager
     */
    public boolean manager() {
        return role == GroupRole.MANAGER;
    }
}
