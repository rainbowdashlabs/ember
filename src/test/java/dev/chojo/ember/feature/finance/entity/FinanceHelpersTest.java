/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The small rules finance shares: the amount limit, the direction of an invoice and the label of a year. */
class FinanceHelpersTest {

    /** The limit holds for both signs, one cent past it is refused, and a positive amount is above zero. */
    @Test
    void amountsStayWithinTheLimit() {
        assertEquals(FinanceAmounts.LIMIT_CENTS, FinanceAmounts.requireWithinLimit(FinanceAmounts.LIMIT_CENTS));
        assertEquals(-FinanceAmounts.LIMIT_CENTS, FinanceAmounts.requireWithinLimit(-FinanceAmounts.LIMIT_CENTS));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> FinanceAmounts.requireWithinLimit(FinanceAmounts.LIMIT_CENTS + 1));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> FinanceAmounts.requireWithinLimit(-FinanceAmounts.LIMIT_CENTS - 1));
        assertRefused(FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE, () -> FinanceAmounts.requirePositive(0));
        assertEquals(1, FinanceAmounts.requirePositive(1));
    }

    /** A form naming no direction means an incoming invoice; an unknown one is refused. */
    @Test
    void aDirectionIsReadFromAForm() {
        assertEquals(InvoiceDirection.INCOMING, InvoiceDirection.parse(null));
        assertEquals(InvoiceDirection.INCOMING, InvoiceDirection.parse(" "));
        assertEquals(InvoiceDirection.OUTGOING, InvoiceDirection.parse("OUTGOING"));
        assertRefused(FinanceRefusal.INVOICE_DIRECTION_INVALID, () -> InvoiceDirection.parse("SIDEWAYS"));
    }

    /** A year starting in January is its calendar year; any other names both years it spans. */
    @Test
    void aYearIsLabelledByTheYearsItSpans() {
        assertEquals("2026", FinancialYear.label(1, 2026, '/'));
        assertEquals("2026/27", FinancialYear.label(7, 2026, '/'));
        assertEquals("2099-00", FinancialYear.label(7, 2099, '-'));
    }

    /**
     * A booking is printed with its year and its number four digits wide; a year starting after January carries both
     * calendar years, with a slash in print and a hyphen in a file name.
     */
    @Test
    void aBookingIsReferencedByItsYearAndNumber() {
        assertEquals("2026-0007", FinanceBooking.referenceOf(1, 2026, 7));
        assertEquals("2026-0007", FinanceBooking.fileReferenceOf(1, 2026, 7));
        assertEquals("2026/27-0007", FinanceBooking.referenceOf(4, 2026, 7));
        assertEquals("2026-27-0007", FinanceBooking.fileReferenceOf(4, 2026, 7));
        assertEquals("2026-12345", FinanceBooking.referenceOf(1, 2026, 12345));
        assertEquals("2099/00-0001", FinanceBooking.referenceOf(12, 2099, 1));
    }

    /** A fund is named beside its account, and the fund carrying the account's name by the account alone. */
    @Test
    void aFundIsNamedBesideItsAccountWithoutRepeatingIt() {
        assertEquals("Girokonto · Jugendfeuerwehr", FinanceFund.labelOn("Girokonto", "Jugendfeuerwehr"));
        assertEquals("Girokonto", FinanceFund.labelOn("Girokonto", "Girokonto"));
        assertEquals("Girokonto", FinanceFund.labelOn("Girokonto", " girokonto "));
    }

    private static void assertRefused(FinanceRefusal expected, Executable call) {
        assertEquals(expected, assertThrows(RefusalResponse.class, call).refusal());
    }
}
