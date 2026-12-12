/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

import de.chojo.sadu.queries.converter.StandardValueConverter;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The federation groups a reading station accepts in the {@code viaGroups} a partner sends.
 *
 * <p>A partner decides what it sends, so it could mark an item with any group, one the reader is in with
 * somebody else or one the two are not paired across. The reader keeps only the groups that hold its own pair
 * with that partner, the same pair links the serving side reads the reach from. Read once per partner fetch.
 *
 * @param holding the uids of the groups holding the reader's pair with the partner
 */
public record ReceivedGroups(Set<UUID> holding) {

    public ReceivedGroups {
        holding = Set.copyOf(holding);
    }

    /**
     * The groups that hold one of the reading station's pairs.
     *
     * @param partnerId the reading station's row of the partner
     * @return the groups to accept from that partner
     */
    public static ReceivedGroups of(int partnerId) {
        return new ReceivedGroups(Set.copyOf(query("""
                        SELECT fg.uid
                        FROM federation_partner_group fpg
                            JOIN federation_group fg ON fg.id = fpg.group_id
                        WHERE fpg.partner_id = :partner_id;""")
                .single(call().bind("partner_id", partnerId))
                .map(row -> row.get("uid", StandardValueConverter.UUID_STRING))
                .all()));
    }

    /**
     * The groups of a received item this station accepts, in the order received.
     *
     * @param received the uids the partner sent, {@code null} from a partner that sends none
     * @return the uids that hold this station's pair with the partner, each once
     */
    public List<UUID> keep(@Nullable List<UUID> received) {
        if (received == null || received.isEmpty() || holding.isEmpty()) return List.of();
        return received.stream().filter(holding::contains).distinct().toList();
    }
}
