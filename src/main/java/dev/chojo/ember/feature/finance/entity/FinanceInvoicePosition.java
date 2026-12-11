/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;

/**
 * One position an invoice charges, net of VAT, as it is issued and fixed with the invoice.
 *
 * @param text           what is charged
 * @param quantity       how many units, above zero, with at most three decimals
 * @param unit           what one unit is, such as Stück, Tag or Pauschal, or null for none
 * @param unitPriceCents the net price of one unit in euro cents, zero or more
 * @param vatRate        the VAT rate in percent: 0, 7 or 19
 */
public record FinanceInvoicePosition(
        String text, BigDecimal quantity, @Nullable String unit, long unitPriceCents, int vatRate) {

    /** Reads a position row, its quantity without trailing zeros. */
    public static RowMapping<FinanceInvoicePosition> map() {
        return row -> new FinanceInvoicePosition(
                row.getString("text"),
                row.getBigDecimal("quantity").stripTrailingZeros(),
                row.getString("unit"),
                row.getLong("unit_price_cents"),
                row.getInt("vat_rate"));
    }
}
