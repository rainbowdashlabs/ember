/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Cuts a formula into tokens.
 *
 * <p>A word directly followed by an opening parenthesis is a function, {@code true} and {@code false}
 * are truth values, and anything else is offered to the caller's {@link ReferenceSyntax}. That order lets a
 * template key and a function share the same alphabet.
 */
final class Lexer {
    private static final Set<String> TWO_CHARACTER_SYMBOLS = Set.of("==", "!=", "<=", ">=", "&&", "||");
    private static final String ONE_CHARACTER_SYMBOLS = "+-*/<>!?:(),";

    private final String formula;
    private final ReferenceSyntax syntax;
    private final List<Token> tokens = new ArrayList<>();
    private int position;

    private Lexer(String formula, ReferenceSyntax syntax) {
        this.formula = formula;
        this.syntax = syntax;
    }

    /**
     * @param formula the formula
     * @param syntax  how the caller writes references
     * @return its tokens, ending with {@link Token.End}
     * @throws FormulaException where a character starts nothing a formula knows
     */
    static List<Token> tokens(String formula, ReferenceSyntax syntax) {
        var lexer = new Lexer(formula, syntax);
        lexer.run();
        return lexer.tokens;
    }

    private void run() {
        while (position < formula.length()) {
            char c = formula.charAt(position);
            if (Character.isWhitespace(c)) {
                position++;
            } else if (c == '"') {
                text();
            } else if (isAsciiDigit(c) || (c == '.' && digitAt(position + 1))) {
                number();
            } else if (!reference() && !word() && !symbol()) {
                throw new FormulaException(FormulaError.UNEXPECTED_CHARACTER, position, String.valueOf(c));
            }
        }
        tokens.add(new Token.End(formula.length()));
    }

    /** A digit as a number is written in a formula; other scripts' digits are characters a formula does not know. */
    private static boolean isAsciiDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private boolean digitAt(int index) {
        return index < formula.length() && isAsciiDigit(formula.charAt(index));
    }

    private void text() {
        int start = position;
        var value = new StringBuilder();
        position++;
        while (position < formula.length()) {
            char c = formula.charAt(position);
            if (c == '"') {
                position++;
                tokens.add(new Token.TextLiteral(value.toString(), start));
                return;
            }
            if (c == '\\' && position + 1 < formula.length()) {
                position++;
                c = formula.charAt(position);
            }
            value.append(c);
            position++;
        }
        throw new FormulaException(FormulaError.UNCLOSED_TEXT, start, "");
    }

    private void number() {
        int start = position;
        while (digitAt(position)) position++;
        if (position < formula.length() && formula.charAt(position) == '.' && digitAt(position + 1)) {
            position++;
            while (digitAt(position)) position++;
        }
        double value = Double.parseDouble(formula.substring(start, position));
        if (!Double.isFinite(value)) throw new FormulaException(FormulaError.UNEXPECTED_TOKEN, start, "");
        tokens.add(new Token.NumberLiteral(value, start));
    }

    private boolean reference() {
        var word = wordAt(position);
        if (word.isPresent() && followedByParenthesis(position + word.get().length())) return false;
        int length = syntax.lengthAt(formula, position);
        if (length <= 0) {
            if (syntax.opensAt(formula, position)) {
                throw new FormulaException(FormulaError.UNCLOSED_REFERENCE, position, "");
            }
            return false;
        }
        if (word.isPresent() && length == word.get().length() && isTruthWord(word.get())) return false;
        tokens.add(new Token.Reference(syntax.nameOf(formula.substring(position, position + length)), position));
        position += length;
        return true;
    }

    private boolean word() {
        var word = wordAt(position);
        if (word.isEmpty()) return false;
        String name = word.get();
        int start = position;
        position += name.length();
        String lower = name.toLowerCase(Locale.ROOT);
        if (followedByParenthesis(position)) {
            tokens.add(new Token.FunctionName(lower, start));
        } else if (isTruthWord(name)) {
            tokens.add(new Token.BoolLiteral(lower.equals("true"), start));
        } else {
            throw new FormulaException(FormulaError.UNKNOWN_NAME, start, name);
        }
        return true;
    }

    private static boolean isTruthWord(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        return lower.equals("true") || lower.equals("false");
    }

    private Optional<String> wordAt(int index) {
        int end = index;
        while (end < formula.length()
                && (Character.isLetterOrDigit(formula.charAt(end)) || formula.charAt(end) == '_')) {
            end++;
        }
        if (end == index || !Character.isLetter(formula.charAt(index))) return Optional.empty();
        return Optional.of(formula.substring(index, end));
    }

    private boolean followedByParenthesis(int index) {
        return index < formula.length() && formula.charAt(index) == '(';
    }

    private boolean symbol() {
        if (position + 1 < formula.length()) {
            String two = formula.substring(position, position + 2);
            if (TWO_CHARACTER_SYMBOLS.contains(two)) {
                tokens.add(new Token.Symbol(two, position));
                position += 2;
                return true;
            }
        }
        char c = formula.charAt(position);
        if (ONE_CHARACTER_SYMBOLS.indexOf(c) == -1) return false;
        tokens.add(new Token.Symbol(String.valueOf(c), position));
        position++;
        return true;
    }
}
