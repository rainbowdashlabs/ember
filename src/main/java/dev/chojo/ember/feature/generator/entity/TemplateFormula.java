/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.util.formula.Evaluation;
import dev.chojo.ember.util.formula.Formula;
import dev.chojo.ember.util.formula.ReferenceSyntax;
import dev.chojo.ember.util.formula.Value;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * How a template writes a formula: placeholders as their bare keys, such as
 * {@code member.gender != "weiblich" && member.gender != "männlich"}, the same keys the functions
 * {@code coalesce} and {@code join} take.
 *
 * <p>A key may carry a format after a bar, written without blanks, such as {@code member.birthDate|long}. A
 * format with blanks or one of {@code , ( ) " = ! < > & ? : + * /} in it only works outside a formula. A
 * value a formula reads is the value as the document prints it.
 *
 * <p>A formula that counts to today, as {@code age(member.birthDate)} does, counts to the day of the
 * document, which it reads as the placeholder {@code today}; that key is added to the keys it needs.
 */
public final class TemplateFormula {
    /** A key, starting with a letter, and its format after a bar where it has one. */
    private static final Pattern KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_.]*(?:\\|[^\\s{}|\"\\\\,()=!<>&?:+*/]+)?");

    /** The keys of a template, written bare. */
    public static final ReferenceSyntax KEYS = new ReferenceSyntax() {
        @Override
        public int lengthAt(String formula, int position) {
            var matcher = KEY.matcher(formula).region(position, formula.length());
            return matcher.lookingAt() ? matcher.end() - position : 0;
        }

        @Override
        public String nameOf(String written) {
            return written;
        }
    };

    private TemplateFormula() {}

    /** The key of the day a document is made on, which ages are counted to. */
    public static final String TODAY = BuiltInPlaceholder.TODAY.key();

    /**
     * @param formulas the formulas of one placeholder, null for one left out
     * @return the keys they read, each once in the order written, and {@link #TODAY} where one counts to it
     */
    public static List<String> keysOf(@Nullable Formula... formulas) {
        var keys = new LinkedHashSet<String>();
        boolean today = false;
        for (var formula : Arrays.stream(formulas).filter(Objects::nonNull).toList()) {
            keys.addAll(formula.references());
            today |= formula.countsToToday();
        }
        if (today) keys.add(TODAY);
        return List.copyOf(keys);
    }

    /**
     * @param keys the keys of a placeholder
     * @return the keys a person wrote, without {@link #TODAY} where only counting to it brought it in
     */
    public static List<String> written(List<String> keys) {
        return keys.stream().filter(key -> !key.equals(TODAY)).toList();
    }

    /**
     * @param valueOf the value of a key, or null where it has none
     * @return what a formula of a template is evaluated against: the values as printed, and the day of the
     *     document as today, or the server's day where the document holds none
     */
    public static Evaluation evaluation(Function<String, @Nullable String> valueOf) {
        var today = Value.of(valueOf.apply(TODAY)).date().orElseGet(LocalDate::now);
        return new Evaluation(key -> Value.of(valueOf.apply(key)), today, false);
    }

    /**
     * @param source a formula as a template writes it
     * @return the formula
     * @throws dev.chojo.ember.util.formula.FormulaException where it cannot be read
     */
    public static Formula parse(String source) {
        return Formula.parse(source, KEYS);
    }
}
