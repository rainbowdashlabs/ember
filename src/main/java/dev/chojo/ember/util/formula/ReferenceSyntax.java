/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

/**
 * How a caller writes a reference to a value in its formulas.
 *
 * <p>The waiting list writes a field as its label in brackets ({@link #BRACKETED}); a template writes a
 * placeholder as its key. A word directly followed by a parenthesis is a function before a reference is
 * asked for, and a reference that takes exactly the word {@code true} or {@code false} is that truth value
 * instead.
 */
public interface ReferenceSyntax {

    /** A name in square brackets, such as {@code [Geburtsdatum]}; the name is what stands between them. */
    ReferenceSyntax BRACKETED = new ReferenceSyntax() {
        @Override
        public int lengthAt(String formula, int position) {
            if (formula.charAt(position) != '[') return 0;
            int end = formula.indexOf(']', position + 1);
            return end == -1 ? 0 : end - position + 1;
        }

        @Override
        public String nameOf(String written) {
            return written.substring(1, written.length() - 1);
        }

        @Override
        public boolean opensAt(String formula, int position) {
            return formula.charAt(position) == '[';
        }
    };

    /**
     * @param formula  the whole formula
     * @param position where a reference might start
     * @return how many characters the reference starting there takes, or zero where none starts there
     */
    int lengthAt(String formula, int position);

    /**
     * @param written a reference as it stands in the formula
     * @return the name its value is looked up by
     */
    String nameOf(String written);

    /**
     * @param formula  the whole formula
     * @param position where no reference was found
     * @return whether a reference is opened there and not closed, which reads as an unclosed reference
     *     rather than as a character nothing starts with
     */
    default boolean opensAt(String formula, int position) {
        return false;
    }
}
