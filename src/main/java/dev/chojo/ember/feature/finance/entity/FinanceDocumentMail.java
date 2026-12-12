/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A time an outgoing finance document was mailed.
 *
 * @param sentTo the e-mail address it went to
 * @param sentBy the member who sent it, null when unknown
 * @param sentAt when it was handed to the station's outgoing mail
 */
public record FinanceDocumentMail(String sentTo, @Nullable Integer sentBy, Instant sentAt) {

    /** Reads a mail row. */
    public static RowMapping<FinanceDocumentMail> map() {
        return row -> new FinanceDocumentMail(
                row.getString("sent_to"),
                row.getObject("sent_by", Integer.class),
                row.get("sent_at", INSTANT_TIMESTAMP));
    }
}
