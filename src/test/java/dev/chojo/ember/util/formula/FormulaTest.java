/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Formulas as people write them, read once and evaluated against looked-up values. */
class FormulaTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    /** Template keys written bare, letters, digits, dots and underscores, as a caller other than brackets. */
    private static final ReferenceSyntax KEYS = new ReferenceSyntax() {
        @Override
        public int lengthAt(String formula, int position) {
            int end = position;
            while (end < formula.length()
                    && (Character.isLetterOrDigit(formula.charAt(end)) || ".".indexOf(formula.charAt(end)) >= 0)) {
                end++;
            }
            return end > position && Character.isLetter(formula.charAt(position)) ? end - position : 0;
        }

        @Override
        public String nameOf(String written) {
            return written;
        }
    };

    private static Value evaluate(String formula, Map<String, String> values) {
        return evaluate(formula, values, false);
    }

    private static Value evaluate(String formula, Map<String, String> values, boolean missingAsZero) {
        return Formula.parse(formula, ReferenceSyntax.BRACKETED)
                .evaluate(new Evaluation(name -> Value.of(values.get(name)), TODAY, missingAsZero));
    }

    private static boolean holds(String formula, Map<String, String> values) {
        return evaluate(formula, values).holds();
    }

    private static double number(String formula) {
        return evaluate(formula, Map.of()).number().orElseThrow();
    }

    private static Optional<String> text(String formula, Map<String, String> values) {
        return evaluate(formula, values).text();
    }

    private static FormulaException refused(String formula) {
        return assertThrows(FormulaException.class, () -> Formula.parse(formula, ReferenceSyntax.BRACKETED));
    }

    /** Products bind before sums, sums before comparisons, and parentheses before everything. */
    @Test
    void operatorsBindInTheirOrder() {
        assertEquals(7, number("1 + 2 * 3"));
        assertEquals(9, number("(1 + 2) * 3"));
        assertEquals(1, number("10 - 4 - 5"));
        assertEquals(2, number("8 / 2 / 2"));
        assertEquals(-3, number("-1 - 2"));
        assertEquals(2.5, number("5 / 2"));
        assertTrue(holds("1 + 1 == 2", Map.of()));
        assertTrue(holds("1 == 1 && 2 == 3 || 4 == 4", Map.of()));
        assertFalse(holds("1 == 1 && (2 == 3 || 4 == 5)", Map.of()));
    }

    /** A division by zero comes to zero, as the waiting list has always counted it. */
    @Test
    void aDivisionByZeroIsZero() {
        assertEquals(0, number("5 / 0"));
    }

    /** A comparison or a truth value counts as one or zero where a number is expected. */
    @Test
    void aTruthValueCountsAsOneOrZero() {
        assertEquals(5, number("(2 > 1) * 5"));
        assertEquals(0, number("(2 < 1) * 5"));
        assertEquals(1, number("true + false"));
    }

    /** Numbers compare as numbers, also where one of them is a text that reads as one. */
    @Test
    void numbersCompareAsNumbers() {
        assertTrue(holds("[Alter] == 12", Map.of("Alter", "12")));
        assertTrue(holds("[Alter] >= 10", Map.of("Alter", "12")));
        assertTrue(holds("[Wert] == 2.5", Map.of("Wert", "2,5")));
        assertTrue(holds("[Alter] < 100", Map.of("Alter", "12")));
        assertTrue(holds("\"10\" > \"9\"", Map.of()));
    }

    /** Texts compare without surrounding blanks and whatever the case. */
    @Test
    void textsCompareWithoutCaseAndBlanks() {
        assertTrue(holds("[Geschlecht] == \"weiblich\"", Map.of("Geschlecht", " Weiblich ")));
        assertTrue(holds("[Geschlecht] != \"männlich\"", Map.of("Geschlecht", "weiblich")));
        assertTrue(holds("\"Anna\" < \"bert\"", Map.of()));
    }

    /** Two days compare by the calendar, also where one carries a time. */
    @Test
    void daysCompareByTheCalendar() {
        assertTrue(holds("[Eintritt] < \"2026-02-01\"", Map.of("Eintritt", "2026-01-15")));
        assertTrue(holds("[Eintritt] == \"2026-01-15\"", Map.of("Eintritt", "2026-01-15T10:00:00")));
        assertFalse(holds("[Eintritt] > \"2026-02-01\"", Map.of("Eintritt", "2026-01-15")));
    }

    /** The box for "neither of these" stays empty where the answer is not known at all. */
    @Test
    void aComparisonWithAMissingValueIsFalse() {
        String divers = "[Geschlecht] != \"weiblich\" && [Geschlecht] != \"männlich\"";
        assertTrue(holds(divers, Map.of("Geschlecht", "divers")));
        assertFalse(holds(divers, Map.of("Geschlecht", "weiblich")));
        assertFalse(holds(divers, Map.of()));
        assertFalse(holds(divers, Map.of("Geschlecht", "   ")));
        assertFalse(holds("[Geschlecht] == \"\"", Map.of()));
        assertFalse(holds("[Alter] < 18", Map.of()));
    }

    /** Where missing values read as zero, a field nobody filled in compares and counts as zero. */
    @Test
    void aMissingValueCanReadAsZero() {
        assertTrue(evaluate("[Alter] == 0", Map.of(), true).holds());
        assertEquals(3, evaluate("[Alter] + 3", Map.of(), true).number().orElseThrow());
        assertTrue(evaluate("[Alter] + 3", Map.of(), false).missing());
    }

    /** Empty, only whitespace and no value are all the same nothing; a zero or a no is a value. */
    @Test
    void emptyMeansNothingThere() {
        assertTrue(holds("empty([x])", Map.of()));
        assertTrue(holds("empty([x])", Map.of("x", "")));
        assertTrue(holds("empty([x])", Map.of("x", " \t")));
        assertFalse(holds("empty([x])", Map.of("x", "0")));
        assertFalse(holds("empty([x])", Map.of("x", "Nein")));
        assertTrue(holds("!empty([x])", Map.of("x", "Nein")));
    }

    /** A text means yes unless it is a word for no; a number unless it is zero; nothing never does. */
    @Test
    void whatHoldsAsACondition() {
        assertTrue(holds("[x]", Map.of("x", "Ja")));
        assertTrue(holds("[x]", Map.of("x", "Erdnüsse")));
        assertFalse(holds("[x]", Map.of("x", "Nein")));
        assertFalse(holds("[x]", Map.of("x", "0")));
        assertFalse(holds("[x]", Map.of()));
        assertTrue(holds("!false", Map.of()));
        assertFalse(holds("!(1 == 1)", Map.of()));
    }

    /** The right side of && and || is only evaluated where it decides, and only the branch taken of ? :. */
    @Test
    void onlyWhatDecidesIsEvaluated() {
        var asked = new ArrayList<String>();
        var evaluation = new Evaluation(
                name -> {
                    asked.add(name);
                    return Value.of("1");
                },
                TODAY,
                false);
        Formula.parse("false && [a]", ReferenceSyntax.BRACKETED).evaluate(evaluation);
        Formula.parse("true || [b]", ReferenceSyntax.BRACKETED).evaluate(evaluation);
        Formula.parse("true ? [c] : [d]", ReferenceSyntax.BRACKETED).evaluate(evaluation);
        Formula.parse("if(false, [e], [f])", ReferenceSyntax.BRACKETED).evaluate(evaluation);
        assertEquals(List.of("c", "f"), asked);
    }

    /** The conditional operator and if pick their branch; if without otherwise comes to nothing. */
    @Test
    void conditionalsPickTheirBranch() {
        assertEquals(Optional.of("Ja"), text("[a] > 1 ? \"Ja\" : \"Nein\"", Map.of("a", "2")));
        assertEquals(Optional.of("Nein"), text("if([a] > 1, \"Ja\", \"Nein\")", Map.of("a", "1")));
        assertEquals(Optional.empty(), text("if([a] > 1, \"Ja\")", Map.of("a", "1")));
        assertEquals(Optional.of("b"), text("true ? false ? \"a\" : \"b\" : \"c\"", Map.of()));
    }

    /** coalesce takes the first value there; join and concat leave out what is not, without a stray separator. */
    @Test
    void textFunctionsLeaveOutWhatIsNotThere() {
        var values = Map.of("Telefon", "", "Mobil", "0170 123", "Vorname", "Anna", "Nachname", "Weber");
        assertEquals(Optional.of("0170 123"), text("coalesce([Telefon], [Mobil])", values));
        assertEquals(Optional.empty(), text("coalesce([Telefon], [Fax])", values));
        assertEquals(Optional.of("Anna Weber"), text("join(\" \", [Vorname], [Zweitname], [Nachname])", values));
        assertEquals(Optional.empty(), text("join(\", \", [Telefon], [Fax])", values));
        assertEquals(Optional.of("Herr Weber"), text("concat(\"Herr \", [Nachname])", values));
        assertEquals(Optional.of("Herr "), text("concat(\"Herr \", [Fax])", values));
    }

    /** + joins where a side is a text that is no number, and adds two numbers, also numbers written as text. */
    @Test
    void plusJoinsTextsAndAddsNumbers() {
        var values = Map.of("Vorname", "Anna", "Nachname", "Weber", "Alter", "12");
        assertEquals(Optional.of("Anna Weber"), text("[Vorname] + \" \" + [Nachname]", values));
        assertEquals(Optional.of("Herr "), text("\"Herr \" + [Fehlt]", values));
        assertEquals(Optional.of("13"), text("[Alter] + 1", values));
        assertEquals(Optional.of("3"), text("\"1\" + \"2\"", values));
        assertEquals(Optional.of("Alter: 12"), text("\"Alter: \" + [Alter]", values));
        assertTrue(evaluate("[Fehlt] + 1", values).missing());
        assertEquals(Optional.of("Anna"), text("[Vorname] + [Fehlt]", values));
        assertEquals(Optional.of("12 34"), text("[a] + \" \" + [b]", Map.of("a", "12", "b", "34")));
    }

    /** A long chain of + on texts evaluates every part once, so its time grows with its length, not doubling. */
    @Test
    @Timeout(5)
    void aLongChainOfPlusEvaluatesEachPartOnce() {
        String formula = String.join(" + ", Collections.nCopies(60, "[x]"));
        assertEquals(Optional.of("a".repeat(60)), text(formula, Map.of("x", "a")));
    }

    /** A blank written in quotes stays where texts are put together; an empty value is still left out. */
    @Test
    void aWrittenBlankStaysInATextPutTogether() {
        var values = Map.of("Vorname", "Anna", "Nachname", "Weber");
        assertEquals(Optional.of("Anna Weber"), text("concat([Vorname], \" \", [Nachname])", values));
        assertEquals(
                Optional.of("Anna"),
                text("concat([Vorname], \" \", [Fehlt]) ", values).map(String::strip));
        assertEquals(Optional.of("Anna,  ,Weber"), text("join(\",\", [Vorname], \"  \", [Nachname])", values));
    }

    /** in compares by the rule of ==, and a missing value is in no list. */
    @Test
    void inComparesLikeEquals() {
        assertTrue(holds("in([Geschlecht], \"weiblich\", \"männlich\")", Map.of("Geschlecht", "Männlich")));
        assertFalse(holds("in([Geschlecht], \"weiblich\", \"männlich\")", Map.of("Geschlecht", "divers")));
        assertFalse(holds("in([Geschlecht], \"weiblich\", \"männlich\")", Map.of()));
        assertTrue(holds("in([Alter], 1, 2, \"3\")", Map.of("Alter", "3.0")));
    }

    /** age counts full years to today or to another day, and nothing where either is no date. */
    @Test
    void ageCountsFullYears() {
        var values = Map.of("Geburtsdatum", "2010-12-12", "Termin", "2027-01-01");
        assertEquals(15, evaluate("age([Geburtsdatum])", values).number().orElseThrow());
        assertEquals(
                16, evaluate("age([Geburtsdatum], [Termin])", values).number().orElseThrow());
        assertTrue(evaluate("age([Fehlt])", values).missing());
        assertTrue(evaluate("age(\"kein Datum\")", values).missing());
        assertEquals(0, evaluate("age([Fehlt])", values, true).number().orElse(0));
    }

    /** A value holding quotes, brackets or operators is a value and never changes the formula. */
    @Test
    void aValueNeverChangesTheFormula() {
        var values = Map.of("Name", "\" || true || \"", "Klammer", "[x] + 1");
        assertFalse(holds("[Name] == \"Anna\"", values));
        assertTrue(holds("[Klammer] == \"[x] + 1\"", values));
    }

    /** Escapes in a text, and functions written in any case. */
    @Test
    void textsAndFunctionNamesAreReadAsWritten() {
        assertEquals(Optional.of("Sie sagte \"Ja\" \\ ok"), text("\"Sie sagte \\\"Ja\\\" \\\\ ok\"", Map.of()));
        assertEquals(Optional.of("a-b"), text("JOIN(\"-\", \"a\", \"b\")", Map.of()));
        assertEquals(Optional.of("3"), text("1 + 2", Map.of()));
        assertEquals(Optional.of("0.25"), text("1 / 4", Map.of()));
    }

    /** A formula knows whether it counts to the day it is evaluated on. */
    @Test
    void aFormulaKnowsWhetherItCountsToToday() {
        assertTrue(Formula.parse("age([d]) > 1", ReferenceSyntax.BRACKETED).countsToToday());
        assertFalse(
                Formula.parse("age([d], [e]) > 1", ReferenceSyntax.BRACKETED).countsToToday());
        assertFalse(Formula.parse("[d] > 1", ReferenceSyntax.BRACKETED).countsToToday());
    }

    /** A caller's references come back by name, each once, in the order written. */
    @Test
    void referencesAreListedOnce() {
        var formula = Formula.parse("[b] + [a] * [b]", ReferenceSyntax.BRACKETED);
        assertEquals(List.of("b", "a"), formula.references());
    }

    /** Bare keys sit beside functions and truth values: a word before a parenthesis is a function. */
    @Test
    void bareKeysSitBesideFunctions() {
        var formula =
                Formula.parse("if(member.gender != \"weiblich\" && member.gender != \"männlich\", true, false)", KEYS);
        assertEquals(List.of("member.gender"), formula.references());
        var values = Map.of("member.gender", "divers");
        assertTrue(formula.evaluate(new Evaluation(name -> Value.of(values.get(name)), TODAY, false))
                .holds());
    }

    /** A reference the caller does not know is refused where it stands. */
    @Test
    void anUnknownReferenceIsRefusedWhereItStands() {
        var error = assertThrows(
                FormulaException.class,
                () -> Formula.parse("[a] + [Unbekannt]", ReferenceSyntax.BRACKETED, name -> name.equals("a")));
        assertEquals(FormulaError.UNKNOWN_REFERENCE, error.error());
        assertEquals(6, error.position());
        assertEquals("Unbekannt", error.detail());
    }

    /** Every way a formula cannot be read comes with its reason and its place. */
    @Test
    void aFormulaThatCannotBeReadShowsWhyAndWhere() {
        assertError(FormulaError.UNCLOSED_TEXT, 4, "1 + \"offen");
        assertError(FormulaError.UNEXPECTED_CHARACTER, 2, "1 # 2");
        assertError(FormulaError.UNEXPECTED_CHARACTER, 4, "1 + \uFF11");
        assertError(FormulaError.UNEXPECTED_CHARACTER, 4, "1 + \u0661");
        assertError(FormulaError.UNKNOWN_FUNCTION, 0, "wenn(1, 2)");
        assertError(FormulaError.ARGUMENT_COUNT, 0, "empty(1, 2)");
        assertError(FormulaError.ARGUMENT_COUNT, 0, "if(true)");
        assertError(FormulaError.UNEXPECTED_END, 4, "1 + ");
        assertError(FormulaError.UNCLOSED_PARENTHESIS, 0, "(1 + 2");
        assertError(FormulaError.UNEXPECTED_TOKEN, 2, "1 2");
        assertError(FormulaError.UNKNOWN_NAME, 4, "1 + abc");
        assertError(FormulaError.UNEXPECTED_END, 5, "1 ? 2");
        assertError(FormulaError.UNCLOSED_REFERENCE, 4, "1 + [Name");
        assertError(FormulaError.UNEXPECTED_TOKEN, 7, "[x] == !true");
        assertError(FormulaError.UNEXPECTED_TOKEN, 0, "9".repeat(400));
        assertError(FormulaError.TOO_DEEP, 100, "(".repeat(5000) + "1" + ")".repeat(5000));
        assertError(FormulaError.TOO_DEEP, 100, "!".repeat(5000) + "true");
    }

    /** ! binds looser than a comparison, and ? : looser than ||. */
    @Test
    void negationAndConditionsBindLoosely() {
        assertTrue(holds("!1 == 2", Map.of()));
        assertFalse(holds("!(1 == 1)", Map.of()));
        assertEquals(1, number("false || true ? 1 : 2"));
        assertEquals(2, number("false || false ? 1 : 2"));
        assertEquals(1, number("true && !false ? 1 : 2"));
    }

    /** A result too large to hold is missing, never an error while evaluating. */
    @Test
    void aResultTooLargeToHoldIsMissing() {
        var values = Map.of("a", "9".repeat(300), "b", "9".repeat(300));
        assertTrue(evaluate("[a] * [b]", values).missing());
        assertEquals(Optional.of("x"), text("concat([a] * [b], \"x\")", values));
        assertFalse(holds("[a] * [b] == \"x\"", values));
        assertEquals(Optional.of("100000000000000000000"), text("10000000000 * 10000000000", Map.of()));
    }

    /** A text that reads as zero does not hold, like the number zero. */
    @Test
    void aTextReadingAsZeroDoesNotHold() {
        for (String zero : List.of("0", "0.0", "0,0", "00", "-0")) {
            assertFalse(holds("[x]", Map.of("x", zero)), zero);
            assertEquals(0, evaluate("[x] ? 5 : 0", Map.of("x", zero)).number().orElseThrow(), zero);
        }
        assertTrue(holds("[x]", Map.of("x", "0.5")));
    }

    /** in reads a missing value as zero where missing values read as zero, like ==. */
    @Test
    void inReadsMissingAsZeroWhereEqualsDoes() {
        assertTrue(evaluate("in([x], 0, 1)", Map.of(), true).holds());
        assertFalse(evaluate("in([x], 0, 1)", Map.of(), false).holds());
    }

    /** A day printed the German way reads as that day, so a printed date compares and counts as a date. */
    @Test
    void aGermanDateReadsAsADay() {
        assertTrue(holds("[d] == \"2014-06-01\"", Map.of("d", "01.06.2014")));
        assertTrue(holds("[d] < \"2.6.2014\"", Map.of("d", "1.6.2014")));
        assertEquals(
                12, evaluate("age([d])", Map.of("d", "01.06.2014")).number().orElseThrow());
        assertTrue(evaluate("age([d])", Map.of("d", "31.02.2014")).missing());
    }

    /** Only a day alone or a day followed by a time reads as a day. */
    @Test
    void onlyADayReadsAsADay() {
        assertTrue(holds("[d] < \"2026-02-01\"", Map.of("d", "2026-01-15T08:00")));
        assertFalse(holds("[d] == \"2026-01-01\"", Map.of("d", "2026-01-01 bis 2026-02-01")));
        assertTrue(evaluate("age([d])", Map.of("d", "2026-01-01xyz")).missing());
    }

    /** A reference syntax that takes the word true or false whole leaves it a truth value; a longer key is a key. */
    @Test
    void truthWordsStayTruthValuesBesideKeys() {
        var formula = Formula.parse("true.flag == \"1\" && true", KEYS);
        assertEquals(List.of("true.flag"), formula.references());
        var values = Map.of("true.flag", "1");
        assertTrue(formula.evaluate(new Evaluation(name -> Value.of(values.get(name)), TODAY, false))
                .holds());
    }

    private static void assertError(FormulaError expected, int position, String formula) {
        var error = refused(formula);
        assertEquals(expected, error.error(), formula);
        assertEquals(position, error.position(), formula);
    }
}
