/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.entity;

import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * One federation group as its host instance publishes it in discovery, and as other instances store it in
 * their cache.
 *
 * <p>The intended features and the join policy travel as text and not as their types: a card from an instance
 * that knows a feature or a policy this one does not would otherwise make the whole answer of that instance
 * unreadable. A reader keeps the features it knows and takes a policy it does not know as one it cannot ask
 * under.
 *
 * <p>{@code logoUrl} is sent only for a group that has a logo. A reader fetches it only from the instance it
 * fetched the card from.
 *
 * @param groupUid             the group
 * @param name                 its name
 * @param description          its description, empty when none
 * @param logoUrl              where its host instance serves its logo, or {@code null} when it has none
 * @param memberCount          how many stations are members
 * @param intendedCapabilities the names of the features the group is meant for
 * @param joinPolicy           the name of the policy a station becomes a member under
 * @param hostStationName      the name of the station hosting the group
 */
public record DiscoveryGroupCard(
        String groupUid,
        String name,
        String description,
        @Nullable String logoUrl,
        int memberCount,
        List<String> intendedCapabilities,
        String joinPolicy,
        String hostStationName) {

    /**
     * Takes a text another instance left out as empty, and a feature list it left out as no features, so a
     * reader never meets a missing part where the card promises one.
     */
    public DiscoveryGroupCard {
        description = description == null ? "" : description;
        joinPolicy = joinPolicy == null ? "" : joinPolicy;
        hostStationName = hostStationName == null ? "" : hostStationName;
        intendedCapabilities = intendedCapabilities == null
                ? List.of()
                : intendedCapabilities.stream().filter(Objects::nonNull).toList();
    }

    /**
     * Whether the card identifies a group at all: an identifier and a name, which a card from another instance may
     * lack.
     *
     * @return true when it can be stored and shown
     */
    public boolean complete() {
        return groupUid != null && !groupUid.isBlank() && name != null && !name.isBlank();
    }

    /**
     * Reads a stored card.
     *
     * @param json the card as stored
     * @return the card
     */
    public static DiscoveryGroupCard parse(String json) {
        try {
            return Json.LENIENT.readValue(json, DiscoveryGroupCard.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse DiscoveryGroupCard", e);
        }
    }

    /**
     * The card as it is stored.
     *
     * @return the card as JSON
     */
    public String toJsonString() {
        try {
            return Json.MAPPER.writeValueAsString(this);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize DiscoveryGroupCard", e);
        }
    }
}
