/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import dev.chojo.ember.util.YesWords;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

/**
 * What a formula or a part of it comes to: a text, a number, a truth value or nothing.
 *
 * <p>A text is never empty: a value that is missing, empty or only whitespace is {@link Missing}, so one
 * check is enough to learn whether a field holds anything ({@link #of(String)}). A number is always
 * finite: a result too large to hold is {@link Missing} as well ({@link #number(double)}).
 */
public sealed interface Value {

    /** The decimal number a text reads as, with a point or a comma. */
    Pattern NUMBER = Pattern.compile("-?\\d+([.,]\\d+)?");

    /** A day as an ISO date, alone or followed by a time. */
    Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}(T.*)?");

    /**
     * A day as a German date prints it, such as {@code 1.6.2014} or {@code 01.06.2014}, alone or followed by a
     * time, such as {@code 11.12.2026 18:00}.
     */
    Pattern GERMAN_DATE = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})(\\s+\\d{1,2}:\\d{2}(:\\d{2})?)?");

    /**
     * @param text a value as it is stored or written, or null where there is none
     * @return the text, or {@link Missing} where it is null, empty or only whitespace
     */
    static Value of(@Nullable String text) {
        if (text == null || text.isBlank()) return Missing.INSTANCE;
        return new Text(text);
    }

    /**
     * @param value a number
     * @return the number, or {@link Missing} where it is too large to hold or no number at all
     */
    static Value number(double value) {
        return Double.isFinite(value) ? new Number(value) : Missing.INSTANCE;
    }

    /** @return whether there is no value */
    default boolean missing() {
        return this instanceof Missing;
    }

    /**
     * Whether the value counts as true where a condition is expected: a true truth value, a number other
     * than zero, a text that reads as a number other than zero, any other text that means yes
     * ({@link YesWords}); nothing counts as false.
     *
     * @return whether it holds
     */
    boolean holds();

    /** @return the number the value reads as, or empty where it reads as none */
    OptionalDouble number();

    /** @return the day the value reads as, written as an ISO or a German date, or empty where it is none */
    default Optional<LocalDate> date() {
        return Optional.empty();
    }

    /** @return the value as it is printed, or empty where there is none */
    Optional<String> text();

    /**
     * A text.
     *
     * @param value the text, never blank
     */
    record Text(String value) implements Value {
        @Override
        public boolean holds() {
            var asNumber = number();
            if (asNumber.isPresent()) return asNumber.getAsDouble() != 0;
            return YesWords.saysYes(value);
        }

        @Override
        public OptionalDouble number() {
            String stripped = value.strip();
            if (!NUMBER.matcher(stripped).matches()) return OptionalDouble.empty();
            return OptionalDouble.of(Double.parseDouble(stripped.replace(',', '.')));
        }

        @Override
        public Optional<LocalDate> date() {
            String stripped = value.strip();
            try {
                if (DATE.matcher(stripped).matches()) return Optional.of(LocalDate.parse(stripped.substring(0, 10)));
                var german = GERMAN_DATE.matcher(stripped);
                if (german.matches()) {
                    return Optional.of(LocalDate.of(
                            Integer.parseInt(german.group(3)),
                            Integer.parseInt(german.group(2)),
                            Integer.parseInt(german.group(1))));
                }
                return Optional.empty();
            } catch (DateTimeException e) {
                return Optional.empty();
            }
        }

        @Override
        public Optional<String> text() {
            return Optional.of(value);
        }
    }

    /**
     * A text put together by {@code +}, which stays a text even where it reads like a number, such as
     * {@code "12 "} on its way to {@code "12 34"}, so a further {@code +} joins it rather than adding to it.
     *
     * @param value the text, never blank
     */
    record Joined(String value) implements Value {
        /**
         * @param text a text put together, or a blank one
         * @return the text, or {@link Missing} where it is blank
         */
        static Value of(String text) {
            return text.isBlank() ? Missing.INSTANCE : new Joined(text);
        }

        @Override
        public boolean holds() {
            return YesWords.saysYes(value);
        }

        @Override
        public OptionalDouble number() {
            return OptionalDouble.empty();
        }

        @Override
        public Optional<String> text() {
            return Optional.of(value);
        }
    }

    /**
     * A number, finite where it is made through {@link Value#number(double)}.
     *
     * @param value the number
     */
    record Number(double value) implements Value {
        @Override
        public boolean holds() {
            return value != 0;
        }

        private static final double LONG_EXACT = 1e15;

        @Override
        public OptionalDouble number() {
            return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
        }

        @Override
        public Optional<String> text() {
            if (!Double.isFinite(value)) return Optional.empty();
            if (value == Math.rint(value) && Math.abs(value) < LONG_EXACT)
                return Optional.of(Long.toString((long) value));
            return Optional.of(BigDecimal.valueOf(value).stripTrailingZeros().toPlainString());
        }
    }

    /**
     * A truth value, which counts as one or zero where a number is expected.
     *
     * @param value the truth value
     */
    record Bool(boolean value) implements Value {
        /** True. */
        public static final Bool TRUE = new Bool(true);
        /** False. */
        public static final Bool FALSE = new Bool(false);

        /**
         * @param value a truth value
         * @return the one constant for it
         */
        public static Bool of(boolean value) {
            return value ? TRUE : FALSE;
        }

        @Override
        public boolean holds() {
            return value;
        }

        @Override
        public OptionalDouble number() {
            return OptionalDouble.of(value ? 1 : 0);
        }

        @Override
        public Optional<String> text() {
            return Optional.of(Boolean.toString(value));
        }
    }

    /** No value: a field nobody filled in, an empty text, a date that is not one. */
    enum Missing implements Value {
        /** The one missing value. */
        INSTANCE;

        @Override
        public boolean holds() {
            return false;
        }

        @Override
        public OptionalDouble number() {
            return OptionalDouble.empty();
        }

        @Override
        public Optional<String> text() {
            return Optional.empty();
        }
    }
}
