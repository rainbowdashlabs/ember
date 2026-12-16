/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The shape check of a bank identifier code (ISO 9362): four letters for the bank, two for the country, two
 * letters or digits for the place and optionally three for the branch.
 */
public final class Bic {
    private static final Pattern SHAPE = Pattern.compile("[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?");

    private Bic() {}

    /**
     * Checks an optional BIC as entered.
     *
     * @param typed the text entered, or null
     * @return the BIC in upper case without spaces, null when nothing was entered
     */
    public static @Nullable String checked(@Nullable String typed) {
        if (typed == null || typed.isBlank()) return null;
        return parse(typed).orElseThrow(FinanceRefusal.BIC_NOT_VALID::raise);
    }

    /**
     * Reads a BIC as somebody typed it, with or without spaces and in any case.
     *
     * @param typed the text entered
     * @return the BIC in upper case without spaces, empty when the text is not shaped like one
     */
    public static Optional<String> parse(String typed) {
        String compact = typed.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        return SHAPE.matcher(compact).matches() ? Optional.of(compact) : Optional.empty();
    }
}
