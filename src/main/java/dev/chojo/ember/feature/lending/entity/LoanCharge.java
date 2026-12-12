/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;

/**
 * One charge of a loan, in the shape of a position of an invoice.
 *
 * @param text           what is charged, as the invoice prints it
 * @param quantity       how many units
 * @param unit           what one unit is, or {@code null}
 * @param unitPriceCents the net price of one unit in euro cents
 * @param vatRate        the VAT rate in percent
 */
public record LoanCharge(
        String text, BigDecimal quantity, @Nullable String unit, long unitPriceCents, int vatRate) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "text, quantity, unit, unit_price_cents, vat_rate";

    /** Reads one row, its quantity without trailing zeros. */
    public static RowMapping<LoanCharge> map() {
        return row -> new LoanCharge(
                row.getString("text"),
                row.getBigDecimal("quantity").stripTrailingZeros(),
                row.getString("unit"),
                row.getLong("unit_price_cents"),
                row.getInt("vat_rate"));
    }

    /**
     * The charge as finance takes a position.
     *
     * @return the position
     */
    public FinanceInvoicePosition position() {
        return new FinanceInvoicePosition(text, quantity, unit, unitPriceCents, vatRate);
    }

    /**
     * The charge as a position is entered.
     *
     * @return the draft
     */
    public InvoicePositionDraft draft() {
        return new InvoicePositionDraft(text, quantity, unit, unitPriceCents, vatRate);
    }

    /**
     * The charge of a checked position.
     *
     * @param position the position
     * @return the charge
     */
    public static LoanCharge of(FinanceInvoicePosition position) {
        return new LoanCharge(
                position.text(), position.quantity(), position.unit(), position.unitPriceCents(), position.vatRate());
    }
}
