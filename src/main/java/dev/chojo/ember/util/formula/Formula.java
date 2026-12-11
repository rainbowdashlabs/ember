/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * A formula as written, read once and evaluated as often as needed.
 *
 * <p>It knows {@code + - * /}, the comparisons {@code == != < > <= >=}, {@code && || !},
 * {@code condition ? then : otherwise}, parentheses, numbers, texts in double quotes ({@code \"} and
 * {@code \\} escaped), {@code true}, {@code false}, the functions of {@link FormulaFunction} and
 * references in the caller's {@link ReferenceSyntax}. What counts as empty, how values compare and what
 * holds as a condition is set out in {@link Value} and {@link Comparisons}.
 */
public final class Formula {
    private final String source;
    private final Expression root;
    private final Map<String, Integer> references;
    private final boolean countsToToday;

    private Formula(String source, Expression root, Map<String, Integer> references, boolean countsToToday) {
        this.source = source;
        this.root = root;
        this.references = references;
        this.countsToToday = countsToToday;
    }

    /**
     * @param source the formula as written
     * @param syntax how the caller writes references
     * @return the formula
     * @throws FormulaException where it cannot be read, with the place and the reason
     */
    public static Formula parse(String source, ReferenceSyntax syntax) {
        var parsed = Parser.parse(Lexer.tokens(source, syntax));
        return new Formula(source, parsed.root(), parsed.references(), parsed.countsToToday());
    }

    /**
     * Reads a formula and checks that it refers only to references the caller knows.
     *
     * @param source the formula as written
     * @param syntax how the caller writes references
     * @param known  whether a name is a reference the caller can look up
     * @return the formula
     * @throws FormulaException where it cannot be read or refers to an unknown reference
     */
    public static Formula parse(String source, ReferenceSyntax syntax, Predicate<String> known) {
        var formula = parse(source, syntax);
        formula.references.forEach((name, position) -> {
            if (!known.test(name)) throw new FormulaException(FormulaError.UNKNOWN_REFERENCE, position, name);
        });
        return formula;
    }

    /** @return the formula as written */
    public String source() {
        return source;
    }

    /** @return the names of the references it reads, each once, in the order written */
    public List<String> references() {
        return List.copyOf(references.keySet());
    }

    /**
     * @return whether it counts a span to the day it is evaluated on ({@link Evaluation#today()}), as
     *     {@code age(date)} does, so a caller knows to hand that day over
     */
    public boolean countsToToday() {
        return countsToToday;
    }

    /**
     * @param evaluation what to evaluate it against
     * @return what it comes to; never throws, a value of the wrong kind reads as missing
     */
    public Value evaluate(Evaluation evaluation) {
        return root.evaluate(evaluation);
    }
}
