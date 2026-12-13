/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.util.PdfText;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.letter;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.loanLines;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.text;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The table of a loan's items in a rental agreement: priced once the loan charges something, with quantities only
 * before, and nowhere but in the body of a rental agreement. The plain list of the items prints one item per line.
 */
class LoanLinesBlockTest extends GeneratorTestBase {
    private static final LocalDate FROM = LocalDate.of(2026, 7, 3);
    private static final List<LoanFacts.Line> LINES =
            List.of(new LoanFacts.Line("Bierbank", 10), new LoanFacts.Line("Biertisch", 4));
    private static final FinanceFacts.Invoice PRICED = new FinanceFacts.Invoice(
            List.of(
                    new FinanceFacts.Position("Bierbank", BigDecimal.valueOf(10), "Stück", 500, 0, 5000),
                    new FinanceFacts.Position("Biertisch", BigDecimal.valueOf(4), "Stück", 800, 0, 3200)),
            List.of(new FinanceFacts.Vat(0, 8200, 0)),
            8200,
            0,
            8200);

    private static Wiring wiring;
    private static StationMember editor;

    @BeforeAll
    static void setup() {
        wiring = wire("Gegenstände Wache");
        editor = wiring.member("loan-lines@test.com", "Nora", "Fülling");
    }

    @Test
    void aPricedLoanListsItsChargesWithTheTotal() throws IOException {
        String text = drawn("Mietvertrag Preise", loan(PRICED));
        assertTrue(text.contains("Gesamtbetrag"), text);
        assertTrue(text.contains("82,00"), text);
        assertTrue(text.contains("Biertisch"), text);
    }

    @Test
    void aLoanWithoutChargesListsItsItemsByQuantity() throws IOException {
        String text = drawn("Mietvertrag ohne Preise", loan(null));
        assertTrue(text.contains("Gegenstand"), text);
        assertTrue(text.contains("Bierbank"), text);
        assertFalse(text.contains("Gesamtbetrag"), text);
    }

    /** A loan with a deposit shows it as a row of its own under what the loan costs; a loan without one has none. */
    @Test
    void aLoanWithADepositShowsItUnderTheTable() throws IOException {
        String withDeposit = drawn("Mietvertrag Kaution", deposited(PRICED, 5000));
        assertTrue(withDeposit.contains("Kaution"), withDeposit);
        assertTrue(withDeposit.contains("50,00"), withDeposit);
        String unpricedWithDeposit = drawn("Mietvertrag Kaution ohne Preise", deposited(null, 2500));
        assertTrue(unpricedWithDeposit.contains("25,00"), unpricedWithDeposit);
        String without = drawn("Mietvertrag ohne Kaution", loan(PRICED));
        assertFalse(without.contains("Kaution"), without);
    }

    /** The deposit placeholder prints the amount, and nothing for a loan without one, which counts as no gap. */
    @Test
    void theDepositPlaceholderPrintsTheAmountOrNothing() throws IOException {
        var template = wiring.templates()
                .create(
                        wiring.owner(),
                        letter("Mietvertrag Kautionssatz")
                                .body(
                                        List.of(
                                                row(
                                                        text(
                                                                "Gemietet: {{loan.lines}}{{if(loan.deposit, concat(\" Kaution: \", loan.deposit))}}"))))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        Objects.requireNonNull(editor.accountId()));
        var saved = wiring.templates().requireOwned(wiring.owner(), template.id());
        String with = render(saved, deposited(null, 4000));
        assertTrue(with.contains("Kaution: 40,00"), with);
        var generator = wiring.generator();
        var prepared = generator.prepareLoan(
                saved, wiring.station().id(), GenerationContext.forLoan(editor.id(), DocumentIssuer.NONE, loan(null)));
        assertTrue(prepared.missing().isEmpty(), prepared.missing().toString());
        String without = Objects.requireNonNull(
                PdfText.extract(generator.render(prepared).pdf()));
        assertFalse(without.contains("Kaution"), without);
    }

    @Test
    void thePlainListPrintsEveryItemOnALineOfItsOwn() throws IOException {
        var template = wiring.templates()
                .create(
                        wiring.owner(),
                        letter("Mietvertrag Liste")
                                .body(List.of(row(text("Gemietet wird:\n\n{{loan.lines}}"))))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        Objects.requireNonNull(editor.accountId()));
        String text = render(wiring.templates().requireOwned(wiring.owner(), template.id()), loan(null));
        assertTrue(text.contains("10 × Bierbank\n4 × Biertisch"), text);
    }

    @Test
    void onlyTheBodyOfARentalAgreementListsTheItems() {
        int author = Objects.requireNonNull(editor.accountId());
        refused(FederationRefusal.LENDING_LOAN_LINES_OUTSIDE_AGREEMENT, () -> wiring.templates()
                .create(
                        wiring.owner(),
                        letter("Bescheinigung Gegenstände")
                                .body(List.of(row(loanLines())))
                                .build(),
                        author));
        refused(FederationRefusal.LENDING_LOAN_LINES_OUTSIDE_AGREEMENT, () -> wiring.templates()
                .create(
                        wiring.owner(),
                        letter("Rechnung Gegenstände")
                                .body(List.of(row(loanLines())))
                                .financeKind(TemplateFinanceKind.INVOICE)
                                .build(),
                        author,
                        true));
        refused(FederationRefusal.LENDING_LOAN_LINES_OUTSIDE_AGREEMENT, () -> wiring.templates()
                .create(
                        wiring.owner(),
                        letter("Mietvertrag Kopf")
                                .header(List.of(row(loanLines())))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        author));
    }

    private static LoanFacts loan(FinanceFacts.@Nullable Invoice priced) {
        return new LoanFacts("Sportverein", null, null, FROM, FROM.plusDays(2), "Sommerfest", LINES, List.of(), priced);
    }

    private static LoanFacts deposited(FinanceFacts.@Nullable Invoice priced, int depositCents) {
        return new LoanFacts(
                "Sportverein",
                null,
                null,
                FROM,
                FROM.plusDays(2),
                "Sommerfest",
                LINES,
                List.of(),
                priced,
                depositCents);
    }

    private static String drawn(String name, LoanFacts loan) throws IOException {
        var template = wiring.templates()
                .create(
                        wiring.owner(),
                        letter(name)
                                .body(List.of(row(loanLines())))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        Objects.requireNonNull(editor.accountId()));
        return render(wiring.templates().requireOwned(wiring.owner(), template.id()), loan);
    }

    private static String render(DocumentTemplate template, LoanFacts loan) throws IOException {
        var generator = wiring.generator();
        var prepared = generator.prepareLoan(
                template, wiring.station().id(), GenerationContext.forLoan(editor.id(), DocumentIssuer.NONE, loan));
        return Objects.requireNonNull(PdfText.extract(generator.render(prepared).pdf()));
    }
}
