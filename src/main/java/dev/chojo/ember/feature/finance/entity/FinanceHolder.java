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
 * @param exemptionNoticeDate the date of the latest tax exemption notice; donation receipts need one that is at most
 *                            five years old on the day they are issued
 * @param exemptionPeriodFrom the first year of the assessment period the notice covers, or null with the last
 * @param exemptionPeriodTo   the last year of that period, or null with the first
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
        @Nullable Integer exemptionPeriodFrom,
        @Nullable Integer exemptionPeriodTo,
        @Nullable String exemptPurposes,
        @Nullable String signatory,
        @Nullable String vatNote,
        @Nullable Integer receiptTemplateId,
        Instant createdAt) {

    /** How many years an exemption notice carries donation receipts. */
    public static final int EXEMPTION_YEARS = 5;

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
                row.getObject("exemption_period_from", Integer.class),
                row.getObject("exemption_period_to", Integer.class),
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

    /**
     * Whether the exemption notice still carries a donation receipt issued on a day: one at most five years old.
     * A notice dated exactly five years before the day still does, one a day older no longer does.
     *
     * @param day the day a receipt is issued
     * @return true when a notice is on record and it is at most five years old on that day
     */
    public boolean exemptionCurrentOn(LocalDate day) {
        LocalDate notice = exemptionNoticeDate;
        return notice != null && !notice.plusYears(EXEMPTION_YEARS).isBefore(day);
    }
}
