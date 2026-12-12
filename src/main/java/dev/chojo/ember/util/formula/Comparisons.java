/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.util.Locale;

/**
 * How two values compare.
 *
 * <p>Two values that both read as numbers compare as numbers, so {@code "5" == 5} holds. Two days compare
 * by the calendar. Anything else compares as text without surrounding blanks and whatever the case, so
 * {@code "Weiblich " == "weiblich"} holds. A comparison with a missing value is false, whichever operator
 * it uses.
 */
final class Comparisons {
    private Comparisons() {}

    /**
     * @param operator one of {@code == != < > <= >=}
     * @param left     the value left of it
     * @param right    the value right of it
     * @return whether the comparison holds
     */
    static boolean holds(String operator, Value left, Value right) {
        if (left.missing() || right.missing()) return false;
        var leftNumber = left.number();
        var rightNumber = right.number();
        if (leftNumber.isPresent() && rightNumber.isPresent()) {
            return ordered(operator, Double.compare(leftNumber.getAsDouble(), rightNumber.getAsDouble()));
        }
        var leftDate = left.date();
        var rightDate = right.date();
        if (leftDate.isPresent() && rightDate.isPresent()) {
            return ordered(operator, leftDate.get().compareTo(rightDate.get()));
        }
        String leftText = normalised(left);
        String rightText = normalised(right);
        return ordered(operator, leftText.compareTo(rightText));
    }

    /**
     * @param left  one value
     * @param right another
     * @return whether they are equal by the rule of {@code ==}
     */
    static boolean equal(Value left, Value right) {
        return holds("==", left, right);
    }

    private static String normalised(Value value) {
        return value.text().orElse("").strip().toLowerCase(Locale.ROOT);
    }

    private static boolean ordered(String operator, int comparison) {
        return switch (operator) {
            case "==" -> comparison == 0;
            case "!=" -> comparison != 0;
            case "<" -> comparison < 0;
            case ">" -> comparison > 0;
            case "<=" -> comparison <= 0;
            case ">=" -> comparison >= 0;
            default -> throw new IllegalStateException("Not a comparison: " + operator);
        };
    }
}
