/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.util.EuroAmounts;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The positions block of an invoice as {@code letter.typ} draws it: a table with a row per position (its number,
 * text, quantity, unit, unit price, VAT rate and amount) and below it what the positions add up to.
 *
 * <p>Where the invoice charges VAT, the totals are the net amount, the VAT of every rate above zero and the gross
 * amount. Where it charges none, which is every invoice of a holder not liable to VAT, the rate column and the VAT
 * rows are left out and only the total is printed, since stating VAT a holder does not owe would make it owed. Every
 * amount is written in the language of the template.
 *
 * <p>A look at a template has no invoice; the table then shows its columns over two sample positions, one at 19 % and
 * one at 7 %, so the author sees every row it can have.
 */
final class PositionTable {
    private static final FinanceFacts.Invoice SAMPLE = new FinanceFacts.Invoice(
            List.of(
                    new FinanceFacts.Position("Beispielposition", BigDecimal.valueOf(2), "Stück", 1000, 19, 2000),
                    new FinanceFacts.Position("Weitere Position", new BigDecimal("1.5"), "Tag", 400, 7, 600)),
            List.of(new FinanceFacts.Vat(7, 600, 42), new FinanceFacts.Vat(19, 2000, 380)),
            2600,
            422,
            3022);

    private PositionTable() {}

    /**
     * The table of an invoice's positions.
     *
     * @param invoice  the positions with what they add up to, or null for a look at a template
     * @param language the language the template is written in
     * @return how {@code letter.typ} draws the table
     */
    static Map<String, Object> of(FinanceFacts.@Nullable Invoice invoice, DocumentLanguage language) {
        var shown = invoice == null ? SAMPLE : invoice;
        boolean german = language == DocumentLanguage.DE;
        boolean taxed = shown.vatCents() > 0;
        var header = new ArrayList<>(
                german
                        ? List.of("Pos.", "Bezeichnung", "Menge", "Einheit", "Einzelpreis", "USt.", "Betrag")
                        : List.of("No.", "Description", "Qty", "Unit", "Unit price", "VAT", "Amount"));
        var right = new ArrayList<>(List.of(false, false, true, false, true, true, true));
        if (!taxed) {
            header.remove(5);
            right.remove(5);
        }
        var positions = shown.positions();
        var rows = IntStream.range(0, positions.size())
                .mapToObj(index -> row(index + 1, positions.get(index), language, taxed))
                .toList();
        var table = new LinkedHashMap<String, Object>();
        table.put("kind", "positions");
        table.put("header", header);
        table.put("right", right);
        table.put("rows", rows);
        table.put("totals", totals(shown, language, taxed));
        return table;
    }

    /**
     * A quantity without trailing zeros, with the decimal separator of the template's language.
     *
     * @param quantity the quantity
     * @param language the language the template is written in
     * @return the quantity as printed, such as {@code 2,5} in German
     */
    static String quantity(BigDecimal quantity, DocumentLanguage language) {
        String plain = quantity.stripTrailingZeros().toPlainString();
        return language == DocumentLanguage.DE ? plain.replace('.', ',') : plain;
    }

    private static List<String> row(
            int number, FinanceFacts.Position position, DocumentLanguage language, boolean taxed) {
        var cells = new ArrayList<String>();
        cells.add(String.valueOf(number));
        cells.add(position.text());
        cells.add(quantity(position.quantity(), language));
        cells.add(position.unit() == null ? "" : position.unit());
        cells.add(EuroAmounts.figures(position.unitPriceCents(), language));
        if (taxed) cells.add(position.vatRate() + " %");
        cells.add(EuroAmounts.figures(position.netCents(), language));
        return cells;
    }

    private static List<Map<String, Object>> totals(
            FinanceFacts.Invoice invoice, DocumentLanguage language, boolean taxed) {
        boolean german = language == DocumentLanguage.DE;
        var totals = new ArrayList<Map<String, Object>>();
        if (taxed) {
            totals.add(total(german ? "Nettobetrag" : "Net amount", invoice.netCents(), language, false));
            invoice.vat().stream()
                    .filter(share -> share.rate() > 0)
                    .forEach(share -> totals.add(total(
                            (german ? "zzgl. " : "plus ") + share.rate() + (german ? " % USt." : " % VAT"),
                            share.vatCents(),
                            language,
                            false)));
        }
        totals.add(total(german ? "Gesamtbetrag" : "Total", invoice.grossCents(), language, true));
        return totals;
    }

    /**
     * One row under the positions, such as the total.
     *
     * @param label    what the row is
     * @param cents    its amount
     * @param language the language the template is written in
     * @param strong   whether it is set in bold, as the total is
     * @return the row as {@code letter.typ} draws it
     */
    static Map<String, Object> total(String label, long cents, DocumentLanguage language, boolean strong) {
        return Map.of("label", label, "value", EuroAmounts.figures(cents, language), "strong", strong);
    }
}
