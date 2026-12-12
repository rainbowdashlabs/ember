/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.PublishedRemoteGroup;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The federation group cards other instances publish, cached here per instance and group.
 */
@Singleton
public class DiscoveryGroupCacheRepository {
    private static final RemoteLogoLedger LOGOS = new RemoteLogoLedger("discovery_group_cache", "group_uid");

    /**
     * The cards of peers whose cards are shown, leaving out cards naming a group this instance hosts itself.
     */
    private static final String PUBLISHED_ELSEWHERE = """
            FROM discovery_group_cache c
            JOIN discovery_peer p ON p.public_key = c.instance_public_key
            WHERE %s
              AND NOT EXISTS (
                  SELECT 1
                  FROM federation_group g
                  WHERE g.uid::TEXT = c.group_uid
                    AND g.host_remote_host IS NULL)""".formatted(ShownPeers.CONDITION);

    /**
     * What this cache records of the logo copies kept here.
     *
     * @return the ledger over the group cards
     */
    public RemoteLogoLedger logos() {
        return LOGOS;
    }

    /**
     * Inserts or refreshes a cached group card for a peer. The copy of its logo stays as it was.
     *
     * @param instancePublicKey the peer
     * @param groupUid          the group, as the identifier the card is filed under
     * @param card              the card
     * @param fetchedAt         when the card was fetched
     */
    public void upsert(String instancePublicKey, UUID groupUid, DiscoveryGroupCard card, Instant fetchedAt) {
        query("""
                INSERT INTO discovery_group_cache (instance_public_key, group_uid, payload, fetched_at)
                VALUES (:instance_public_key, :group_uid, :payload::JSONB, :fetched_at)
                ON CONFLICT (instance_public_key, group_uid) DO UPDATE
                SET payload    = excluded.payload,
                    fetched_at = excluded.fetched_at;""")
                .single(call().bind("instance_public_key", instancePublicKey)
                        .bind("group_uid", groupUid.toString())
                        .bind("payload", card.toJsonString())
                        .bind("fetched_at", fetchedAt, INSTANT_TIMESTAMP))
                .insert();
    }

    /**
     * Removes the cached cards of a peer that are no longer in its latest answer.
     *
     * @param instancePublicKey the peer
     * @param presentGroupUids  the groups its latest answer carries
     * @return the identifiers of the groups removed
     */
    public List<String> deleteMissing(String instancePublicKey, List<String> presentGroupUids) {
        return query("""
                DELETE FROM discovery_group_cache
                WHERE instance_public_key = :instance_public_key
                  AND group_uid <> ALL(:present)
                RETURNING group_uid;""")
                .single(call().bind("instance_public_key", instancePublicKey)
                        .bind("present", presentGroupUids, PostgreSqlTypes.VARCHAR))
                .map(row -> row.getString("group_uid"))
                .all();
    }

    /**
     * The group cards other instances publish, as this instance's discovery page lists them.
     *
     * <p>Left out are cards of peers that are unreachable, blocked, distrusted by their reputation or on the
     * blocklist by key or by address, cards this instance appears to have published itself, and cards naming
     * a group this instance hosts, which the page already lists as a local one.
     *
     * @param ownPublicKey this instance's public key
     * @param ownBaseUrl   the address this instance publishes as its own
     * @return the cards by group name, then by instance address
     */
    public List<PublishedRemoteGroup> findPublishedElsewhere(String ownPublicKey, String ownBaseUrl) {
        return query("""
                SELECT c.instance_public_key, p.base_url, c.payload, c.logo_stored
                %s
                ORDER BY LOWER(c.payload ->> 'name'), p.base_url, c.group_uid;""", PUBLISHED_ELSEWHERE)
                .single(ShownPeers.bind(call(), ownPublicKey, ownBaseUrl))
                .map(PublishedRemoteGroup.map())
                .all();
    }

    /**
     * The cards other instances publish for one group, under the same conditions as
     * {@link #findPublishedElsewhere(String, String)}: usually one, more where several instances claim the
     * same identifier.
     *
     * @param ownPublicKey this instance's public key
     * @param ownBaseUrl   the address this instance publishes as its own
     * @param groupUid     the group
     * @return its cards, by instance address
     */
    public List<PublishedRemoteGroup> findPublishedElsewhere(String ownPublicKey, String ownBaseUrl, UUID groupUid) {
        return query("""
                SELECT c.instance_public_key, p.base_url, c.payload, c.logo_stored
                %s
                  AND c.group_uid = :group_uid
                ORDER BY p.base_url;""", PUBLISHED_ELSEWHERE)
                .single(ShownPeers.bind(call(), ownPublicKey, ownBaseUrl).bind("group_uid", groupUid.toString()))
                .map(PublishedRemoteGroup.map())
                .all();
    }
}
