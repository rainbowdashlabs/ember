/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * The short reference a payment carries in its purpose, so a bank statement line is matched to what it pays whatever
 * the payer's name: a letter for the kind of payment, five characters and a check character, such as {@code B7K3F9Q}.
 *
 * <p>The characters leave out those read alike ({@code 0} and {@code O}, {@code 1}, {@code I} and {@code L}), and
 * the check character catches one mistyped character and two swapped ones. A reference is found in a purpose
 * whatever the case and the spaces or dashes a payer put in.
 */
public final class PaymentReference {
    /** The kind letter of dues and payment requests. */
    public static final char DUES = 'B';

    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int BODY = 5;
    private static final int LENGTH = BODY + 2;

    private PaymentReference() {}

    /**
     * Draws a new reference.
     *
     * @param kind   the kind letter, one of the alphabet
     * @param random where the characters come from
     * @return the reference
     */
    public static String draw(char kind, RandomGenerator random) {
        var reference = new StringBuilder(LENGTH).append(kind);
        for (int i = 0; i < BODY; i++) reference.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return reference.append(checkOf(reference)).toString();
    }

    /**
     * Whether a text is a reference whose check character fits.
     *
     * @param text the text, already without spaces
     * @return true for a well-formed reference
     */
    public static boolean valid(String text) {
        if (text.length() != LENGTH) return false;
        for (int i = 0; i < LENGTH; i++) {
            if (ALPHABET.indexOf(text.charAt(i)) < 0) return false;
        }
        return checkOf(text.substring(0, LENGTH - 1)) == text.charAt(LENGTH - 1);
    }

    /**
     * The references a purpose may carry: every run of characters that reads as a well-formed reference once case,
     * spaces and punctuation are put aside.
     *
     * @param purpose the purpose of a statement line
     * @return the references found, in the order they appear, none for an empty purpose
     */
    public static List<String> foundIn(@Nullable String purpose) {
        if (purpose == null) return List.of();
        String plain = purpose.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        var found = new LinkedHashSet<String>();
        for (int start = 0; start + LENGTH <= plain.length(); start++) {
            String candidate = plain.substring(start, start + LENGTH);
            if (valid(candidate)) found.add(candidate);
        }
        return List.copyOf(found);
    }

    private static char checkOf(CharSequence body) {
        int sum = 0;
        for (int i = 0; i < body.length(); i++) sum += (i + 1) * ALPHABET.indexOf(body.charAt(i));
        return ALPHABET.charAt(sum % ALPHABET.length());
    }
}
