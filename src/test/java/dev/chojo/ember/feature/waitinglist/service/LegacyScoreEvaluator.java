/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.waitinglist.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The waiting-list score evaluator as it was before formulas moved to the shared engine, kept only so
 * that {@link ScoreEvaluatorCompatibilityTest} can show the two score old formulas alike.
 *
 * <p>It pastes each value into the formula text before reading it, and turns {@code age([Feld])} into a
 * number the same way.
 */
final class LegacyScoreEvaluator {

    private LegacyScoreEvaluator() {}

    /**
     * @param formula   the formula with fields in brackets
     * @param variables the values by field label
     * @param today     the day ages are counted to
     * @return the score as the old evaluator gave it
     */
    static double score(String formula, Map<String, String> variables, LocalDate today) {
        var matcher = Pattern.compile("age\\(\\[([^]]+)]\\)").matcher(formula);
        var sb = new StringBuilder();
        while (matcher.find()) {
            String dateValue = variables.getOrDefault(matcher.group(1), "");
            long age = 0;
            if (!dateValue.isEmpty()) {
                try {
                    age = ChronoUnit.YEARS.between(LocalDate.parse(dateValue), today);
                } catch (DateTimeParseException e) {
                    age = 0;
                }
            }
            matcher.appendReplacement(sb, String.valueOf(age));
        }
        matcher.appendTail(sb);
        return evaluate(sb.toString(), variables);
    }

    static double evaluate(String formula, Map<String, String> variables) {
        if (formula == null || formula.isBlank()) return 0.0;
        try {
            String substituted = substituteVariables(formula, variables);
            var tokens = tokenize(substituted);
            var parser = new Parser(tokens);
            return parser.parseTernary();
        } catch (Exception e) {
            return 0.0;
        }
    }

    private static String substituteVariables(String formula, Map<String, String> variables) {
        var sb = new StringBuilder();
        int i = 0;
        while (i < formula.length()) {
            if (formula.charAt(i) == '[') {
                int end = formula.indexOf(']', i);
                if (end == -1) throw new IllegalArgumentException("Unclosed [");
                String name = formula.substring(i + 1, end);
                String value = variables.getOrDefault(name, "0");
                sb.append(value);
                i = end + 1;
            } else {
                sb.append(formula.charAt(i));
                i++;
            }
        }
        return sb.toString();
    }

    private static List<Token> tokenize(String input) {
        var tokens = new ArrayList<Token>();
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '"') {
                int end = input.indexOf('"', i + 1);
                if (end == -1) throw new IllegalArgumentException("Unclosed string");
                tokens.add(new TStr(input.substring(i + 1, end)));
                i = end + 1;
            } else if (Character.isDigit(c)
                    || (c == '.' && i + 1 < input.length() && Character.isDigit(input.charAt(i + 1)))) {
                int start = i;
                while (i < input.length() && (Character.isDigit(input.charAt(i)) || input.charAt(i) == '.')) i++;
                tokens.add(new TNum(Double.parseDouble(input.substring(start, i))));
            } else if (c == '(' || c == ')' || c == '+' || c == '-' || c == '*' || c == '/' || c == '?' || c == ':') {
                tokens.add(new TOp(String.valueOf(c)));
                i++;
            } else if (c == '=' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
                tokens.add(new TOp("=="));
                i += 2;
            } else if (c == '!' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
                tokens.add(new TOp("!="));
                i += 2;
            } else if (c == '>' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
                tokens.add(new TOp(">="));
                i += 2;
            } else if (c == '<' && i + 1 < input.length() && input.charAt(i + 1) == '=') {
                tokens.add(new TOp("<="));
                i += 2;
            } else if (c == '>') {
                tokens.add(new TOp(">"));
                i++;
            } else if (c == '<') {
                tokens.add(new TOp("<"));
                i++;
            } else {
                throw new IllegalArgumentException("Unexpected character: " + c);
            }
        }
        tokens.add(new TEof());
        return tokens;
    }

    private sealed interface Token permits TNum, TStr, TOp, TEof {}

    private record TNum(double value) implements Token {}

    private record TStr(String value) implements Token {}

    private record TOp(String op) implements Token {}

    private record TEof() implements Token {}

    private static class Parser {
        private final List<Token> tokens;
        private int pos;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
            this.pos = 0;
        }

        /** Parses {@code comparison ? ternary : ternary}, or a plain comparison. */
        double parseTernary() {
            double cond = parseComparison();
            if (matchOp("?")) {
                double ifTrue = parseTernary();
                if (!matchOp(":")) throw new IllegalArgumentException("Expected ':'");
                double ifFalse = parseTernary();
                return cond != 0.0 ? ifTrue : ifFalse;
            }
            return cond;
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token advance() {
            return tokens.get(pos++);
        }

        private boolean matchOp(String op) {
            if (peek() instanceof TOp(String op1) && op1.equals(op)) {
                advance();
                return true;
            }
            return false;
        }

        /** Parses {@code additive ((== | != | > | < | >= | <=) additive)*}; a comparison yields 1 or 0. */
        private double parseComparison() {
            double left = parseAdditive();
            while (peek() instanceof TOp(String op1) && isCompOp(op1)) {
                String op = ((TOp) advance()).op();
                double right = parseAdditive();
                left = compareValues(left, op, right);
            }
            return left;
        }

        private boolean isCompOp(String op) {
            return switch (op) {
                case "==", "!=", ">", "<", ">=", "<=" -> true;
                default -> false;
            };
        }

        private double compareValues(double left, String op, double right) {
            return switch (op) {
                case "==" -> left == right ? 1.0 : 0.0;
                case "!=" -> left != right ? 1.0 : 0.0;
                case ">" -> left > right ? 1.0 : 0.0;
                case "<" -> left < right ? 1.0 : 0.0;
                case ">=" -> left >= right ? 1.0 : 0.0;
                case "<=" -> left <= right ? 1.0 : 0.0;
                default -> 0.0;
            };
        }

        /** Parses {@code multiplicative ((+ | -) multiplicative)*}. */
        private double parseAdditive() {
            double left = parseMultiplicative();
            while (peek() instanceof TOp(String op1) && (op1.equals("+") || op1.equals("-"))) {
                String op = ((TOp) advance()).op();
                double right = parseMultiplicative();
                left = op.equals("+") ? left + right : left - right;
            }
            return left;
        }

        /** Parses {@code unary ((* | /) unary)*}; division by zero yields 0. */
        private double parseMultiplicative() {
            double left = parseUnary();
            while (peek() instanceof TOp(String op1) && (op1.equals("*") || op1.equals("/"))) {
                String op = ((TOp) advance()).op();
                double right = parseUnary();
                left = op.equals("*") ? left * right : (right != 0 ? left / right : 0);
            }
            return left;
        }

        /** Parses {@code -primary} or {@code primary}. */
        private double parseUnary() {
            if (matchOp("-")) {
                return -parsePrimary();
            }
            return parsePrimary();
        }

        /**
         * Parses a number, a string or a parenthesised ternary. A string evaluates to its hash, so two
         * equal strings compare equal.
         */
        private double parsePrimary() {
            Token t = peek();
            if (t instanceof TNum(double value1)) {
                advance();
                return value1;
            }
            if (t instanceof TStr(String value)) {
                advance();
                return value.hashCode();
            }
            if (matchOp("(")) {
                double val = parseTernary();
                if (!matchOp(")")) throw new IllegalArgumentException("Expected ')'");
                return val;
            }
            throw new IllegalArgumentException("Unexpected token: " + t);
        }
    }
}
