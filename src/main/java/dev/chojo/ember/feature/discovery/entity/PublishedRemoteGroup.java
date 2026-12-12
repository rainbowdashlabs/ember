/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

/**
 * A federation group card another instance publishes, together with the address that instance is known by
 * here.
 *
 * <p>The address comes from the peer record and not from the card, so asking to join always goes to the
 * instance the card was fetched from, whatever the card itself claims.
 *
 * @param instancePublicKey the discovery key of the instance hosting the group
 * @param instanceBaseUrl   the address that instance is known by here
 * @param card              what it publishes about the group
 * @param logoStored        whether this instance keeps a copy of the group's logo
 */
public record PublishedRemoteGroup(
        String instancePublicKey, String instanceBaseUrl, DiscoveryGroupCard card, boolean logoStored) {

    public static RowMapping<PublishedRemoteGroup> map() {
        return row -> new PublishedRemoteGroup(
                row.getString("instance_public_key"),
                row.getString("base_url"),
                DiscoveryGroupCard.parse(row.getString("payload")),
                row.getBoolean("logo_stored"));
    }
}
