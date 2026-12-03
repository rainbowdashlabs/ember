/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.DocumentLanguage;

import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

/**
 * Amounts of euro as a finance document prints them: in figures with the currency, and in words, as a donation
 * receipt has to state the amount. Amounts are whole euro cents and never below zero.
 */
public final class EuroAmounts {
    private static final String[] GERMAN_ONES = {
        "",
        "ein",
        "zwei",
        "drei",
        "vier",
        "fünf",
        "sechs",
        "sieben",
        "acht",
        "neun",
        "zehn",
        "elf",
        "zwölf",
        "dreizehn",
        "vierzehn",
        "fünfzehn",
        "sechzehn",
        "siebzehn",
        "achtzehn",
        "neunzehn"
    };
    private static final String[] GERMAN_TENS = {
        "", "", "zwanzig", "dreißig", "vierzig", "fünfzig", "sechzig", "siebzig", "achtzig", "neunzig"
    };
    private static final String[] ENGLISH_ONES = {
        "",
        "one",
        "two",
        "three",
        "four",
        "five",
        "six",
        "seven",
        "eight",
        "nine",
        "ten",
        "eleven",
        "twelve",
        "thirteen",
        "fourteen",
        "fifteen",
        "sixteen",
        "seventeen",
        "eighteen",
        "nineteen"
    };
    private static final String[] ENGLISH_TENS = {
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    };

    private EuroAmounts() {}

    /**
     * An amount in figures, such as {@code 1.234,50 €} in German and {@code €1,234.50} in English.
     *
     * @param cents    the amount in euro cents
     * @param language the language the document is written in
     * @return the amount as printed
     */
    public static String figures(long cents, DocumentLanguage language) {
        var locale = language == DocumentLanguage.EN ? Locale.UK : Locale.GERMANY;
        var format = NumberFormat.getCurrencyInstance(locale);
        format.setCurrency(Currency.getInstance("EUR"));
        return format.format(cents / 100.0).replace(' ', ' ');
    }

    /**
     * An amount in words, such as {@code einhundertzwanzig Euro und fünfzig Cent}.
     *
     * @param cents    the amount in euro cents
     * @param language the language the document is written in
     * @return the amount in words
     */
    public static String words(long cents, DocumentLanguage language) {
        long euros = cents / 100;
        int rest = (int) (cents % 100);
        return language == DocumentLanguage.EN ? english(euros, rest) : german(euros, rest);
    }

    private static String german(long euros, int rest) {
        String whole = euros == 0 ? "null" : euros == 1 ? "ein" : germanNumber(euros);
        String text = whole + " Euro";
        if (rest == 0) return text;
        return text + " und " + (rest == 1 ? "ein" : germanNumber(rest)) + " Cent";
    }

    private static String germanNumber(long number) {
        if (number >= 1_000_000) {
            long millions = number / 1_000_000;
            String head = millions == 1 ? "eine Million" : germanBelowThousand((int) millions) + " Millionen";
            long tail = number % 1_000_000;
            return tail == 0 ? head : head + " " + germanNumber(tail);
        }
        if (number >= 1000) {
            long tail = number % 1000;
            return germanBelowThousand((int) (number / 1000)) + "tausend" + (tail == 0 ? "" : germanFinal(tail));
        }
        return germanFinal(number);
    }

    private static String germanFinal(long number) {
        String words = germanBelowThousand((int) number);
        return number % 100 == 1 ? words + "s" : words;
    }

    private static String germanBelowThousand(int number) {
        int hundreds = number / 100;
        int tail = number % 100;
        String head = hundreds == 0 ? "" : GERMAN_ONES[hundreds] + "hundert";
        if (tail == 0) return head;
        if (tail < 20) return head + GERMAN_ONES[tail];
        int ones = tail % 10;
        String tens = GERMAN_TENS[tail / 10];
        return head + (ones == 0 ? tens : GERMAN_ONES[ones] + "und" + tens);
    }

    private static String english(long euros, int rest) {
        String text = (euros == 0 ? "zero" : englishNumber(euros)) + (euros == 1 ? " euro" : " euros");
        if (rest == 0) return text;
        return text + " and " + englishNumber(rest) + (rest == 1 ? " cent" : " cents");
    }

    private static String englishNumber(long number) {
        if (number >= 1_000_000) {
            long tail = number % 1_000_000;
            String head = englishNumber(number / 1_000_000) + " million";
            return tail == 0 ? head : head + " " + englishNumber(tail);
        }
        if (number >= 1000) {
            long tail = number % 1000;
            String head = englishBelowThousand((int) (number / 1000)) + " thousand";
            return tail == 0 ? head : head + " " + englishBelowThousand((int) tail);
        }
        return englishBelowThousand((int) number);
    }

    private static String englishBelowThousand(int number) {
        int hundreds = number / 100;
        int tail = number % 100;
        var words = new StringBuilder();
        if (hundreds > 0) words.append(ENGLISH_ONES[hundreds]).append(" hundred");
        if (tail == 0) return words.toString();
        if (!words.isEmpty()) words.append(' ');
        if (tail < 20) return words.append(ENGLISH_ONES[tail]).toString();
        words.append(ENGLISH_TENS[tail / 10]);
        if (tail % 10 != 0) words.append('-').append(ENGLISH_ONES[tail % 10]);
        return words.toString();
    }
}
