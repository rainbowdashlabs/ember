/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What an invoice's positions add up to: each position's net amount rounded half up to the cent, the VAT per rate
 * rounded half up on the net sum of that rate, and the gross as net plus VAT.
 */
class FinanceInvoiceTotalsTest {

    private static FinanceInvoicePosition position(String quantity, long unitPriceCents, int vatRate) {
        return new FinanceInvoicePosition("Posten", new BigDecimal(quantity), null, unitPriceCents, vatRate);
    }

    /** Positions at 0, 7 and 19 % each add their own VAT, the lowest rate first, and the gross is net plus VAT. */
    @Test
    void mixedRatesAddTheirVatPerRate() {
        var totals = FinanceInvoiceTotals.of(List.of(
                position("1", 10000, 19), position("2", 535, 7), position("1", 500, 0), position("1", 2000, 19)));

        assertEquals(
                List.of(0, 7, 19),
                totals.vat().stream().map(FinanceInvoiceTotals.VatShare::rate).toList());
        assertEquals(new FinanceInvoiceTotals.VatShare(0, 500, 0), totals.vat().get(0));
        assertEquals(
                new FinanceInvoiceTotals.VatShare(7, 1070, 75), totals.vat().get(1));
        assertEquals(
                new FinanceInvoiceTotals.VatShare(19, 12000, 2280), totals.vat().get(2));
        assertEquals(13570, totals.netCents());
        assertEquals(2355, totals.vatCents());
        assertEquals(15925, totals.grossCents());
        assertNull(totals.singleRatePermille());
    }

    /** A fractional quantity is multiplied exactly and the net amount rounded half up to the cent. */
    @Test
    void fractionalQuantitiesRoundHalfUp() {
        assertEquals(10000, FinanceInvoiceTotals.netOf(position("2.5", 4000, 0)));
        assertEquals(333, FinanceInvoiceTotals.netOf(position("0.333", 1001, 0)));
        assertEquals(1, FinanceInvoiceTotals.netOf(position("0.005", 100, 0)));
        assertEquals(0, FinanceInvoiceTotals.netOf(position("0.004", 100, 0)));
        assertEquals(12347, FinanceInvoiceTotals.netOf(position("1.5", 8231, 0)));
    }

    /**
     * Many small positions round their VAT once on the sum of the rate, not per position: a hundred positions of one
     * cent net at 19 % make a euro net and 19 cents VAT, where rounding each position would make none.
     */
    @Test
    void manySmallPositionsRoundTheirVatOnce() {
        var totals = FinanceInvoiceTotals.of(Collections.nCopies(100, position("1", 1, 19)));

        assertEquals(100, totals.netCents());
        assertEquals(19, totals.vatCents());
        assertEquals(119, totals.grossCents());
        assertEquals(190, totals.singleRatePermille());
    }

    /** VAT of half a cent rounds up, just under half a cent rounds down. */
    @Test
    void vatRoundsHalfUp() {
        assertEquals(4, FinanceInvoiceTotals.of(List.of(position("1", 50, 7))).vatCents());
        assertEquals(3, FinanceInvoiceTotals.of(List.of(position("1", 49, 7))).vatCents());
        assertEquals(10, FinanceInvoiceTotals.of(List.of(position("1", 50, 19))).vatCents());
    }
}
