/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.protocol;

import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.DiscoveryStationCard;

import java.util.List;

/**
 * Body of {@code GET /api/v1/public/discovery/stations}. Wraps the originating instance's
 * identity together with the list of {@code PUBLIC}-scoped station cards and the cards of the
 * {@code PUBLIC} federation groups it hosts.
 *
 * <p>The groups came later than the stations. Every instance reads this answer leniently, so an older
 * one passes over them, and an answer from an older one carries none, which reads the same as an instance
 * that hosts no public group.
 *
 * @param instance the instance that answers
 * @param stations its public stations
 * @param groups   the public federation groups it hosts
 */
public record DiscoveryStationsResponse(
        DiscoveryIdentity instance, List<DiscoveryStationCard> stations, List<DiscoveryGroupCard> groups) {

    /**
     * Takes a list another instance left out as an empty one.
     */
    public DiscoveryStationsResponse {
        stations = stations == null ? List.of() : stations;
        groups = groups == null ? List.of() : groups;
    }

    /**
     * An answer without groups, as an instance sends it that predates them.
     *
     * @param instance the instance that answers
     * @param stations its public stations
     */
    public DiscoveryStationsResponse(DiscoveryIdentity instance, List<DiscoveryStationCard> stations) {
        this(instance, stations, List.of());
    }
}
