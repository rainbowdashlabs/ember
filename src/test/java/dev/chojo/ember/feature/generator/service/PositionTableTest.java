/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The table the positions block prints: a row per position, the rate column and the VAT rows only where the invoice
 * charges VAT, and the total last.
 */
class PositionTableTest {
    private static final FinanceFacts.Invoice TAXED = new FinanceFacts.Invoice(
            List.of(
                    new FinanceFacts.Position("Saalmiete", new BigDecimal("2.5"), "Tag", 4000, 19, 10000),
                    new FinanceFacts.Position("Spende", BigDecimal.ONE, null, 500, 0, 500)),
            List.of(new FinanceFacts.Vat(0, 500, 0), new FinanceFacts.Vat(19, 10000, 1900)),
            10500,
            1900,
            12400);

    private static final FinanceFacts.Invoice UNTAXED = new FinanceFacts.Invoice(
            List.of(new FinanceFacts.Position("Beitrag", BigDecimal.ONE, null, 6000, 0, 6000)),
            List.of(new FinanceFacts.Vat(0, 6000, 0)),
            6000,
            0,
            6000);

    @SuppressWarnings("unchecked")
    private static <T> T at(Map<String, Object> table, String key) {
        return (T) table.get(key);
    }

    /** With VAT, every position carries its rate, and the totals are net, the VAT of each taxed rate and gross. */
    @Test
    void aTaxedInvoiceShowsItsRatesAndVatRows() {
        var table = PositionTable.of(TAXED, DocumentLanguage.DE);

        assertEquals("positions", table.get("kind"));
        assertEquals(
                List.of("Pos.", "Bezeichnung", "Menge", "Einheit", "Einzelpreis", "USt.", "Betrag"),
                table.get("header"));
        List<List<String>> rows = at(table, "rows");
        assertEquals(List.of("1", "Saalmiete", "2,5", "Tag", "40,00 €", "19 %", "100,00 €"), rows.get(0));
        assertEquals(List.of("2", "Spende", "1", "", "5,00 €", "0 %", "5,00 €"), rows.get(1));
        List<Map<String, Object>> totals = at(table, "totals");
        assertEquals(
                List.of("Nettobetrag", "zzgl. 19 % USt.", "Gesamtbetrag"),
                totals.stream().map(total -> total.get("label")).toList());
        assertEquals("124,00 €", totals.getLast().get("value"));
        assertEquals(true, totals.getLast().get("strong"));
    }

    /** Without VAT, the rate column and the VAT rows are left out and only the total stands below the positions. */
    @Test
    void anUntaxedInvoiceShowsTheTotalOnly() {
        var table = PositionTable.of(UNTAXED, DocumentLanguage.DE);

        assertEquals(List.of("Pos.", "Bezeichnung", "Menge", "Einheit", "Einzelpreis", "Betrag"), table.get("header"));
        List<List<String>> rows = at(table, "rows");
        assertEquals(List.of("1", "Beitrag", "1", "", "60,00 €", "60,00 €"), rows.getFirst());
        List<Map<String, Object>> totals = at(table, "totals");
        assertEquals(1, totals.size());
        assertEquals("Gesamtbetrag", totals.getFirst().get("label"));
        assertEquals("60,00 €", totals.getFirst().get("value"));
    }

    /** A look at a template shows sample positions, and an English template words its columns in English. */
    @Test
    void aLookAtATemplateShowsSamples() {
        var table = PositionTable.of(null, DocumentLanguage.EN);

        assertEquals("Unit price", ((List<?>) table.get("header")).get(4));
        List<List<String>> rows = at(table, "rows");
        assertEquals(2, rows.size());
        assertEquals("1.5", rows.get(1).get(2));
    }
}
