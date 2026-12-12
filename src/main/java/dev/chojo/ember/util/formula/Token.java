/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

/**
 * One piece of a formula as the lexer cuts it.
 *
 * <p>Every token knows where it starts, so an error can show the place.
 */
sealed interface Token {

    /** @return the index in the formula where the token starts */
    int position();

    /**
     * A number written out.
     *
     * @param value    the number
     * @param position where it starts
     */
    record NumberLiteral(double value, int position) implements Token {}

    /**
     * A text in double quotes, without them and with its escapes resolved.
     *
     * @param value    the text
     * @param position where it starts
     */
    record TextLiteral(String value, int position) implements Token {}

    /**
     * {@code true} or {@code false}.
     *
     * @param value    the truth value
     * @param position where it starts
     */
    record BoolLiteral(boolean value, int position) implements Token {}

    /**
     * A reference in the caller's syntax.
     *
     * @param name     the name its value is looked up by
     * @param position where it starts
     */
    record Reference(String name, int position) implements Token {}

    /**
     * The name of a function, directly followed by its opening parenthesis.
     *
     * @param name     the name, in lower case
     * @param position where it starts
     */
    record FunctionName(String name, int position) implements Token {}

    /**
     * An operator, a parenthesis or a comma.
     *
     * @param symbol   how it is written
     * @param position where it starts
     */
    record Symbol(String symbol, int position) implements Token {}

    /**
     * The end of the formula.
     *
     * @param position the length of the formula
     */
    record End(int position) implements Token {}
}
