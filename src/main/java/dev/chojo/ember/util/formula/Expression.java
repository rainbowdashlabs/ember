/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.util.List;
import java.util.OptionalDouble;

/** One node of a parsed formula. */
sealed interface Expression {

    /**
     * @param evaluation what the formula is evaluated against
     * @return what the node comes to
     */
    Value evaluate(Evaluation evaluation);

    /**
     * A value written into the formula.
     *
     * @param value the value
     */
    record Literal(Value value) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return value;
        }
    }

    /**
     * A text written into the formula in quotes. It evaluates like any other text, so one of only blanks
     * is empty, but a function that takes a separator reads it as written.
     *
     * @param written the text, without its quotes
     */
    record Text(String written) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return Value.of(written);
        }
    }

    /**
     * A value looked up by name.
     *
     * @param name the name
     */
    record Reference(String name) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return evaluation.lookup().apply(name);
        }
    }

    /**
     * {@code !operand}.
     *
     * @param operand what is negated
     */
    record Not(Expression operand) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return Value.Bool.of(!operand.evaluate(evaluation).holds());
        }
    }

    /**
     * {@code -operand}, missing where the operand is no number.
     *
     * @param operand what is negated
     */
    record Negate(Expression operand) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            var number = evaluation.operand(operand.evaluate(evaluation)).number();
            return number.isPresent() ? Value.number(-number.getAsDouble()) : Value.Missing.INSTANCE;
        }
    }

    /**
     * {@code left && right} or {@code left || right}; the right side is only evaluated where it decides.
     *
     * @param and   whether both have to hold, rather than one
     * @param left  the left side
     * @param right the right side
     */
    record Logical(boolean and, Expression left, Expression right) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            boolean first = left.evaluate(evaluation).holds();
            if (and != first) return Value.Bool.of(first);
            return Value.Bool.of(right.evaluate(evaluation).holds());
        }
    }

    /**
     * A comparison, see {@link Comparisons}.
     *
     * @param operator one of {@code == != < > <= >=}
     * @param left     the left side
     * @param right    the right side
     */
    record Comparison(String operator, Expression left, Expression right) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return Value.Bool.of(Comparisons.holds(
                    operator,
                    evaluation.operand(left.evaluate(evaluation)),
                    evaluation.operand(right.evaluate(evaluation))));
        }
    }

    /**
     * {@code + - * /} on numbers; missing where a side is no number, zero for a division by zero, as the
     * waiting list has always counted it.
     *
     * <p>{@code +} with a text on either side that does not read as a number joins the two as texts instead, a
     * missing side as nothing and a text written in quotes as written, so {@code "Herr " + name} keeps its
     * blank. Two numbers, also texts that read as numbers, are added.
     *
     * @param operator one of {@code + - * /}
     * @param left     the left side
     * @param right    the right side
     */
    record Arithmetic(char operator, Expression left, Expression right) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            Value first = left.evaluate(evaluation);
            Value second = right.evaluate(evaluation);
            if (operator == '+' && (isWord(left, first) || isWord(right, second))) {
                return Value.Joined.of(joinable(left, first) + joinable(right, second));
            }
            OptionalDouble a = evaluation.operand(first).number();
            OptionalDouble b = evaluation.operand(second).number();
            if (a.isEmpty() || b.isEmpty()) return Value.Missing.INSTANCE;
            double x = a.getAsDouble();
            double y = b.getAsDouble();
            return Value.number(
                    switch (operator) {
                        case '+' -> x + y;
                        case '-' -> x - y;
                        case '*' -> x * y;
                        case '/' -> y == 0 ? 0 : x / y;
                        default -> throw new IllegalStateException("Not arithmetic: " + operator);
                    });
        }
    }

    /**
     * @param expression a side of {@code +}
     * @param value      what it came to
     * @return whether it is a text that reads as no number, which {@code +} joins rather than adds; a text
     *     written in quotes counts as written, so {@code " "} is a text even though it is only a blank
     */
    private static boolean isWord(Expression expression, Value value) {
        if (expression instanceof Text(String written))
            return !written.isEmpty() && Value.of(written).number().isEmpty();
        return value instanceof Value.Joined
                || (value instanceof Value.Text && value.number().isEmpty());
    }

    /**
     * @param expression a side of {@code +}
     * @param value      what it came to, evaluated once
     * @return its part of a joined text: a text written in quotes as written, anything else as its text, and
     *     nothing where it has none
     */
    private static String joinable(Expression expression, Value value) {
        if (expression instanceof Text(String written)) return written;
        return value.text().orElse("");
    }

    /**
     * {@code condition ? then : otherwise}; only the branch taken is evaluated.
     *
     * @param condition what decides
     * @param then      the value where it holds
     * @param otherwise the value where it does not
     */
    record Conditional(Expression condition, Expression then, Expression otherwise) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return condition.evaluate(evaluation).holds() ? then.evaluate(evaluation) : otherwise.evaluate(evaluation);
        }
    }

    /**
     * A function called with its arguments.
     *
     * @param function  the function
     * @param arguments its arguments, as written
     */
    record Call(FormulaFunction function, List<Expression> arguments) implements Expression {
        @Override
        public Value evaluate(Evaluation evaluation) {
            return function.apply(arguments, evaluation);
        }
    }
}
