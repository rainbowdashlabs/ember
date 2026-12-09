/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A federation group at one roster version, as the host hands it to every member instance. Addresses are
 * absolute, so each instance can tell its own stations from the others.
 *
 * @param groupUid             the group
 * @param name                 its name
 * @param description          its description
 * @param hostStationUid       the host station
 * @param hostBaseUrl          where the host instance is reached
 * @param hostPublicKey        the host station's key, which seals every roster
 * @param rosterVersion        the version
 * @param joinPolicy           who may become a member
 * @param discoveryVisibility  who sees the group in discovery
 * @param intendedCapabilities the features the group is meant for
 * @param ended                whether the group is gone with this version
 * @param members              every member station
 * @param exclusions           every "not paired" mark
 * @param issuedAt             when the host sealed it
 */
public record RosterDocument(
        UUID groupUid,
        String name,
        String description,
        UUID hostStationUid,
        String hostBaseUrl,
        String hostPublicKey,
        long rosterVersion,
        GroupJoinPolicy joinPolicy,
        DiscoveryVisibility discoveryVisibility,
        Set<CapabilityType> intendedCapabilities,
        boolean ended,
        List<Member> members,
        List<Exclusion> exclusions,
        Instant issuedAt) {

    /**
     * A member station as the roster carries it.
     *
     * @param stationUid          the station
     * @param baseUrl             where its instance is reached
     * @param stationName         its name
     * @param stationPublicKey    its federation key
     * @param role                what it may do in the group
     * @param joinedAt            when it joined
     * @param membershipSignature its own signature over the group uid, its uid and its key
     */
    public record Member(
            UUID stationUid,
            String baseUrl,
            String stationName,
            String stationPublicKey,
            GroupRole role,
            Instant joinedAt,
            String membershipSignature) {}

    /**
     * A "not paired" mark as the roster carries it.
     *
     * @param stationUid         the member that set it
     * @param excludedStationUid the member it names
     */
    public record Exclusion(UUID stationUid, UUID excludedStationUid) {}
}
