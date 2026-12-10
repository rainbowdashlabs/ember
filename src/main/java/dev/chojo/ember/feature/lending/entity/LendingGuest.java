/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Somebody outside the station who borrows from it as a guest. Never a member.
 *
 * @param id              the guest
 * @param stationId       the station they borrow from
 * @param name            the name they gave
 * @param mail            the address they are written to
 * @param phone           a phone number, or {@code null}
 * @param mailConfirmedAt when the address was confirmed, or {@code null} before
 * @param answers         the answers to the station's questions for guests, as JSON
 * @param createdAt       when they first borrowed or asked
 * @param lastUsedAt      when they last borrowed or asked
 */
public record LendingGuest(
        int id,
        int stationId,
        String name,
        String mail,
        @Nullable String phone,
        @Nullable Instant mailConfirmedAt,
        String answers,
        Instant createdAt,
        Instant lastUsedAt) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS =
            "id, station_id, name, mail, phone, mail_confirmed_at, answers::TEXT AS answers, created_at, last_used_at";

    /** Reads one row. */
    public static RowMapping<LendingGuest> map() {
        return row -> new LendingGuest(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getString("name"),
                row.getString("mail"),
                row.getString("phone"),
                row.get("mail_confirmed_at", INSTANT_TIMESTAMP),
                row.getString("answers"),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("last_used_at", INSTANT_TIMESTAMP));
    }
}
