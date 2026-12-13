/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The items block of a rental agreement as {@code letter.typ} draws it, in the table the positions of
 * an invoice are drawn in.
 *
 * <p>A loan that charges something prints its charges as an invoice prints its positions, with what they add up to. A
 * loan that charges nothing yet prints a row per item with how many of it, and no total. A loan with a deposit shows
 * it as a row of its own under that, apart from what the loan costs. A look at a template has no loan; the table then
 * shows two sample items with their prices.
 */
final class LoanLineTable {
    private LoanLineTable() {}

    /**
     * The table of a loan's items.
     *
     * @param loan     the loan, or null for a look at a template
     * @param language the language the template is written in
     * @return how {@code letter.typ} draws the table
     */
    static Map<String, Object> of(@Nullable LoanFacts loan, DocumentLanguage language) {
        if (loan == null) return PositionTable.of(LibrarySamples.rental(), language);
        var priced = loan.priced();
        var table = priced != null ? PositionTable.of(priced, language) : unpriced(loan.lines(), language);
        return withDeposit(table, loan.depositCents(), language);
    }

    /** The table with the loan's deposit as a row under what the loan costs, where it asks one. */
    private static Map<String, Object> withDeposit(
            Map<String, Object> table, @Nullable Integer depositCents, DocumentLanguage language) {
        if (depositCents == null) return table;
        var rows = new ArrayList<Object>((List<?>) table.get("totals"));
        rows.add(PositionTable.total(
                language == DocumentLanguage.DE ? "Kaution" : "Deposit", depositCents, language, false));
        var shown = new LinkedHashMap<>(table);
        shown.put("totals", rows);
        return shown;
    }

    private static Map<String, Object> unpriced(List<LoanFacts.Line> lines, DocumentLanguage language) {
        boolean german = language == DocumentLanguage.DE;
        var table = new LinkedHashMap<String, Object>();
        table.put("kind", "positions");
        table.put("header", german ? List.of("Pos.", "Gegenstand", "Menge") : List.of("No.", "Item", "Qty"));
        table.put("right", List.of(false, false, true));
        table.put(
                "rows",
                IntStream.range(0, lines.size())
                        .mapToObj(index -> List.of(
                                String.valueOf(index + 1),
                                lines.get(index).name(),
                                String.valueOf(lines.get(index).quantity())))
                        .toList());
        table.put("totals", List.of());
        return table;
    }
}
