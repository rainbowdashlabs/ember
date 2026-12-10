/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A guest's rental request waiting for the guest to confirm their mail address. It becomes the guest and a
 * requested loan once confirmed.
 *
 * @param id                 the row
 * @param stationId          the station asked
 * @param name               the guest's name
 * @param mail               the guest's mail address
 * @param phone              a phone number, or {@code null}
 * @param answers            the answers to the station's questions, as a JSON list
 * @param lines              what is asked for with the prices copied, as JSON
 * @param dateFrom           the first day
 * @param dateTo             the last day
 * @param occasion           what the gear is for
 * @param estimateCents      the price expected, or {@code null}
 * @param consentAt          when the guest agreed to the terms and the privacy notice
 * @param consentTermsHash   the SHA-256 of the terms agreed to, or {@code null} where the station has none
 * @param consentPrivacyLink the privacy notice shown, or {@code null} for the instance's
 * @param submitterHash      the hashed network address the request came from, or {@code null}
 * @param createdAt          when the request was sent
 * @param billingAddress     the address the invoice goes to, asked while the station invoices its loans, or
 *                           {@code null}
 */
public record PendingRental(
        int id,
        int stationId,
        String name,
        String mail,
        @Nullable String phone,
        String answers,
        String lines,
        LocalDate dateFrom,
        LocalDate dateTo,
        String occasion,
        @Nullable Integer estimateCents,
        Instant consentAt,
        @Nullable String consentTermsHash,
        @Nullable String consentPrivacyLink,
        @Nullable String submitterHash,
        Instant createdAt,
        @Nullable String billingAddress) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS =
            "id, station_id, name, mail, phone, answers::TEXT AS answers, lines::TEXT AS lines, date_from, date_to,"
                    + " occasion, estimate_cents, consent_at, consent_terms_hash, consent_privacy_link, submitter_hash,"
                    + " created_at, billing_address";

    /** Reads one row. */
    public static RowMapping<PendingRental> map() {
        return row -> new PendingRental(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getString("name"),
                row.getString("mail"),
                row.getString("phone"),
                row.getString("answers"),
                row.getString("lines"),
                row.getObject("date_from", LocalDate.class),
                row.getObject("date_to", LocalDate.class),
                row.getString("occasion"),
                row.getObject("estimate_cents", Integer.class),
                row.get("consent_at", INSTANT_TIMESTAMP),
                row.getString("consent_terms_hash"),
                row.getString("consent_privacy_link"),
                row.getString("submitter_hash"),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.getString("billing_address"));
    }
}
