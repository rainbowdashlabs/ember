/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.ExemptionStatement;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.LoanFacts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The made-up values a template of the library is shown with before a station loads it: a guest renting beer benches
 * and tables for a summer party, and an invoice and donations of a club, so every placeholder of an entry prints a
 * value of its kind instead of its label.
 */
final class LibrarySamples {
    /** The deposit the sample loan asks. */
    private static final int DEPOSIT_CENTS = 10_000;

    private static final String GUEST = "Sportverein Musterstadt e. V.";
    private static final String GUEST_ADDRESS = "Sportplatzweg 1\n12345 Musterstadt";
    private static final long BENCH_CENTS = 500;
    private static final long TABLE_CENTS = 800;
    private static final int BENCHES = 10;
    private static final int TABLES = 4;

    private LibrarySamples() {}

    /**
     * @param today the station's day, which the sample's dates are counted from
     * @return a rental of beer benches and tables a week ahead
     */
    static LoanFacts loan(LocalDate today) {
        return new LoanFacts(
                GUEST,
                GUEST + "\n" + GUEST_ADDRESS,
                "0123 456789",
                today.plusDays(7),
                today.plusDays(9),
                "Sommerfest",
                List.of(new LoanFacts.Line("Bierbank", BENCHES), new LoanFacts.Line("Biertisch", TABLES)),
                List.of(),
                rental(),
                DEPOSIT_CENTS);
    }

    /** @return what the rental charges: the benches and the tables by the piece, without VAT */
    static FinanceFacts.Invoice rental() {
        long benches = BENCHES * BENCH_CENTS;
        long tables = TABLES * TABLE_CENTS;
        long total = benches + tables;
        return new FinanceFacts.Invoice(
                List.of(
                        new FinanceFacts.Position(
                                "Bierbank", BigDecimal.valueOf(BENCHES), "Stück", BENCH_CENTS, 0, benches),
                        new FinanceFacts.Position(
                                "Biertisch", BigDecimal.valueOf(TABLES), "Stück", TABLE_CENTS, 0, tables)),
                List.of(new FinanceFacts.Vat(0, total, 0)),
                total,
                0,
                total);
    }

    /**
     * @param today the station's day, the day the sample is issued on
     * @return an invoice for the rental, with donations of last year for a receipt
     */
    static FinanceFacts finance(LocalDate today) {
        long total = rental().grossCents();
        return new FinanceFacts(
                today.getYear() + "-0042",
                today,
                today.plusDays(14),
                total,
                "Miete Bierzeltgarnituren Sommerfest",
                GUEST,
                GUEST_ADDRESS,
                today.getYear() - 1,
                List.of(
                        new FinanceFacts.Donation(today.withDayOfYear(1).minusMonths(9), 5000, false),
                        new FinanceFacts.Donation(today.withDayOfYear(1).minusMonths(3), 3000, true)),
                new FinanceFacts.Issuer(
                        "Förderverein der Feuerwehr Musterstadt e. V.",
                        "Am Gerätehaus 1, 12345 Musterstadt",
                        "12/345/67890",
                        "Finanzamt Musterstadt",
                        ExemptionStatement.EXEMPTION_NOTICE,
                        today.minusYears(1),
                        today.getYear() - 3,
                        today.getYear() - 1,
                        "die Förderung des Feuerschutzes",
                        "Erika Beispiel, Kassenwartin",
                        "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet."),
                "DE02 1203 0000 0000 2020 51",
                "Musterbank",
                rental());
    }
}
