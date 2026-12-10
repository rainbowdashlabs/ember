/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What one placeholder of a template stands for: a single value, or a function of several.
 *
 * <p>A key ({@code {{member.firstName}}}, {@code {{member.birthDate|long}}}) stands for its value.
 * {@code {{coalesce(a, b)}}} stands for the first of its values that is there, and
 * {@code {{join(" ", a, b)}}} for those of its values that are there, joined by the text in quotes, so no
 * separator is left over where a value is not. A value that is there but empty counts as not there for
 * either function.
 *
 * <p>Every expression has a token, the one spelling of it a filled document looks it up by: the key
 * itself, or the function written with one space after each comma. A function is missing only where it
 * fills in nothing while one of its values is missing ({@link PlaceholderTokens#missing}).
 *
 * <p>A text between double braces that reads like a function but is not one of them is {@link Malformed};
 * it fills nothing and a template holding one is refused.
 */
public sealed interface PlaceholderExpression {

    /** @return the spelling a filled document looks the expression up by */
    String token();

    /** @return the keys it reads, a date with its format, in the order written */
    List<String> keys();

    /**
     * @param valueOf the value of a key, or null where it has none
     * @return the value it fills in, or empty where it has none
     */
    Optional<String> valueIn(Function<String, @Nullable String> valueOf);

    /**
     * @param labelOf  the words a key is shown by
     * @param language the language of those words
     * @return the words the expression is shown by where it has no value
     */
    String label(Function<String, String> labelOf, DocumentLanguage language);

    /**
     * A single value.
     *
     * @param written the key as the template writes it, a date with its format after a bar
     */
    record Key(String written) implements PlaceholderExpression {
        @Override
        public String token() {
            return written;
        }

        @Override
        public List<String> keys() {
            return List.of(written);
        }

        @Override
        public Optional<String> valueIn(Function<String, @Nullable String> valueOf) {
            return Optional.ofNullable(valueOf.apply(written));
        }

        @Override
        public String label(Function<String, String> labelOf, DocumentLanguage language) {
            return labelOf.apply(written);
        }
    }

    /**
     * The first of several values that is there.
     *
     * @param keys the keys, at least two
     */
    record Coalesce(List<String> keys) implements PlaceholderExpression {
        /** How the function is written. */
        public static final String NAME = "coalesce";

        @Override
        public String token() {
            return NAME + "(" + String.join(", ", keys) + ")";
        }

        @Override
        public Optional<String> valueIn(Function<String, @Nullable String> valueOf) {
            return present(keys, valueOf).stream().findFirst();
        }

        @Override
        public String label(Function<String, String> labelOf, DocumentLanguage language) {
            return language.pick("erstes von: ", "first of: ") + labels(keys, labelOf);
        }
    }

    /**
     * The values that are there, joined.
     *
     * @param separator what stands between two values
     * @param keys      the keys, at least two
     */
    record Join(String separator, List<String> keys) implements PlaceholderExpression {
        /** How the function is written. */
        public static final String NAME = "join";

        @Override
        public String token() {
            return NAME + "(" + quoted(separator) + ", " + String.join(", ", keys) + ")";
        }

        @Override
        public Optional<String> valueIn(Function<String, @Nullable String> valueOf) {
            var present = present(keys, valueOf);
            return present.isEmpty() ? Optional.empty() : Optional.of(String.join(separator, present));
        }

        @Override
        public String label(Function<String, String> labelOf, DocumentLanguage language) {
            return language.pick("verbunden mit „" + separator + "“: ", "joined with “" + separator + "”: ")
                    + labels(keys, labelOf);
        }

        private static String quoted(String text) {
            return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
    }

    /**
     * A text between double braces that starts like a function but is none that can be filled.
     *
     * @param raw the text as written, braces included
     */
    record Malformed(String raw) implements PlaceholderExpression {
        @Override
        public String token() {
            return raw;
        }

        @Override
        public List<String> keys() {
            return List.of();
        }

        @Override
        public Optional<String> valueIn(Function<String, @Nullable String> valueOf) {
            return Optional.empty();
        }

        @Override
        public String label(Function<String, String> labelOf, DocumentLanguage language) {
            return raw;
        }
    }

    private static List<String> present(List<String> keys, Function<String, @Nullable String> valueOf) {
        return keys.stream()
                .map(valueOf)
                .filter(value -> value != null && !value.isBlank())
                .map(String::valueOf)
                .toList();
    }

    private static String labels(List<String> keys, Function<String, String> labelOf) {
        return keys.stream().map(labelOf).collect(Collectors.joining(", "));
    }
}
