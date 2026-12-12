/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.util.formula.FormulaException;
import dev.chojo.ember.util.formula.FormulaFunction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * How a placeholder is written in a template and read back ({@link PlaceholderExpression}), with spaces
 * inside the braces and around commas allowed:
 *
 * <pre>
 * placeholder := "{{" key "}}" | "{{" name "(" formula ("," formula)* ")" "}}"
 * key         := keyName ("|" format)?
 * </pre>
 *
 * <p>Keys are letters, digits, dots and underscores. A format takes anything but braces, bars, quotes,
 * backslashes and line breaks, up to twice the length an own format may have, so a mistyped one is read
 * as a placeholder and refused by name rather than printed as text.
 *
 * <p>A function takes formulas ({@link TemplateFormula}) up to its closing parenthesis, quotes and nested
 * parentheses respected. {@code check} takes one, the condition of a check field. {@code if} takes two or
 * three: a condition, what it fills in where that holds, and what it fills in otherwise. Every other function
 * of the formula engine, such as {@code join}, {@code coalesce}, {@code concat} or {@code age}, makes the
 * placeholder print what the whole formula works out. Anything else written like a function, an unknown name,
 * a missing quote, an argument too few, is read as {@link PlaceholderExpression.Malformed} and refused when
 * the template is saved. A text between double braces that is neither a key nor starts like a function stays
 * text, as it always did.
 *
 * <p>The key a text names is the key and, where there is one, a bar and the format without the spaces
 * around it; that is the key every value and label is looked up by.
 */
public final class PlaceholderTokens {
    /** The longest function read; a longer text that starts like one is malformed. */
    static final int MAX_LENGTH = 2_000;

    /** One key placeholder; group 1 is its key and group 2 its format, where it has one. */
    private static final Pattern KEY = Pattern.compile(
            "\\{\\{\\s*([A-Za-z0-9_.]+)\\s*(?:\\|([^{}|\"\\\\\\r\\n]{0," + DateFormat.MAX_LENGTH * 2 + "}))?}}");

    /** The start of a function placeholder; group 1 is its name. */
    private static final Pattern CALL = Pattern.compile("\\{\\{\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\(");

    private static final String OPEN = "{{";
    private static final String CLOSE = "}}";

    private PlaceholderTokens() {}

    /** One placeholder where it stands in a text. */
    private record Found(int start, int end, PlaceholderExpression expression) {}

    /**
     * @param text a text of a template
     * @return every placeholder it holds, in order, one written twice listed twice
     */
    public static List<PlaceholderExpression> expressions(String text) {
        return found(text).stream().map(Found::expression).toList();
    }

    /**
     * @param token the token of a placeholder, as {@link PlaceholderExpression#token()} spells it
     * @return the placeholder it spells: a function where it reads as one, a key otherwise
     */
    public static PlaceholderExpression ofToken(String token) {
        var read = expressions(OPEN + token + CLOSE);
        return read.size() == 1 && !(read.getFirst() instanceof PlaceholderExpression.Key)
                ? read.getFirst()
                : new PlaceholderExpression.Key(token);
    }

    /**
     * What a document lacks once its functions are worked out: a key it names on its own that has no value,
     * and a function that fills in nothing while at least one of its keys is missing. A key that is there but
     * empty, such as the name of a second guardian a member does not have, misses nothing by itself. A key
     * without a value that the document reads only within functions is not missing on its own.
     *
     * @param missing     the keys without a value, in the order they are named
     * @param values      the values by key
     * @param expressions the placeholders of the document
     * @return the tokens of what is missing: the placeholders in the order they are named, then any other
     *         key without a value
     */
    public static List<String> missing(
            Collection<String> missing, Map<String, String> values, Collection<PlaceholderExpression> expressions) {
        var out = new LinkedHashSet<String>();
        var onlyWithin = new LinkedHashSet<String>();
        var alone = new LinkedHashSet<String>();
        for (var expression : expressions) {
            if (expression instanceof PlaceholderExpression.Key key) {
                alone.add(key.written());
                if (missing.contains(key.written())) out.add(key.written());
            } else if (!expression.keys().isEmpty()) {
                onlyWithin.addAll(expression.keys());
                boolean lacking = expression.lacks(missing::contains, values::get);
                if (lacking && expression.valueIn(values::get).isEmpty()) out.add(expression.token());
            }
        }
        onlyWithin.removeAll(alone);
        missing.stream().filter(key -> !onlyWithin.contains(key)).forEach(out::add);
        return List.copyOf(out);
    }

    /**
     * @param text a text of a template
     * @return the keys it names, the arguments of a function among them, in the order they first appear
     */
    public static Set<String> keysIn(String text) {
        return new LinkedHashSet<>(occurrences(text));
    }

    /**
     * @param text a text of a template
     * @return the key of every placeholder it holds and of every argument of a function, in order, a key
     *         named twice listed twice
     */
    public static List<String> occurrences(String text) {
        return expressions(text).stream()
                .flatMap(expression -> expression.keys().stream())
                .toList();
    }

    /**
     * Replaces every placeholder of a text, a malformed one left as written.
     *
     * <p>A placeholder replaced by nothing takes the blank right after it along where a blank, a line break or
     * the start of the text stands before it, so an empty salutation before a name leaves no blank in front of
     * the name, and an empty value between two words no double blank.
     *
     * @param text        a text of a template
     * @param replacement what each placeholder is replaced by
     * @return the text with every placeholder replaced
     */
    public static String replace(String text, Function<PlaceholderExpression, String> replacement) {
        return replaceTakingBlanks(text, (expression, takesBlank) -> {
            String replaced = replacement.apply(expression);
            return takesBlank && !replaced.isEmpty() ? replaced + " " : replaced;
        });
    }

    /**
     * Replaces every placeholder of a text, a malformed one left as written, telling the replacement where the
     * placeholder takes the blank after it along: where a blank, a line break or the start of the text stands
     * before it and a blank after it. That blank is taken out of the text, and the replacement puts it back
     * where the placeholder prints something, which a replacement that only marks where the value goes, such as
     * a letter's lookup, decides when the value is known.
     *
     * @param text        a text of a template
     * @param replacement what each placeholder is replaced by, given whether it takes the blank after it along
     * @return the text with every placeholder replaced
     */
    public static String replaceTakingBlanks(
            String text, BiFunction<PlaceholderExpression, Boolean, String> replacement) {
        var out = new StringBuilder();
        int at = 0;
        for (var found : found(text)) {
            out.append(text, at, found.start());
            at = found.end();
            if (found.expression() instanceof PlaceholderExpression.Malformed malformed) {
                out.append(malformed.raw());
                continue;
            }
            boolean blankBefore =
                    out.isEmpty() || out.charAt(out.length() - 1) == ' ' || out.charAt(out.length() - 1) == '\n';
            boolean takesBlank = blankBefore && at < text.length() && text.charAt(at) == ' ';
            if (takesBlank) at++;
            out.append(replacement.apply(found.expression(), takesBlank));
        }
        out.append(text, at, text.length());
        return out.toString();
    }

    /**
     * Fills the placeholders of a text with their values, leaving a placeholder without one empty, a malformed
     * one as written; an empty one takes the blank after it along ({@link #replace}).
     *
     * @param text   a text of a template
     * @param values the values by key or token
     * @return the text as it is printed
     */
    public static String fill(String text, Map<String, String> values) {
        return replace(text, expression -> valueOf(expression, values).orElse(""));
    }

    /**
     * The value of one placeholder: the one kept under its token, and for a function without one the value
     * worked out from the values of its keys.
     *
     * @param expression a placeholder
     * @param values     the values by key or token
     * @return its value, or empty where it has none
     */
    public static Optional<String> valueOf(PlaceholderExpression expression, Map<String, String> values) {
        String kept = values.get(expression.token());
        if (kept != null) return Optional.of(kept);
        return expression.valueIn(values::get);
    }

    /**
     * The values of a document with the value of every function it names added under the function's
     * token, so whatever looks a placeholder up by its token finds a function too.
     *
     * @param values      the values by key
     * @param expressions the placeholders of the document
     * @return the values, a function with a value among them
     */
    public static Map<String, String> withFunctions(
            Map<String, String> values, Iterable<PlaceholderExpression> expressions) {
        var out = new LinkedHashMap<>(values);
        for (var expression : expressions) {
            if (expression instanceof PlaceholderExpression.Key) continue;
            expression.valueIn(values::get).ifPresent(value -> out.put(expression.token(), value));
        }
        return out;
    }

    private static List<Found> found(String text) {
        var found = new ArrayList<Found>();
        var key = KEY.matcher(text);
        var call = CALL.matcher(text);
        int from = 0;
        while (true) {
            int start = text.indexOf(OPEN, from);
            if (start < 0) return found;
            key.region(start, text.length());
            call.region(start, text.length());
            if (key.lookingAt()) {
                String format = key.group(2);
                String written = PlaceholderKey.written(key.group(1), format == null ? null : format.strip());
                found.add(new Found(start, key.end(), new PlaceholderExpression.Key(written)));
                from = key.end();
            } else if (call.lookingAt()) {
                var read = function(text, start, call.end(), call.group(1));
                found.add(read);
                from = read.end();
            } else {
                from = start + 1;
            }
        }
    }

    private static Found function(String text, int start, int afterParenthesis, String name) {
        boolean known = name.equals(PlaceholderExpression.Check.NAME)
                || FormulaFunction.named(name)
                        .filter(function -> function.written().equals(name))
                        .isPresent();
        if (known) return formulaFunction(text, start, afterParenthesis, name);
        int end = malformedEnd(text, start);
        return new Found(start, end, new PlaceholderExpression.Malformed(text.substring(start, end)));
    }

    /**
     * A function whose arguments are formulas: everything up to its closing parenthesis, then the closing
     * braces, read into the expression it stands for, {@code check}, {@code if} or any other function of the
     * formula engine.
     */
    private static Found formulaFunction(String text, int start, int afterParenthesis, String name) {
        int close = closingParenthesis(text, afterParenthesis);
        if (close >= 0) {
            int end = close + 1;
            while (end < text.length() && Character.isWhitespace(text.charAt(end))) end++;
            if (text.startsWith(CLOSE, end) && end - start <= MAX_LENGTH) {
                int after = end + CLOSE.length();
                String inner = text.substring(afterParenthesis, close);
                try {
                    var expression =
                            switch (name) {
                                case PlaceholderExpression.Check.NAME ->
                                    new PlaceholderExpression.Check(TemplateFormula.parse(inner));
                                case PlaceholderExpression.If.NAME -> conditional(inner);
                                default ->
                                    new PlaceholderExpression.Computed(
                                            name, inner.strip(), TemplateFormula.parse(name + "(" + inner + ")"));
                            };
                    if (expression != null) return new Found(start, after, expression);
                } catch (FormulaException e) {
                    return new Found(start, after, new PlaceholderExpression.Malformed(text.substring(start, after)));
                }
                return new Found(start, after, new PlaceholderExpression.Malformed(text.substring(start, after)));
            }
        }
        int end = malformedEnd(text, start);
        return new Found(start, end, new PlaceholderExpression.Malformed(text.substring(start, end)));
    }

    /** The arguments of {@code if}: a condition, a then and an optional otherwise, or null for another count. */
    private static PlaceholderExpression.@Nullable If conditional(String inner) {
        var parts = topLevelParts(inner);
        if (parts.size() < 2 || parts.size() > 3) return null;
        return new PlaceholderExpression.If(
                inner.strip(),
                TemplateFormula.parse(parts.get(0)),
                TemplateFormula.parse(parts.get(1)),
                parts.size() == 3 ? TemplateFormula.parse(parts.get(2)) : null);
    }

    /** The parts of an argument list between its commas, those within quotes and parentheses left whole. */
    private static List<String> topLevelParts(String inner) {
        var parts = new ArrayList<String>();
        int depth = 0;
        boolean quoted = false;
        int from = 0;
        for (int at = 0; at < inner.length(); at++) {
            char c = inner.charAt(at);
            if (quoted) {
                if (c == '\\') at++;
                else if (c == '"') quoted = false;
            } else if (c == '"') {
                quoted = true;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(inner.substring(from, at));
                from = at + 1;
            }
        }
        parts.add(inner.substring(from));
        return parts;
    }

    /** The parenthesis closing the one just before {@code from}, outside quotes, or -1 where there is none. */
    private static int closingParenthesis(String text, int from) {
        int depth = 1;
        boolean quoted = false;
        for (int at = from; at < text.length(); at++) {
            char c = text.charAt(at);
            if (quoted) {
                if (c == '\\') at++;
                else if (c == '"') quoted = false;
            } else if (c == '"') {
                quoted = true;
            } else if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return at;
            }
        }
        return -1;
    }

    /** Where a malformed function ends: after the next closing braces, or at the end of the text. */
    private static int malformedEnd(String text, int start) {
        int close = text.indexOf(CLOSE, start + OPEN.length());
        return close < 0 ? text.length() : close + CLOSE.length();
    }
}
