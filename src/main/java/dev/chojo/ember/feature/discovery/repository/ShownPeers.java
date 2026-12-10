/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.repository;

import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.discovery.entity.BlocklistKind;
import dev.chojo.ember.feature.discovery.entity.DiscoveryPeer;

/**
 * The peers whose published cards this instance shows: reachable, not blocked, not distrusted by their
 * reputation, on the blocklist neither by key nor by address, and not this instance itself under its own key or
 * address.
 *
 * <p>The condition reads the peer as {@code p} and is bound by {@link #bind(Call, String, String)}.
 */
final class ShownPeers {
    static final String CONDITION = """
            p.reachable = TRUE
              AND p.blocked = FALSE
              AND p.reputation > :distrusted
              AND p.public_key <> :own_key
              AND p.base_url <> :own_base_url
              AND NOT EXISTS (
                  SELECT 1
                  FROM discovery_blocklist b
                  WHERE (b.kind = :key_kind AND b.value = p.public_key)
                     OR (b.kind = :url_kind AND b.value = p.base_url))""";

    private ShownPeers() {}

    /**
     * Binds what {@link #CONDITION} asks for.
     *
     * @param call         the call to bind on
     * @param ownPublicKey this instance's public key
     * @param ownBaseUrl   the address this instance publishes as its own
     * @return the call
     */
    static Call bind(Call call, String ownPublicKey, String ownBaseUrl) {
        return call.bind("distrusted", DiscoveryPeer.DISTRUSTED_REPUTATION)
                .bind("own_key", ownPublicKey)
                .bind("own_base_url", ownBaseUrl)
                .bind("key_kind", BlocklistKind.PUBLIC_KEY.name())
                .bind("url_kind", BlocklistKind.BASE_URL.name());
    }
}
