/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * Whether a station has its guests sign a rental agreement.
 *
 * @param stationId           the station that lends
 * @param templateId          the rental agreement template every guest loan's agreement is drawn from when the loan
 *                            is approved, or null for none
 * @param signedBeforeHandout whether a guest loan is handed out only once its agreement is signed; without a template
 *                            it has no effect
 */
public record AgreementSettings(int stationId, @Nullable Integer templateId, boolean signedBeforeHandout) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "station_id, template_id, signed_before_handout";

    /** What a station that set nothing up has: no agreement, signed before handout once a template is chosen. */
    public static AgreementSettings defaults(int stationId) {
        return new AgreementSettings(stationId, null, true);
    }

    /** @return whether a guest loan waits for its signed agreement before it is handed out */
    public boolean requiresSignature() {
        return templateId != null && signedBeforeHandout;
    }

    /** Reads one row. */
    public static RowMapping<AgreementSettings> map() {
        return row -> new AgreementSettings(
                row.getInt("station_id"),
                row.getObject("template_id", Integer.class),
                row.getBoolean("signed_before_handout"));
    }
}
