/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;

/**
 * A donation receipt issued for a member's donations, as the member sees it among their own.
 *
 * @param id           the finance document
 * @param holderId     the holder that issued it
 * @param kind         a receipt for one donation or a collective one
 * @param reference    its number as printed
 * @param issuedOn     the day it was issued
 * @param amountCents  what it confirms, in euro cents
 * @param donationYear the calendar year of the donations it confirms
 */
public record FinanceOwnReceipt(
        int id,
        int holderId,
        FinanceDocumentKind kind,
        String reference,
        LocalDate issuedOn,
        long amountCents,
        int donationYear) {

    /** Reads a row of a receipt with the year of the donations it confirms. */
    public static RowMapping<FinanceOwnReceipt> map() {
        return row -> new FinanceOwnReceipt(
                row.getInt("id"),
                row.getInt("holder_id"),
                row.getEnum("kind", FinanceDocumentKind.class),
                row.getString("reference"),
                row.getObject("issued_on", LocalDate.class),
                row.getLong("amount_cents"),
                row.getInt("donation_year"));
    }
}
