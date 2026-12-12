/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.repository;

import dev.chojo.ember.feature.discovery.entity.PictureTags;
import dev.chojo.ember.feature.discovery.entity.RemoteLogoCheck;

import java.time.Instant;
import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * What a cache of cards from other instances records of the logo copies kept here: when each card's logo was
 * last asked for, whether a copy is kept, and what the other instance sent with it.
 *
 * <p>The station cards and the group cards are cached in tables of the same shape, each card named by an
 * identifier column next to the peer's key and carrying the logo address in its payload as {@code logoUrl}.
 *
 * @param table     the cache table
 * @param uidColumn the column naming the card's station or group
 */
public record RemoteLogoLedger(String table, String uidColumn) {

    /**
     * The cards of a peer whose logo is due to be asked for: never asked for yet, or last asked for at
     * or before {@code checkedBefore}.
     *
     * @param instancePublicKey the peer
     * @param checkedBefore     the latest last check that counts as due
     * @return the due cards, with what is known of the copy kept here
     */
    public List<RemoteLogoCheck> findLogosDue(String instancePublicKey, Instant checkedBefore) {
        return query("""
                SELECT %s AS uid, payload ->> 'logoUrl' AS logo_url, logo_stored, logo_etag, logo_last_modified
                FROM %s
                WHERE instance_public_key = :instance_public_key
                  AND (logo_checked_at IS NULL OR logo_checked_at <= :checked_before);""", uidColumn, table)
                .single(call().bind("instance_public_key", instancePublicKey)
                        .bind("checked_before", checkedBefore, INSTANT_TIMESTAMP))
                .map(RemoteLogoCheck.map())
                .all();
    }

    /**
     * Writes down that a card's logo was asked for, and what is kept of it now.
     *
     * @param instancePublicKey the peer
     * @param uid               the card's station or group
     * @param checkedAt         when it was asked for
     * @param stored            whether a copy of the logo is kept here
     * @param tags              what the other instance sent with that copy
     */
    public void recordLogoCheck(
            String instancePublicKey, String uid, Instant checkedAt, boolean stored, PictureTags tags) {
        query("""
                UPDATE %s
                SET logo_checked_at    = :checked_at,
                    logo_stored        = :stored,
                    logo_etag          = :etag,
                    logo_last_modified = :last_modified
                WHERE instance_public_key = :instance_public_key
                  AND %s = :uid;""", table, uidColumn)
                .single(call().bind("instance_public_key", instancePublicKey)
                        .bind("uid", uid)
                        .bind("checked_at", checkedAt, INSTANT_TIMESTAMP)
                        .bind("stored", stored)
                        .bind("etag", tags.etag())
                        .bind("last_modified", tags.lastModified()))
                .update();
    }

    /**
     * Writes down that a card's logo was asked for and the copy kept here, if any, stays as it is.
     *
     * @param instancePublicKey the peer
     * @param uid               the card's station or group
     * @param checkedAt         when it was asked for
     */
    public void touchLogoCheck(String instancePublicKey, String uid, Instant checkedAt) {
        query("""
                UPDATE %s
                SET logo_checked_at = :checked_at
                WHERE instance_public_key = :instance_public_key
                  AND %s = :uid;""", table, uidColumn)
                .single(call().bind("instance_public_key", instancePublicKey)
                        .bind("uid", uid)
                        .bind("checked_at", checkedAt, INSTANT_TIMESTAMP))
                .update();
    }

    /**
     * The peers whose card for the given station or group shows a copy of its logo is kept here.
     *
     * @param uid the station or group as the peers sent it
     * @return the peers' public keys
     */
    public List<String> findLogoHolders(String uid) {
        return query("""
                SELECT instance_public_key
                FROM %s
                WHERE %s = :uid AND logo_stored = TRUE;""", table, uidColumn)
                .single(call().bind("uid", uid))
                .map(row -> row.getString("instance_public_key"))
                .all();
    }

    /**
     * Forgets the copy of one card's logo, so it is asked for afresh on the next refresh.
     *
     * @param instancePublicKey the peer
     * @param uid               the card's station or group
     */
    public void forgetLogo(String instancePublicKey, String uid) {
        query("""
                UPDATE %s
                SET logo_checked_at    = NULL,
                    logo_stored        = FALSE,
                    logo_etag          = NULL,
                    logo_last_modified = NULL
                WHERE instance_public_key = :instance_public_key
                  AND %s = :uid;""", table, uidColumn)
                .single(call().bind("instance_public_key", instancePublicKey).bind("uid", uid))
                .update();
    }

    /**
     * Forgets every logo copy of a peer's cards, so they are asked for afresh once the peer is shown again.
     *
     * @param instancePublicKey the peer
     */
    public void forgetLogos(String instancePublicKey) {
        query("""
                UPDATE %s
                SET logo_checked_at    = NULL,
                    logo_stored        = FALSE,
                    logo_etag          = NULL,
                    logo_last_modified = NULL
                WHERE instance_public_key = :instance_public_key;""", table)
                .single(call().bind("instance_public_key", instancePublicKey))
                .update();
    }
}
