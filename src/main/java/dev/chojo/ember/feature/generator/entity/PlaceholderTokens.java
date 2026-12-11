/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.util.formula.FormulaException;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * How a placeholder is written in a template and read back ({@link PlaceholderExpression}), with spaces
 * inside the braces and around commas allowed:
 *
 * <pre>
 * placeholder := "{{" key "}}" | "{{" name "(" argument ("," argument)* ")" "}}"
 * key         := keyName ("|" format)?
 * argument    := keyName ("|" format)? | '"' text '"'
 * </pre>
 *
 * <p>Keys are letters, digits, dots and underscores. A format takes anything but braces, bars, quotes,
 * backslashes and line breaks, up to twice the length an own format may have, so a mistyped one is read
 * as a placeholder and refused by name rather than printed as text; within a function it also ends at a
 * comma or a closing parenthesis. A quoted text escapes a quote and a backslash with a backslash.
 *
 * <p>The functions are {@code coalesce} with at least two keys and {@code join} with a quoted separator and
 * at least two keys, written in lower case. {@code check} takes a whole formula ({@link TemplateFormula})
 * up to its closing parenthesis, quotes and nested parentheses respected; it stands for the condition of a
 * check field. {@code if} takes two or three formulas between its commas: a condition, what it fills in
 * where that holds, and what it fills in otherwise. Anything else written like a function, an unknown name, a
 * missing quote, a key too few, is read as {@link PlaceholderExpression.Malformed} and refused when the
 * template is saved. A text between double braces that is neither a key nor starts like a function stays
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

    /** One argument key with its format, at the start of the rest of the arguments. */
    private static final Pattern ARGUMENT_KEY =
            Pattern.compile("([A-Za-z0-9_.]+)\\s*(?:\\|([^{}|\"\\\\\\r\\n,()]{0," + DateFormat.MAX_LENGTH * 2 + "}))?");

    private static final Pattern SPACE = Pattern.compile("\\s*");

    private static final String OPEN = "{{";
    private static final String CLOSE = "}}";

    private PlaceholderTokens() {}

    /** One placeholder where it stands in a text. */
    private record Found(int start, int end, PlaceholderExpression expression) {}

    /**
     * One argument of a function.
     *
     * @param text   the key as written, or the quoted text without its quotes and escapes
     * @param quoted whether it was a quoted text
     */
    private record Argument(String text, boolean quoted) {}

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
     * @param text        a text of a template
     * @param replacement what each placeholder is replaced by
     * @return the text with every placeholder replaced
     */
    public static String replace(String text, Function<PlaceholderExpression, String> replacement) {
        var out = new StringBuilder();
        int at = 0;
        for (var found : found(text)) {
            out.append(text, at, found.start());
            out.append(
                    found.expression() instanceof PlaceholderExpression.Malformed malformed
                            ? malformed.raw()
                            : replacement.apply(found.expression()));
            at = found.end();
        }
        out.append(text, at, text.length());
        return out.toString();
    }

    /**
     * Fills the placeholders of a text with their values, leaving a placeholder without one empty.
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
        if (name.equals(PlaceholderExpression.Check.NAME) || name.equals(PlaceholderExpression.If.NAME)) {
            return formulaFunction(text, start, afterParenthesis, name);
        }
        var reader = new CallReader(text, afterParenthesis);
        var expression = reader.read(name);
        if (expression == null || reader.at - start > MAX_LENGTH) {
            int end = malformedEnd(text, start);
            return new Found(start, end, new PlaceholderExpression.Malformed(text.substring(start, end)));
        }
        return new Found(start, reader.at, expression);
    }

    /**
     * A function whose arguments are formulas, {@code check} or {@code if}: everything up to its closing
     * parenthesis, then the closing braces, read into the expression it stands for.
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
                    var expression = name.equals(PlaceholderExpression.Check.NAME)
                            ? new PlaceholderExpression.Check(TemplateFormula.parse(inner))
                            : conditional(inner);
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

    /** Reads a function from its opening parenthesis on, which reads nothing where it is malformed. */
    private static final class CallReader {
        private final String text;
        private int at;

        private CallReader(String text, int at) {
            this.text = text;
            this.at = at;
        }

        private @Nullable PlaceholderExpression read(String name) {
            var arguments = arguments();
            if (arguments == null || !closes()) return null;
            return switch (name) {
                case PlaceholderExpression.Coalesce.NAME -> coalesce(arguments);
                case PlaceholderExpression.Join.NAME -> join(arguments);
                default -> null;
            };
        }

        /** The arguments up to the closing parenthesis. */
        private @Nullable List<Argument> arguments() {
            var arguments = new ArrayList<Argument>();
            while (true) {
                skipSpace();
                var argument = argument();
                if (argument == null) return null;
                arguments.add(argument);
                skipSpace();
                if (at >= text.length()) return null;
                char next = text.charAt(at++);
                if (next == ')') return arguments;
                if (next != ',') return null;
            }
        }

        private @Nullable Argument argument() {
            if (at < text.length() && text.charAt(at) == '"') return quoted();
            var matcher = ARGUMENT_KEY.matcher(text).region(at, text.length());
            if (!matcher.lookingAt()) return null;
            at = matcher.end();
            String format = matcher.group(2);
            if (format != null && format.isBlank()) return null;
            return new Argument(
                    PlaceholderKey.written(matcher.group(1), format == null ? null : format.strip()), false);
        }

        private @Nullable Argument quoted() {
            var out = new StringBuilder();
            at++;
            while (at < text.length()) {
                char next = text.charAt(at++);
                if (next == '"') return new Argument(out.toString(), true);
                if (next == '\r' || next == '\n') return null;
                if (next != '\\') {
                    out.append(next);
                    continue;
                }
                if (at >= text.length()) return null;
                char escaped = text.charAt(at++);
                if (escaped != '"' && escaped != '\\') return null;
                out.append(escaped);
            }
            return null;
        }

        private boolean closes() {
            skipSpace();
            if (!text.startsWith(CLOSE, at)) return false;
            at += CLOSE.length();
            return true;
        }

        private void skipSpace() {
            var matcher = SPACE.matcher(text).region(at, text.length());
            if (matcher.lookingAt()) at = matcher.end();
        }

        private static @Nullable PlaceholderExpression coalesce(List<Argument> arguments) {
            if (arguments.size() < 2 || arguments.stream().anyMatch(Argument::quoted)) return null;
            return new PlaceholderExpression.Coalesce(
                    arguments.stream().map(Argument::text).toList());
        }

        private static @Nullable PlaceholderExpression join(List<Argument> arguments) {
            if (arguments.size() < 3 || !arguments.getFirst().quoted()) return null;
            var keys = arguments.subList(1, arguments.size());
            if (keys.stream().anyMatch(Argument::quoted)) return null;
            return new PlaceholderExpression.Join(
                    arguments.getFirst().text(),
                    keys.stream().map(Argument::text).toList());
        }
    }
}
