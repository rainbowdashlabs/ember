/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Amounts in words as a donation receipt states them, in German and in English, from a single cent up to the
 * highest amount a finance document takes.
 */
class EuroAmountsTest {
    private static final long HIGHEST = 99_999_999_999L;

    /** German amounts join their parts into one word below a million, with the forms used for amounts. */
    @Test
    void germanWords() {
        assertEquals("ein Euro", german(100));
        assertEquals("null Euro und ein Cent", german(1));
        assertEquals("einhunderteins Euro", german(10_100));
        assertEquals("eintausendeins Euro", german(100_100));
        assertEquals("einundzwanzigtausend Euro", german(2_100_000));
        assertEquals("eine Million Euro", german(100_000_000));
        assertEquals("zwei Millionen eins Euro", german(200_000_100));
        assertEquals(
                "neunhundertneunundneunzig Millionen neunhundertneunundneunzigtausendneunhundertneunundneunzig Euro"
                        + " und neunundneunzig Cent",
                german(HIGHEST));
    }

    /** English amounts separate their parts and count euros and cents in the plural from two on. */
    @Test
    void englishWords() {
        assertEquals("one euro", english(100));
        assertEquals("zero euros and one cent", english(1));
        assertEquals("one hundred one euros", english(10_100));
        assertEquals("one thousand one euros", english(100_100));
        assertEquals("twenty-one thousand euros", english(2_100_000));
        assertEquals("one million euros", english(100_000_000));
        assertEquals("two million one euros", english(200_000_100));
        assertEquals(
                "nine hundred ninety-nine million nine hundred ninety-nine thousand nine hundred ninety-nine euros"
                        + " and ninety-nine cents",
                english(HIGHEST));
    }

    /** The figures keep every cent of the highest amount. */
    @Test
    void figuresOfTheHighestAmount() {
        assertEquals("€999,999,999.99", EuroAmounts.figures(HIGHEST, DocumentLanguage.EN));
        assertEquals("€0.01", EuroAmounts.figures(1, DocumentLanguage.EN));
    }

    private static String german(long cents) {
        return EuroAmounts.words(cents, DocumentLanguage.DE);
    }

    private static String english(long cents) {
        return EuroAmounts.words(cents, DocumentLanguage.EN);
    }
}
