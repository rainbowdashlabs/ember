/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.util.formula.Formula;
import dev.chojo.ember.util.formula.ReferenceSyntax;

import java.util.regex.Pattern;

/**
 * How a template writes a formula: placeholders as their bare keys, such as
 * {@code member.gender != "weiblich" && member.gender != "männlich"}, the same keys the functions
 * {@code coalesce} and {@code join} take.
 *
 * <p>A key may carry a format after a bar, written without blanks, such as {@code member.birthDate|long}. A
 * format with blanks or one of {@code , ( ) " = ! < > & ? : + * /} in it only works outside a formula. A
 * value a formula reads is the value as the document prints it.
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

    /**
     * @param source a formula as a template writes it
     * @return the formula
     * @throws dev.chojo.ember.util.formula.FormulaException where it cannot be read
     */
    public static Formula parse(String source) {
        return Formula.parse(source, KEYS);
    }
}
