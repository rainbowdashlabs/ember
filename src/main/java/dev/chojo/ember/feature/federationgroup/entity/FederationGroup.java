/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import org.jspecify.annotations.Nullable;

import java.sql.Array;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A federation group: stations that are federated with each other because they are members of it.
 *
 * <p>The group lives on the instance of its host station. Every instance with a member station keeps a copy,
 * which is the last roster it received from the host.
 *
 * @param id                   the group on this instance
 * @param uid                  the group on every instance
 * @param name                 its name
 * @param description          its description, empty when none
 * @param logoKey              the storage key of its logo in the host station's storage, or {@code null}
 * @param hostStationUid       the manager station whose instance hosts the group
 * @param hostRemoteHost       where the host instance is reached, or {@code null} when it is this one
 * @param hostPublicKey        the host station's key, which signs every roster
 * @param rosterVersion        raised by the host on every change
 * @param joinPolicy           who may become a member
 * @param discoveryVisibility  who sees the group in discovery
 * @param intendedCapabilities the features the group is meant for, which new group pairs start with
 * @param rosterFetchedAt      when this instance last received the roster, or {@code null} on the host
 * @param createdAt            when the group was created
 */
public record FederationGroup(
        int id,
        UUID uid,
        String name,
        String description,
        @Nullable String logoKey,
        UUID hostStationUid,
        @Nullable String hostRemoteHost,
        String hostPublicKey,
        long rosterVersion,
        GroupJoinPolicy joinPolicy,
        DiscoveryVisibility discoveryVisibility,
        Set<CapabilityType> intendedCapabilities,
        @Nullable Instant rosterFetchedAt,
        Instant createdAt) {

    public FederationGroup {
        intendedCapabilities = Set.copyOf(intendedCapabilities);
    }

    public static RowMapping<FederationGroup> map() {
        return row -> new FederationGroup(
                row.getInt("id"),
                row.get("uid", UUID_STRING),
                row.getString("name"),
                row.getString("description"),
                row.getString("logo_key"),
                row.get("host_station_uid", UUID_STRING),
                row.getString("host_remote_host"),
                row.getString("host_public_key"),
                row.getLong("roster_version"),
                row.getEnum("join_policy", GroupJoinPolicy.class),
                row.getEnum("discovery_visibility", DiscoveryVisibility.class),
                capabilities(row.getArray("intended_capabilities")),
                row.get("roster_fetched_at", INSTANT_TIMESTAMP),
                row.get("created_at", INSTANT_TIMESTAMP));
    }

    private static Set<CapabilityType> capabilities(Array array) throws SQLException {
        return Set.copyOf(Arrays.stream((String[]) array.getArray())
                .map(CapabilityType::valueOf)
                .toList());
    }

    /**
     * Whether this instance hosts the group and keeps its authoritative copy.
     *
     * @return true when the host station lives here
     */
    public boolean hostedHere() {
        return hostRemoteHost == null;
    }
}
