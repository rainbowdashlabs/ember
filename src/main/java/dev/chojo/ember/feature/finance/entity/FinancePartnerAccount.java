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
 * An account a partner station shares with this one, as last seen.
 *
 * @param partnerId this station's partner row of the station keeping the account
 * @param remoteUid the public identity of the account at the keeping station
 * @param name      the account's name as the keeping station last named it
 * @param level     how far the keeping station lets this station in
 * @param seenAt    when the keeping station last listed it as shared
 * @param iban       the account's IBAN as last listed, or null
 * @param bic        its BIC as last listed, or null
 * @param holderName who the money on it belongs to, as last listed, the payee of a payment code
 */
public record FinancePartnerAccount(
        int id,
        int stationId,
        int partnerId,
        UUID remoteUid,
        String name,
        FinanceShareLevel level,
        Instant seenAt,
        @Nullable String iban,
        @Nullable String bic,
        String holderName) {

    /** Reads a shared account row. */
    public static RowMapping<FinancePartnerAccount> map() {
        return row -> new FinancePartnerAccount(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("partner_id"),
                row.get("remote_uid", UUID_STRING),
                row.getString("name"),
                row.getEnum("level", FinanceShareLevel.class),
                row.get("seen_at", INSTANT_TIMESTAMP),
                row.getString("iban"),
                row.getString("bic"),
                row.getString("holder_name"));
    }
}
