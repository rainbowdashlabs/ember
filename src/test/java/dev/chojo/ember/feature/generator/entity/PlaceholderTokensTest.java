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
    void functionsAreReadWithTheirKeysFormatsAndSeparator() {
        assertEquals(
                List.of(
                        new PlaceholderExpression.Coalesce(List.of("member.calledName", "member.firstName")),
                        new PlaceholderExpression.Join(
                                ", ", List.of("station.address", "member.birthDate|long", "today|TT.MM.JJJJ")),
                        new PlaceholderExpression.Key("member.lastName")),
                PlaceholderTokens.expressions("{{ coalesce( member.calledName ,member.firstName ) }}"
                        + "{{join(\", \", station.address, member.birthDate| long , today | TT.MM.JJJJ)}}"
                        + "{{member.lastName}}"));
        assertEquals(
                List.of("member.calledName", "member.firstName", "member.lastName"),
                List.copyOf(PlaceholderTokens.keysIn(
                        "{{member.calledName}} {{coalesce(member.calledName, member.firstName, member.lastName)}}")));
    }

    @Test
    void aSeparatorEscapesQuotesAndBackslashesAndItsTokenReadsBack() {
        var join =
                PlaceholderTokens.expressions("{{join(\" \\\"\\\\ \", a, b)}}").getFirst();

        assertEquals(new PlaceholderExpression.Join(" \"\\ ", List.of("a", "b")), join);
        assertEquals("join(\" \\\"\\\\ \", a, b)", join.token());
        assertEquals(join, PlaceholderTokens.ofToken(join.token()));
        assertEquals(new PlaceholderExpression.Key("member.firstName"), PlaceholderTokens.ofToken("member.firstName"));
    }

    @Test
    void aFunctionWrittenWronglyIsMalformedUpToTheNextClosingBraces() {
        for (String written : List.of(
                "{{coalesce(a)}}",
                "{{join(a, b)}}",
                "{{join(\" \", a)}}",
                "{{Coalesce(a, b)}}",
                "{{first(a, b)}}",
                "{{coalesce(a, \"b\")}}",
                "{{join(\" , a, b)}}",
                "{{join(\"\\x\", a, b)}}",
                "{{coalesce(a b)}}",
                "{{coalesce(a, b|)}}",
                "{{coalesce(a, b) x}}")) {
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

        assertEquals(
                "erstes von: A, B",
                new PlaceholderExpression.Coalesce(List.of("a", "b")).label(labels, DocumentLanguage.DE));
        assertEquals(
                "verbunden mit „ / “: A, B",
                new PlaceholderExpression.Join(" / ", List.of("a", "b")).label(labels, DocumentLanguage.DE));
        assertEquals(
                "first of: A, B",
                new PlaceholderExpression.Coalesce(List.of("a", "b")).label(labels, DocumentLanguage.EN));
    }
}
