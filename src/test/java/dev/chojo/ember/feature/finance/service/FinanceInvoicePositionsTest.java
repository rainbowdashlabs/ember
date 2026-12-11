/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The positions of an invoice as entered: what is taken as it is, what is trimmed, and what is refused. */
class FinanceInvoicePositionsTest {

    private static InvoicePositionDraft draft(
            @Nullable String text, @Nullable String quantity, @Nullable String unit, long price, int rate) {
        return new InvoicePositionDraft(text, quantity == null ? null : new BigDecimal(quantity), unit, price, rate);
    }

    private static void assertRefused(FinanceRefusal expected, Executable action) {
        assertEquals(expected, assertThrows(RefusalResponse.class, action).refusal());
    }

    /** Text and unit are trimmed, a blank unit is none, and the totals come with the positions. */
    @Test
    void positionsAreTakenTrimmed() {
        var checked = FinanceInvoicePositions.checked(
                List.of(draft("  Saalmiete ", "2.500", " Tag ", 4000, 19), draft("Reinigung", "1", "  ", 2500, 0)));

        assertEquals("Saalmiete", checked.positions().get(0).text());
        assertEquals("Tag", checked.positions().get(0).unit());
        assertEquals(
                0, new BigDecimal("2.5").compareTo(checked.positions().get(0).quantity()));
        assertNull(checked.positions().get(1).unit());
        assertEquals(12500, checked.totals().netCents());
        assertEquals(14400, checked.totals().grossCents());
    }

    /** A dues invoice is one position at the amount owed, once, without VAT. */
    @Test
    void anAmountOwedIsOnePosition() {
        var checked = FinanceInvoicePositions.single("Beitrag 2026", 6000);

        assertEquals(1, checked.positions().size());
        assertEquals("Beitrag 2026", checked.positions().getFirst().text());
        assertEquals(0, checked.positions().getFirst().vatRate());
        assertEquals(6000, checked.totals().grossCents());
    }

    /** Every rule on positions has its own refusal. */
    @Test
    void whatPositionsLackIsRefused() {
        var fine = draft("Saalmiete", "1", null, 100, 0);
        assertRefused(FinanceRefusal.INVOICE_POSITIONS_MISSING, () -> FinanceInvoicePositions.checked(null));
        assertRefused(FinanceRefusal.INVOICE_POSITIONS_MISSING, () -> FinanceInvoicePositions.checked(List.of()));
        assertRefused(
                FinanceRefusal.INVOICE_POSITIONS_TOO_MANY,
                () -> FinanceInvoicePositions.checked(Collections.nCopies(101, fine)));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_TEXT,
                () -> FinanceInvoicePositions.checked(List.of(draft("  ", "1", null, 100, 0))));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_TEXT,
                () -> FinanceInvoicePositions.checked(List.of(draft("x".repeat(201), "1", null, 100, 0))));
        for (String quantity : new String[] {null, "0", "-1", "1000000.001", "0.0001"}) {
            assertRefused(
                    FinanceRefusal.INVOICE_POSITION_QUANTITY,
                    () -> FinanceInvoicePositions.checked(List.of(draft("Saal", quantity, null, 100, 0))));
        }
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_UNIT,
                () -> FinanceInvoicePositions.checked(List.of(draft("Saal", "1", "x".repeat(31), 100, 0))));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_PRICE,
                () -> FinanceInvoicePositions.checked(List.of(draft("Saal", "1", null, -1, 0))));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_PRICE,
                () -> FinanceInvoicePositions.checked(
                        List.of(draft("Saal", "1", null, FinanceAmounts.LIMIT_CENTS + 1, 0))));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_VAT_RATE,
                () -> FinanceInvoicePositions.checked(List.of(draft("Saal", "1", null, 100, 16))));
        assertRefused(
                FinanceRefusal.INVOICE_TOTAL_NOT_POSITIVE,
                () -> FinanceInvoicePositions.checked(List.of(draft("Rabatt", "1", null, 0, 19))));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> FinanceInvoicePositions.checked(
                        List.of(draft("Saal", "1000", null, FinanceAmounts.LIMIT_CENTS, 0))));
    }
}
