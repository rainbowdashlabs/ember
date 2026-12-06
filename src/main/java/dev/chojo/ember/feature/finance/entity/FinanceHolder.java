/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A legal party money of a station belongs to, and in whose name its receipts and invoices are issued.
 *
 * @param exemptionNoticeDate the date of the latest tax exemption notice; donation receipts need one
 * @param vatNote             what an invoice prints instead of a VAT rate, for a holder not subject to VAT
 * @param receiptTemplateId   the collective receipt template members draw their own donation receipts from, or null
 */
public record FinanceHolder(
        int id,
        int stationId,
        String name,
        String address,
        @Nullable String taxNumber,
        @Nullable String taxOffice,
        @Nullable LocalDate exemptionNoticeDate,
        @Nullable String exemptPurposes,
        @Nullable String signatory,
        @Nullable String vatNote,
        @Nullable Integer receiptTemplateId,
        Instant createdAt) {

    /** Reads a holder row. */
    public static RowMapping<FinanceHolder> map() {
        return row -> new FinanceHolder(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getString("name"),
                row.getString("address"),
                row.getString("tax_number"),
                row.getString("tax_office"),
                row.getObject("exemption_notice_date", LocalDate.class),
                row.getString("exempt_purposes"),
                row.getString("signatory"),
                row.getString("vat_note"),
                row.getObject("receipt_template_id", Integer.class),
                row.get("created_at", INSTANT_TIMESTAMP));
    }

    /**
     * Whether the holder may issue donation receipts.
     *
     * @return true when an exemption notice is on record
     */
    public boolean mayIssueDonationReceipts() {
        return exemptionNoticeDate != null;
    }
}
