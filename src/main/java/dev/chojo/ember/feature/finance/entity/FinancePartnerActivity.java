/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A change the people of a partner station made on a shared account.
 *
 * @param accountId   the shared account changed, or null for a change to a budget
 * @param partnerName the partner station's name when the change was made
 * @param actorName   the person who made it, as the partner reported them
 * @param subject     what it was done to as it read then, such as a booking number
 */
public record FinancePartnerActivity(
        int id,
        int stationId,
        @Nullable Integer accountId,
        UUID partnerStationUid,
        String partnerName,
        String actorName,
        FinancePartnerAction action,
        String subject,
        Instant happenedAt) {

    /** Reads an activity row. */
    public static RowMapping<FinancePartnerActivity> map() {
        return row -> new FinancePartnerActivity(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("account_id", Integer.class),
                row.get("partner_station_uid", UUID_STRING),
                row.getString("partner_name"),
                row.getString("actor_name"),
                row.getEnum("action", FinancePartnerAction.class),
                row.getString("subject"),
                row.get("happened_at", INSTANT_TIMESTAMP));
    }
}
