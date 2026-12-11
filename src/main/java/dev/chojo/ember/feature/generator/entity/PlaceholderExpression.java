/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.util.formula.Formula;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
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
 * <p>{@code {{if(condition, then, otherwise)}}} prints one of two texts by a condition ({@link If}).
 *
 * <p>{@link Check} is how the condition of a check field stands among the texts of a template, so its keys are
 * resolved, checked and reported missing like any other. The editor does not offer it; written into a text by
 * hand it prints a ticked box where it holds and nothing otherwise. A preview without a member leaves it
 * empty instead of showing its label, so a box with a condition is not drawn as ticked.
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
     * Whether the keys without a value leave the expression short, so that filling in nothing counts as
     * missing: one of them for a function of values.
     *
     * @param missing whether a key has no value
     * @param valueOf the value of a key, or null where it has none
     * @return whether it lacks what it needs
     */
    default boolean lacks(Predicate<String> missing, Function<String, @Nullable String> valueOf) {
        return keys().stream().anyMatch(missing);
    }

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
     * The condition of a check field or a check box, written {@code check(formula)}: ticked where the formula
     * holds ({@link TemplateFormula}). It is missing where it does not hold while none of its keys has a
     * value, so a box left empty for want of the answer it asks about shows that answer as missing, while a
     * condition that falls back from one value to another is not missing for the first alone.
     *
     * @param formula the condition
     */
    record Check(Formula formula) implements PlaceholderExpression {
        /** How the condition is written among the texts of a template. */
        public static final String NAME = "check";

        /** What a condition that holds fills in, a ticked box. */
        public static final String TICKED = "☒";

        /**
         * @param condition a condition as a template writes it
         * @return the text that stands for it among the texts of a template
         */
        public static String placeholder(String condition) {
            return "{{" + NAME + "(" + condition + ")}}";
        }

        @Override
        public String token() {
            return NAME + "(" + formula.source() + ")";
        }

        @Override
        public List<String> keys() {
            return TemplateFormula.keysOf(formula);
        }

        @Override
        public Optional<String> valueIn(Function<String, @Nullable String> valueOf) {
            boolean holds =
                    formula.evaluate(TemplateFormula.evaluation(valueOf)).holds();
            return holds ? Optional.of(TICKED) : Optional.empty();
        }

        @Override
        public String label(Function<String, String> labelOf, DocumentLanguage language) {
            return language.pick("Bedingung mit: ", "condition on: ")
                    + labels(TemplateFormula.written(keys()), labelOf);
        }

        @Override
        public boolean lacks(Predicate<String> missing, Function<String, @Nullable String> valueOf) {
            var written = TemplateFormula.written(keys());
            return !written.isEmpty() && written.stream().allMatch(missing);
        }
    }

    /**
     * A text that depends on a condition, written {@code if(condition, then)} or
     * {@code if(condition, then, otherwise)}: what {@code then} fills in where the condition holds, what
     * {@code otherwise} fills in where it does not, and nothing without an otherwise. Each part is a formula
     * ({@link TemplateFormula}), such as a text in quotes, a key or a function.
     *
     * <p>A missing value in the condition only makes it not hold, so it is not reported. The expression is
     * missing where the part it takes reads a key that has no value, as a key placed there on its own would
     * be.
     *
     * @param source    the arguments as written, between the parentheses
     * @param condition what decides
     * @param then      what it fills in where the condition holds
     * @param otherwise what it fills in where it does not, or null for nothing
     */
    record If(
            String source,
            Formula condition,
            Formula then,
            @Nullable Formula otherwise) implements PlaceholderExpression {
        /** How the function is written. */
        public static final String NAME = "if";

        @Override
        public String token() {
            return NAME + "(" + source + ")";
        }

        @Override
        public List<String> keys() {
            return TemplateFormula.keysOf(condition, then, otherwise);
        }

        @Override
        public Optional<String> valueIn(Function<String, @Nullable String> valueOf) {
            var evaluation = TemplateFormula.evaluation(valueOf);
            var taken = condition.evaluate(evaluation).holds() ? then : otherwise;
            return taken == null ? Optional.empty() : taken.evaluate(evaluation).text();
        }

        @Override
        public String label(Function<String, String> labelOf, DocumentLanguage language) {
            return language.pick("wenn mit: ", "if on: ") + labels(TemplateFormula.written(keys()), labelOf);
        }

        @Override
        public boolean lacks(Predicate<String> missing, Function<String, @Nullable String> valueOf) {
            var taken = condition.evaluate(TemplateFormula.evaluation(valueOf)).holds() ? then : otherwise;
            return taken != null && taken.references().stream().anyMatch(missing);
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
