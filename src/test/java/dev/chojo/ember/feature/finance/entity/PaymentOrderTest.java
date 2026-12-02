/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The content of a payment code in the EPC format. */
class PaymentOrderTest {
    private static final Iban IBAN = Iban.parse("DE89370400440532013000").orElseThrow();

    /** Every line of the format is there, an amount in euro with two decimals. */
    @Test
    void aFullOrderFillsEveryLine() {
        var order = new PaymentOrder("Förderverein", IBAN, "COBADEFFXXX", 1234L, "Beitrag 2026");

        assertEquals(
                "BCD\n002\n1\nSCT\nCOBADEFFXXX\nFörderverein\nDE89370400440532013000\nEUR12.34\n\n\nBeitrag 2026",
                order.epcPayload());
    }

    /** Without an amount and a text the payer types them; line breaks and overlong names are cut. */
    @Test
    void openFieldsStayEmptyAndLongTextsAreCut() {
        var order = new PaymentOrder("A\nB" + "x".repeat(100), IBAN, null, null, null);
        var lines = order.epcPayload().split("\n", -1);

        assertEquals(11, lines.length);
        assertEquals("", lines[4]);
        assertEquals(70, lines[5].length());
        assertEquals("A B", lines[5].substring(0, 3));
        assertEquals("", lines[7]);
        assertEquals("", lines[10]);
    }
}
