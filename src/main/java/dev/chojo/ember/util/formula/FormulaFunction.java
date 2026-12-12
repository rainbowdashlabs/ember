/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The functions every formula knows, wherever it is written.
 *
 * <p>{@code join}, {@code concat}, {@code coalesce} and {@code in} take any number of values; empty values
 * are left out of the first three, so no separator is left over where a value is not there. A text written in
 * quotes counts as written in {@code join} and {@code concat}, so a blank put between two values stays.
 */
public enum FormulaFunction {
    /** {@code if(condition, then)} or {@code if(condition, then, otherwise)}; without otherwise it is empty. */
    IF("if", 2, 3) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            if (arguments.get(0).evaluate(evaluation).holds())
                return arguments.get(1).evaluate(evaluation);
            return arguments.size() == 3 ? arguments.get(2).evaluate(evaluation) : Value.Missing.INSTANCE;
        }
    },
    /** {@code coalesce(a, b, ...)}: the first value that is not empty. */
    COALESCE("coalesce", 1, Integer.MAX_VALUE) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            for (var argument : arguments) {
                var value = argument.evaluate(evaluation);
                if (!value.missing()) return value;
            }
            return Value.Missing.INSTANCE;
        }
    },
    /**
     * {@code join("sep", a, b, ...)}: the values that are not empty, joined by the separator. A separator
     * written in quotes is taken as written, so {@code " "} joins with a blank.
     */
    JOIN("join", 2, Integer.MAX_VALUE) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            String separator = arguments.get(0) instanceof Expression.Text(String written)
                    ? written
                    : arguments.get(0).evaluate(evaluation).text().orElse("");
            return joined(separator, arguments.subList(1, arguments.size()), evaluation);
        }
    },
    /** {@code concat(a, b, ...)}: the values that are not empty, put together as they are. */
    CONCAT("concat", 1, Integer.MAX_VALUE) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            return joined("", arguments, evaluation);
        }
    },
    /** {@code in(x, a, b, ...)}: whether x equals one of the others, by the rule of {@code ==}. */
    IN("in", 2, Integer.MAX_VALUE) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            var value = evaluation.operand(arguments.get(0).evaluate(evaluation));
            return Value.Bool.of(arguments.subList(1, arguments.size()).stream()
                    .anyMatch(
                            candidate -> Comparisons.equal(value, evaluation.operand(candidate.evaluate(evaluation)))));
        }
    },
    /** {@code empty(x)}: whether x has no value, is empty or holds only whitespace. */
    EMPTY("empty", 1, 1) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            return Value.Bool.of(arguments.get(0).evaluate(evaluation).missing());
        }
    },
    /**
     * {@code age(date)}: full years from the date to today; {@code age(date, at)}: full years to another
     * date. Empty where either is no date.
     */
    AGE("age", 1, 2) {
        @Override
        Value apply(List<Expression> arguments, Evaluation evaluation) {
            var born = arguments.get(0).evaluate(evaluation).date();
            var at = arguments.size() == 2
                    ? arguments.get(1).evaluate(evaluation).date()
                    : Optional.of(evaluation.today());
            if (born.isEmpty() || at.isEmpty()) return Value.Missing.INSTANCE;
            return Value.number(ChronoUnit.YEARS.between(born.get(), at.get()));
        }
    };

    private final String written;
    private final int minArguments;
    private final int maxArguments;

    FormulaFunction(String written, int minArguments, int maxArguments) {
        this.written = written;
        this.minArguments = minArguments;
        this.maxArguments = maxArguments;
    }

    /** @return how the function is written in a formula */
    public String written() {
        return written;
    }

    /** @return the fewest arguments it takes */
    public int minArguments() {
        return minArguments;
    }

    /** @return the most arguments it takes, {@link Integer#MAX_VALUE} for any number */
    public int maxArguments() {
        return maxArguments;
    }

    /**
     * @param name a function name as written, in any case
     * @return the function, or empty where there is none by that name
     */
    public static Optional<FormulaFunction> named(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(f -> f.written.equals(lower)).findFirst();
    }

    abstract Value apply(List<Expression> arguments, Evaluation evaluation);

    private static Value joined(String separator, List<Expression> arguments, Evaluation evaluation) {
        String joined = arguments.stream()
                .map(argument -> written(argument, evaluation))
                .flatMap(Optional::stream)
                .collect(Collectors.joining(separator));
        return Value.of(joined);
    }

    /**
     * A part of a text put together: a text written in quotes as it is written, blanks included, so
     * {@code concat(a, " ", b)} keeps its blank; anything else by its value, and nothing where that is empty.
     */
    private static Optional<String> written(Expression argument, Evaluation evaluation) {
        if (argument instanceof Expression.Text(String text))
            return text.isEmpty() ? Optional.empty() : Optional.of(text);
        return argument.evaluate(evaluation).text();
    }
}
