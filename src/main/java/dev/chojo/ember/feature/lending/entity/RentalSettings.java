/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.sql.Array;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

/**
 * How a station rents gear out to the public.
 *
 * @param stationId            the station
 * @param enabled              whether the public rental is open
 * @param termsText            the rental terms a guest agrees to
 * @param privacyLink          the privacy notice shown, or {@code null} for the instance's
 * @param noticeDays           how many days before the first day a guest asks at least
 * @param longestDays          how many days one loan of the station lasts at most, for all lending
 * @param horizonMonths        how many months ahead guests may ask
 * @param defaultMaxPerRequest how many of one thing a request asks for at most without a public maximum, and
 *                             the highest count the public is shown
 * @param notifyMemberIds      the members told of new guest requests, empty for the lending managers
 * @param embedOrigins         the sites allowed to show the rental in a frame
 * @param guestRetentionDays   how many days guests are kept after their last loan, {@code null} for the instance's
 * @param depositCapCents      the most deposit one loan to a guest asks, in cents, {@code null} for no cap
 */
public record RentalSettings(
        int stationId,
        boolean enabled,
        String termsText,
        @Nullable String privacyLink,
        int noticeDays,
        int longestDays,
        int horizonMonths,
        int defaultMaxPerRequest,
        List<Integer> notifyMemberIds,
        List<String> embedOrigins,
        @Nullable Integer guestRetentionDays,
        @Nullable Integer depositCapCents) {

    /** How many days a loan of a station may last while it set nothing, for all lending. */
    public static final int DEFAULT_LONGEST_DAYS = 14;

    /**
     * The columns {@link #map()} reads from a row of the rental settings. The longest period is the station's for all
     * lending, kept in the lending settings and read beside them as {@code longest_days}.
     */
    public static final String COLUMNS = "station_id, enabled, terms_text, privacy_link, notice_days, "
            + "horizon_months, default_max_per_request, notify_member_ids, embed_origins, guest_retention_days, "
            + "deposit_cap_cents, "
            + "COALESCE((SELECT s.longest_days FROM lending_settings s "
            + "WHERE s.station_id = lending_rental_settings.station_id), "
            + DEFAULT_LONGEST_DAYS + ") AS longest_days";

    /** What a station without settings rents out: nothing, with the defaults ready to be opened. */
    public static RentalSettings defaults(int stationId) {
        return new RentalSettings(
                stationId, false, "", null, 2, DEFAULT_LONGEST_DAYS, 12, 10, List.of(), List.of(), null, null);
    }

    /**
     * These settings with another longest period, the station's for all lending.
     *
     * @param days the days
     * @return the settings
     */
    public RentalSettings withLongestDays(int days) {
        return new RentalSettings(
                stationId,
                enabled,
                termsText,
                privacyLink,
                noticeDays,
                days,
                horizonMonths,
                defaultMaxPerRequest,
                notifyMemberIds,
                embedOrigins,
                guestRetentionDays,
                depositCapCents);
    }

    /**
     * These settings with the rental opened or closed.
     *
     * @param open whether it is open
     * @return the settings
     */
    public RentalSettings withEnabled(boolean open) {
        return new RentalSettings(
                stationId,
                open,
                termsText,
                privacyLink,
                noticeDays,
                longestDays,
                horizonMonths,
                defaultMaxPerRequest,
                notifyMemberIds,
                embedOrigins,
                guestRetentionDays,
                depositCapCents);
    }

    /** Reads one row. */
    public static RowMapping<RentalSettings> map() {
        return row -> new RentalSettings(
                row.getInt("station_id"),
                row.getBoolean("enabled"),
                row.getString("terms_text"),
                row.getString("privacy_link"),
                row.getInt("notice_days"),
                row.getInt("longest_days"),
                row.getInt("horizon_months"),
                row.getInt("default_max_per_request"),
                integers(row.getArray("notify_member_ids")),
                texts(row.getArray("embed_origins")),
                row.getObject("guest_retention_days", Integer.class),
                row.getObject("deposit_cap_cents", Integer.class));
    }

    private static List<Integer> integers(Array array) throws SQLException {
        return List.copyOf(Arrays.asList((Integer[]) array.getArray()));
    }

    private static List<String> texts(Array array) throws SQLException {
        return List.copyOf(Arrays.asList((String[]) array.getArray()));
    }
}
