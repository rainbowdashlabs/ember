/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads tokens into a tree, from the loosest binding to the tightest: {@code ? :}, {@code ||},
 * {@code &&}, {@code !}, comparisons, {@code + -}, {@code * /}, a leading {@code -}, and the values
 * themselves. Comparisons, sums and products are read from left to right.
 *
 * <p>Parentheses, negations and conditions may nest {@value #MAX_DEPTH} levels deep; deeper is refused,
 * so an endless run of parentheses is an error in the formula, not an overflow of the server's stack.
 */
final class Parser {
    private static final int MAX_DEPTH = 100;
    private static final Set<String> COMPARISONS = Set.of("==", "!=", "<", ">", "<=", ">=");

    private final List<Token> tokens;
    private final Map<String, Integer> references = new LinkedHashMap<>();
    private int index;
    private int depth;
    private boolean countsToToday;

    private Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /**
     * The tree of a formula and the names it refers to.
     *
     * @param root       the tree
     * @param references    the names of its references, each once, in the order written, with where each
     *                      first stands
     * @param countsToToday whether it counts a span to the day it is evaluated on, as {@code age(date)} does
     */
    record Parsed(Expression root, Map<String, Integer> references, boolean countsToToday) {}

    /**
     * @param tokens the tokens of a formula, ending with {@link Token.End}
     * @return the tree and the names it refers to
     * @throws FormulaException where the tokens do not make a formula
     */
    static Parsed parse(List<Token> tokens) {
        var parser = new Parser(tokens);
        var root = parser.conditional();
        if (!(parser.peek() instanceof Token.End)) throw parser.unexpected();
        return new Parsed(root, Collections.unmodifiableMap(parser.references), parser.countsToToday);
    }

    private Expression conditional() {
        enter();
        var condition = or();
        if (!accept("?")) return leave(condition);
        var then = conditional();
        expect(":");
        var otherwise = conditional();
        return leave(new Expression.Conditional(condition, then, otherwise));
    }

    private Expression or() {
        var left = and();
        while (accept("||")) left = new Expression.Logical(false, left, and());
        return left;
    }

    private Expression and() {
        var left = not();
        while (accept("&&")) left = new Expression.Logical(true, left, not());
        return left;
    }

    private Expression not() {
        if (accept("!")) {
            enter();
            return leave(new Expression.Not(not()));
        }
        return comparison();
    }

    private Expression comparison() {
        var left = additive();
        while (peek() instanceof Token.Symbol(String symbol, int ignored) && COMPARISONS.contains(symbol)) {
            index++;
            left = new Expression.Comparison(symbol, left, additive());
        }
        return left;
    }

    private Expression additive() {
        var left = multiplicative();
        while (peek() instanceof Token.Symbol(String symbol, int ignored)
                && (symbol.equals("+") || symbol.equals("-"))) {
            index++;
            left = new Expression.Arithmetic(symbol.charAt(0), left, multiplicative());
        }
        return left;
    }

    private Expression multiplicative() {
        var left = unary();
        while (peek() instanceof Token.Symbol(String symbol, int ignored)
                && (symbol.equals("*") || symbol.equals("/"))) {
            index++;
            left = new Expression.Arithmetic(symbol.charAt(0), left, unary());
        }
        return left;
    }

    private Expression unary() {
        if (accept("-")) {
            enter();
            return leave(new Expression.Negate(unary()));
        }
        return primary();
    }

    private Expression primary() {
        var token = peek();
        return switch (token) {
            case Token.NumberLiteral(double value, int ignored) -> {
                index++;
                yield new Expression.Literal(new Value.Number(value));
            }
            case Token.TextLiteral(String value, int ignored) -> {
                index++;
                yield new Expression.Text(value);
            }
            case Token.BoolLiteral(boolean value, int ignored) -> {
                index++;
                yield new Expression.Literal(Value.Bool.of(value));
            }
            case Token.Reference(String name, int position) -> {
                index++;
                references.putIfAbsent(name, position);
                yield new Expression.Reference(name);
            }
            case Token.FunctionName(String name, int position) -> {
                index++;
                yield call(name, position);
            }
            case Token.Symbol(String symbol, int position)
            when symbol.equals("(") -> {
                index++;
                var inner = conditional();
                if (!accept(")")) throw new FormulaException(FormulaError.UNCLOSED_PARENTHESIS, position, "");
                yield inner;
            }
            default -> throw unexpected();
        };
    }

    private Expression call(String name, int position) {
        var function = FormulaFunction.named(name)
                .orElseThrow(() -> new FormulaException(FormulaError.UNKNOWN_FUNCTION, position, name));
        expect("(");
        var arguments = new ArrayList<Expression>();
        if (!accept(")")) {
            do {
                arguments.add(conditional());
            } while (accept(","));
            if (!accept(")")) throw new FormulaException(FormulaError.UNCLOSED_PARENTHESIS, position, name);
        }
        if (arguments.size() < function.minArguments() || arguments.size() > function.maxArguments()) {
            throw new FormulaException(FormulaError.ARGUMENT_COUNT, position, name);
        }
        if (function == FormulaFunction.AGE && arguments.size() == 1) countsToToday = true;
        return new Expression.Call(function, List.copyOf(arguments));
    }

    private void enter() {
        depth++;
        if (depth > MAX_DEPTH) throw new FormulaException(FormulaError.TOO_DEEP, peek().position(), "");
    }

    private Expression leave(Expression expression) {
        depth--;
        return expression;
    }

    private Token peek() {
        return tokens.get(index);
    }

    private boolean accept(String symbol) {
        if (peek() instanceof Token.Symbol(String written, int ignored) && written.equals(symbol)) {
            index++;
            return true;
        }
        return false;
    }

    private void expect(String symbol) {
        if (!accept(symbol)) throw unexpected();
    }

    private FormulaException unexpected() {
        var token = peek();
        if (token instanceof Token.End(int position)) {
            return new FormulaException(FormulaError.UNEXPECTED_END, position, "");
        }
        return new FormulaException(FormulaError.UNEXPECTED_TOKEN, token.position(), describe(token));
    }

    private static String describe(Token token) {
        return switch (token) {
            case Token.NumberLiteral(double value, int ignored) ->
                new Value.Number(value).text().orElse("");
            case Token.TextLiteral(String value, int ignored) -> "\"" + value + "\"";
            case Token.BoolLiteral(boolean value, int ignored) -> Boolean.toString(value);
            case Token.Reference(String name, int ignored) -> name;
            case Token.FunctionName(String name, int ignored) -> name;
            case Token.Symbol(String symbol, int ignored) -> symbol;
            case Token.End(int ignored) -> "";
        };
    }
}
