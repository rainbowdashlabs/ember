/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * An invite code to a federation group this instance hosts. It carries the managers' consent and admits one
 * station.
 *
 * @param id        the invite
 * @param groupId   the group it admits to
 * @param tokenHash the SHA-256 of its token
 * @param createdBy the manager station that issued it
 * @param createdAt when it was issued
 * @param expiresAt after this it admits nobody
 * @param usedAt    when a station joined with it, or {@code null}
 * @param usedBy    the station that joined with it, or {@code null}
 */
public record GroupInvite(
        int id,
        int groupId,
        String tokenHash,
        UUID createdBy,
        Instant createdAt,
        Instant expiresAt,
        @Nullable Instant usedAt,
        @Nullable UUID usedBy) {

    /** How long an invite admits a station. */
    public static final Duration LIFETIME = Duration.ofDays(14);

    public static RowMapping<GroupInvite> map() {
        return row -> new GroupInvite(
                row.getInt("id"),
                row.getInt("group_id"),
                row.getString("token_hash"),
                row.get("created_by", UUID_STRING),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("expires_at", INSTANT_TIMESTAMP),
                row.get("used_at", INSTANT_TIMESTAMP),
                row.get("used_by", UUID_STRING));
    }

    /**
     * Whether the invite still admits a station.
     *
     * @param now the moment asked about
     * @return true while unused and not expired
     */
    public boolean open(Instant now) {
        return usedAt == null && expiresAt.isAfter(now);
    }
}
