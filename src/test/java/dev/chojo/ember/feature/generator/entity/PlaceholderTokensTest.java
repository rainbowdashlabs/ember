/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Keys with and without a date format, read from a text and filled back into it. */
class PlaceholderTokensTest {
    @Test
    void aFormatIsPartOfTheKeyWithoutTheSpacesAroundIt() {
        String text = "{{ member.birthDate }} {{member.birthDate|long}} {{ today | T. MMMM JJJJ }} {{a|\"b}}";

        assertEquals(
                List.of("member.birthDate", "member.birthDate|long", "today|T. MMMM JJJJ"),
                PlaceholderTokens.occurrences(text));
        assertEquals(
                "1 2 3 {{a|\"b}}",
                PlaceholderTokens.fill(
                        text,
                        Map.of("member.birthDate", "1", "member.birthDate|long", "2", "today|T. MMMM JJJJ", "3")));
    }

    @Test
    void aKeyReadsAsADateAndItsFormat() {
        assertEquals(
                new PlaceholderKey("member.joinDate", "monthYear"), PlaceholderKey.parse("member.joinDate|monthYear"));
        assertEquals(new PlaceholderKey("today.long", null), PlaceholderKey.parse("today.long"));
        assertEquals(new PlaceholderKey("today", null), PlaceholderKey.parse("today"));
        assertEquals(
                BuiltInPlaceholder.TODAY, BuiltInPlaceholder.of("today|year").orElseThrow());
    }

    @Test
    void anOwnFormatIsMadeOfTokensAndSeparatorsOnly() {
        assertTrue(DateFormat.of("TT.MM.JJJJ hh:mm").orElseThrow().readsClock());
        assertFalse(DateFormat.of("TTTT, T. MMMM JJ").orElseThrow().readsClock());
        assertTrue(DateFormat.of("TT.MM.JJJJ Uhr").isEmpty());
        assertTrue(DateFormat.of("TTTTT").isEmpty());
        assertTrue(DateFormat.of("JJJ").isEmpty());
        assertTrue(DateFormat.of(" .-").isEmpty());
        assertTrue(DateFormat.of("T'x'").isEmpty());
        assertTrue(DateFormat.of("T.".repeat(21)).isEmpty());
        assertTrue(DateFormat.of("T.".repeat(20)).isPresent());
    }

    @Test
    void functionsAreReadAsFormulasWithTheirKeysAndFormats() {
        var expressions = PlaceholderTokens.expressions("{{ coalesce( member.calledName ,member.firstName ) }}"
                + "{{join(\", \", station.address, member.birthDate|long, today|TT.MM.JJJJ)}}"
                + "{{member.lastName}}");

        assertEquals(3, expressions.size());
        assertEquals(
                "coalesce(member.calledName ,member.firstName)",
                expressions.get(0).token());
        assertEquals(
                List.of("member.calledName", "member.firstName"),
                expressions.get(0).keys());
        assertEquals(
                List.of("station.address", "member.birthDate|long", "today|TT.MM.JJJJ"),
                expressions.get(1).keys());
        assertEquals(new PlaceholderExpression.Key("member.lastName"), expressions.get(2));
        assertEquals(
                List.of("member.calledName", "member.firstName", "member.lastName"),
                List.copyOf(PlaceholderTokens.keysIn(
                        "{{member.calledName}} {{coalesce(member.calledName, member.firstName, member.lastName)}}")));
    }

    @Test
    void aFunctionsTokenReadsBack() {
        var join =
                PlaceholderTokens.expressions("{{join(\" \\\"\\\\ \", a, b)}}").getFirst();

        assertTrue(join instanceof PlaceholderExpression.Computed);
        assertEquals("join(\" \\\"\\\\ \", a, b)", join.token());
        assertEquals(join.token(), PlaceholderTokens.ofToken(join.token()).token());
        assertEquals(new PlaceholderExpression.Key("member.firstName"), PlaceholderTokens.ofToken("member.firstName"));
    }

    @Test
    void aFunctionWrittenWronglyIsMalformedUpToTheNextClosingBraces() {
        for (String written : List.of(
                "{{join(\" \")}}",
                "{{Coalesce(a, b)}}",
                "{{first(a, b)}}",
                "{{join(\" , a, b)}}",
                "{{coalesce(a b)}}",
                "{{coalesce(a, b|)}}",
                "{{coalesce(a, b) x}}",
                "{{age()}}")) {
            assertEquals(
                    List.of(new PlaceholderExpression.Malformed(written)),
                    PlaceholderTokens.expressions("vor " + written + " nach"),
                    written);
            assertEquals("vor " + written + " nach", PlaceholderTokens.fill("vor " + written + " nach", Map.of()));
        }
        assertEquals(List.of(), PlaceholderTokens.expressions("{{ zwei Wörter }} {{a|\"b}}"));
    }

    @Test
    void aFunctionFillsWithWhatIsThereAndCountsEmptyAsAbsent() {
        var values = Map.of("a", "", "b", "Bert", "c", "Clara");

        assertEquals("Bert", PlaceholderTokens.fill("{{coalesce(a, x, b, c)}}", values));
        assertEquals("Bert + Clara", PlaceholderTokens.fill("{{join(\" + \", a, b, x, c)}}", values));
        assertEquals("[]", PlaceholderTokens.fill("[{{coalesce(a, x)}}{{join(\"-\", x, a)}}]", values));
        assertEquals("kept", PlaceholderTokens.fill("{{coalesce(a, b)}}", Map.of("coalesce(a, b)", "kept")));
        assertEquals(
                Map.of("b", "Bert", "c", "Clara", "a", "", "coalesce(a, b)", "Bert"),
                PlaceholderTokens.withFunctions(
                        values, PlaceholderTokens.expressions("{{coalesce(a, b)}}{{coalesce(a, x)}}{{c}}")));
    }

    /** Any function of the formula engine makes a placeholder, its arguments formulas in their own right. */
    @Test
    void aFormulaPrintsWhatItWorksOut() {
        var values = Map.of("b", "Bert", "n", "4", "member.birthDate", "01.06.2010", "today", "01.06.2026");

        assertEquals("Herr Bert", PlaceholderTokens.fill("{{concat(\"Herr \", b)}}", values));
        assertEquals("16", PlaceholderTokens.fill("{{age(member.birthDate)}}", values));
        assertEquals("5", PlaceholderTokens.fill("{{concat(n + 1)}}", values));
        assertEquals("Bert, ja", PlaceholderTokens.fill("{{join(\", \", b, if(n > 3, \"ja\"))}}", values));
        assertEquals(List.of("member.birthDate", "today"), PlaceholderTokens.occurrences("{{age(member.birthDate)}}"));
        assertEquals("true false", PlaceholderTokens.fill("{{empty(x)}} {{in(b, \"Anna\")}}", values));
        assertEquals("[]", PlaceholderTokens.fill("[{{concat(\" \")}}]", values));
        assertEquals("}} (Bert)", PlaceholderTokens.fill("{{concat(\"}} (\", b, \")\")}}", values));
    }

    /** A formula is missing where it prints nothing for want of a value, not where it still prints something. */
    @Test
    void aFormulaIsMissingOnlyWhereItPrintsNothing() {
        var expressions = PlaceholderTokens.expressions("{{age(member.birthDate)}} {{concat(\"Herr \", x)}}");
        var values = Map.of("today", "01.06.2026");

        var missing = PlaceholderTokens.missing(List.of("member.birthDate", "x"), values, expressions);

        assertEquals(List.of("age(member.birthDate)"), missing);
        assertEquals("Formel mit: member.birthDate", expressions.getFirst().label(key -> key, DocumentLanguage.DE));
    }

    @Test
    void aFunctionIsMissingOnlyWhereItFillsInNothingAndItsKeysNotOnTheirOwn() {
        var expressions = PlaceholderTokens.expressions(
                "{{a}} {{coalesce(a, b)}} {{join(\" \", b, c)}} {{coalesce(c, d)}} {{coalesce(e, x)}} {{coalesce(e, f)}}");
        var values = Map.of("d", "Dora", "e", "", "f", "");

        assertEquals(
                List.of("a", "coalesce(a, b)", "join(\" \", b, c)", "coalesce(e, x)", "issuer.fullName"),
                PlaceholderTokens.missing(List.of("a", "b", "c", "x", "issuer.fullName"), values, expressions));
        assertEquals(List.of(), PlaceholderTokens.missing(List.of("b"), Map.of("a", "A", "c", "C"), expressions));
    }

    @Test
    void aFunctionIsLabelledByItsKeys() {
        Function<String, String> labels = key -> key.toUpperCase(java.util.Locale.ROOT);
        var coalesce = PlaceholderTokens.expressions("{{coalesce(a, b)}}").getFirst();

        assertEquals("Formel mit: A, B", coalesce.label(labels, DocumentLanguage.DE));
        assertEquals("formula on: A, B", coalesce.label(labels, DocumentLanguage.EN));
    }

    /** A condition is read whole, quotes and nested parentheses respected, and its keys counted as keys. */
    @Test
    void aConditionIsReadWhole() {
        String text = "{{check(profile.16 == \")(}}\" || (member.age >= 18 && !empty(member.email|short)))}} rest";

        var expressions = PlaceholderTokens.expressions(text);

        assertEquals(1, expressions.size());
        assertTrue(expressions.getFirst() instanceof PlaceholderExpression.Check);
        assertEquals(List.of("profile.16", "member.age", "member.email|short"), PlaceholderTokens.occurrences(text));
        assertEquals("rest", PlaceholderTokens.fill(text, Map.of("member.age", "17")));
        assertEquals("☒ rest", PlaceholderTokens.fill(text, Map.of("member.age", "18", "member.email|short", "a@b")));
    }

    /** A condition that cannot be read is malformed, so the template holding it is refused. */
    @Test
    void anUnreadableConditionIsMalformed() {
        for (String text :
                List.of("{{check(a == )}}", "{{check(a == \"x\"}}", "{{check(wenn(a))}}", "{{check(a) x}}")) {
            assertTrue(PlaceholderTokens.expressions(text).getFirst() instanceof PlaceholderExpression.Malformed, text);
        }
    }

    /**
     * A condition is missing only where it does not hold while none of its keys has a value; one that falls
     * back to a value that is there, or holds for want of one, is not.
     */
    @Test
    void aConditionIsMissingOnlyWhereNoneOfItsValuesIsThere() {
        var expressions = PlaceholderTokens.expressions("{{check(g != \"w\" && g != \"m\")}} {{check(empty(e))}} "
                + "{{check(h == \"x\")}} {{check(coalesce(k, h) == \"x\")}}");
        var values = Map.of("h", "y");

        assertEquals(
                List.of("check(g != \"w\" && g != \"m\")"),
                PlaceholderTokens.missing(List.of("g", "e", "k"), values, expressions));
    }

    /** A condition is labelled by the keys it reads. */
    @Test
    void aConditionIsLabelledByItsKeys() {
        Function<String, String> labels = key -> key.toUpperCase(java.util.Locale.ROOT);
        var check = (PlaceholderExpression.Check)
                PlaceholderTokens.expressions("{{check(a == 1 || b)}}").getFirst();

        assertEquals("Bedingung mit: A, B", check.label(labels, DocumentLanguage.DE));
        assertEquals("condition on: A, B", check.label(labels, DocumentLanguage.EN));
    }

    /** Keys inside a formula are bare, may carry a format without blanks, and leave || to the operator. */
    @Test
    void formulaKeysAreBareWithAnOptionalFormat() {
        var formula = TemplateFormula.parse("member.birthDate|dd.MM.yyyy == \"01.06.2014\" || q.3||true");

        assertEquals(List.of("member.birthDate|dd.MM.yyyy", "q.3"), formula.references());
    }

    /** A printed German date reads as a day, so a condition can compare and count ages from it. */
    @Test
    void aPrintedDateReadsAsADay() {
        var text = "{{check(age(member.birthDate, \"11.12.2026\") >= 12 && member.birthDate < \"2015-01-01\")}}";

        assertEquals("☒", PlaceholderTokens.fill(text, Map.of("member.birthDate", "01.06.2014")));
        assertEquals("", PlaceholderTokens.fill(text, Map.of("member.birthDate", "01.06.2016")));
    }

    /** if prints its then where the condition holds, its otherwise where not, and nothing without one. */
    @Test
    void ifPicksItsText() {
        String text = "{{if(profile.16 == \"weiblich\", \"Sehr geehrte Frau\", concat(\"Hallo \", member.firstName))}}"
                + "|{{ if( member.age >= 18 , \"volljährig\" ) }}|";

        assertEquals(
                "Sehr geehrte Frau|volljährig|",
                PlaceholderTokens.fill(text, Map.of("profile.16", "Weiblich", "member.age", "18")));
        assertEquals(
                "Hallo Lena||", PlaceholderTokens.fill(text, Map.of("member.firstName", "Lena", "member.age", "17")));
        assertEquals(List.of("profile.16", "member.firstName", "member.age"), PlaceholderTokens.occurrences(text));
    }

    /** Commas and parentheses within quotes and nested functions stay inside their part. */
    @Test
    void ifSplitsOnlyAtItsOwnCommas() {
        String text = "{{if(in(a, \"x, y\", \"z)\"), join(\", \", b, c), \"(nein, sonst)\")}}";

        assertEquals("B, C", PlaceholderTokens.fill(text, Map.of("a", "x, y", "b", "B", "c", "C")));
        assertEquals("(nein, sonst)", PlaceholderTokens.fill(text, Map.of("a", "q")));
    }

    /** An if with too few or too many parts, or a part that cannot be read, is malformed. */
    @Test
    void anUnreadableIfIsMalformed() {
        for (String text : List.of("{{if(a)}}", "{{if(a, b, c, d)}}", "{{if(a ==, b)}}", "{{if(a, \"b)}}")) {
            assertTrue(PlaceholderTokens.expressions(text).getFirst() instanceof PlaceholderExpression.Malformed, text);
        }
    }

    /**
     * An if is missing only where the part it takes reads a key without a value; a missing value in its
     * condition sends it to its otherwise and is not reported.
     */
    @Test
    void anIfIsMissingOnlyWhereThePartItTakesIs() {
        var expressions = PlaceholderTokens.expressions(
                "{{if(g == \"w\", \"Frau\", \"Person\")}} {{if(h == \"x\", k, l)}} {{if(n, \"ja\")}}");

        assertEquals(
                List.of("if(h == \"x\", k, l)"),
                PlaceholderTokens.missing(List.of("g", "l", "n"), Map.of("h", "y", "k", "K"), expressions));
        assertEquals(List.of(), PlaceholderTokens.missing(List.of("l"), Map.of("h", "x", "k", "K"), expressions));
    }

    /** An if is labelled by the keys a person wrote. */
    @Test
    void anIfIsLabelledByItsKeys() {
        Function<String, String> labels = key -> key.toUpperCase(java.util.Locale.ROOT);
        var conditional =
                PlaceholderTokens.expressions("{{if(age(b) >= 18, a)}}").getFirst();

        assertEquals("wenn mit: B, A", conditional.label(labels, DocumentLanguage.DE));
        assertEquals(List.of("b", "a", "today"), conditional.keys());
    }

    /** Ages count to the day of the document, which a formula counting to today asks for as a key. */
    @Test
    void agesCountToTheDayOfTheDocument() {
        String text = "{{if(age(member.birthDate) >= 18, \"volljährig\", \"minderjährig\")}}";

        assertEquals(List.of("member.birthDate", "today"), PlaceholderTokens.occurrences(text));
        assertEquals(
                "minderjährig",
                PlaceholderTokens.fill(text, Map.of("member.birthDate", "12.12.2008", "today", "11.12.2026")));
        assertEquals(
                "volljährig",
                PlaceholderTokens.fill(text, Map.of("member.birthDate", "12.12.2008", "today", "12.12.2026")));
    }

    /** A date printed with its time, as an appointment's start is, still reads as its day. */
    @Test
    void anAppointmentStartReadsAsItsDay() {
        String text = "{{if(age(member.birthDate, event.start) < 18, \"Einverständnis der Eltern\")}}";

        assertEquals(
                "Einverständnis der Eltern",
                PlaceholderTokens.fill(
                        text, Map.of("member.birthDate", "12.12.2008", "event.start", "11.12.2026 18:00")));
        assertEquals(
                "",
                PlaceholderTokens.fill(
                        text, Map.of("member.birthDate", "11.12.2008", "event.start", "11.12.2026 18:00")));
    }

    /** An empty value takes the blank after it along, so neither a leading nor a double blank is left. */
    @Test
    void anEmptyValueTakesTheBlankAfterItAlong() {
        String text = "{{member.pronoun.salutation}} {{member.lastName}}, liebe {{a}} {{b}} Grüße";

        assertEquals("Weber, liebe Grüße", PlaceholderTokens.fill(text, Map.of("member.lastName", "Weber")));
        assertEquals(
                "Frau Weber, liebe X Y Grüße",
                PlaceholderTokens.fill(
                        text,
                        Map.of("member.pronoun.salutation", "Frau", "member.lastName", "Weber", "a", "X", "b", "Y")));
        assertEquals("Hallo{{x(}} da", PlaceholderTokens.fill("Hallo{{x(}} da", Map.of()));
        assertEquals("Liebe\nWeber", PlaceholderTokens.fill("Liebe\n{{s}} {{n}}", Map.of("n", "Weber")));
    }
}
