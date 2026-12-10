/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.iban4j.Iban4jException;
import org.iban4j.IbanUtil;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * An international bank account number that passed its checksum.
 *
 * <p>The check is the one every IBAN carries (ISO 13616, modulo 97) together with the length and shape its
 * country prescribes, for the countries the IBAN registry knows: it catches a mistyped, swapped or missing
 * digit, not an account that does not exist. The value is kept in its electronic form, upper case without
 * spaces, and {@link #grouped()} gives the printed form in blocks of four.
 *
 * @param value the IBAN in upper case, without spaces
 */
public record Iban(String value) {
    private static final Pattern SHAPE = Pattern.compile("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}");

    /**
     * Reads an IBAN as somebody typed it, with or without spaces and in any case.
     *
     * @param typed the text entered
     * @return the IBAN, empty when the text is not one or its checksum fails
     */
    public static Optional<Iban> parse(String typed) {
        String compact = typed.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        if (!SHAPE.matcher(compact).matches() || !checksumHolds(compact)) return Optional.empty();
        return Optional.of(new Iban(compact));
    }

    /**
     * The IBAN in blocks of four, the way it is printed.
     *
     * @return the grouped text
     */
    public String grouped() {
        var out = new StringBuilder();
        for (int i = 0; i < value.length(); i += 4) {
            if (i > 0) out.append(' ');
            out.append(value, i, Math.min(i + 4, value.length()));
        }
        return out.toString();
    }

    private static boolean checksumHolds(String compact) {
        try {
            IbanUtil.validate(compact);
            return true;
        } catch (Iban4jException e) {
            return false;
        }
    }
}
