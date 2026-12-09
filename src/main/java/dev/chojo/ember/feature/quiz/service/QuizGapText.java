/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * The text of a gap question. Every answer is written where it belongs in square brackets, "Ein
 * C-Schlauch ist [15 Meter] lang.", so text and answers cannot disagree in number.
 *
 * <p>The older form wrote a run of underscores for each gap and kept the answers in a list beside the
 * text. However many underscores a run has, it is one gap. That form is still read, and a question saved in
 * it is written in brackets: the n-th run takes the n-th answer, and answers without a run are added to the
 * end.
 */
public final class QuizGapText {
    /** The title every gap question carries in a German station. */
    public static final String TITLE_DE = "Ergänze den Lückentext.";

    /** The title every gap question carries in an English station. */
    public static final String TITLE_EN = "Fill in the gaps.";

    /** What a learner sees in place of each gap. */
    public static final String GAP_MARKER = "___";

    private QuizGapText() {}

    /**
     * A piece of a gap text: plain text, or a gap with the answer it was written with.
     *
     * @param text   the plain text, empty for a gap
     * @param gap    whether this piece is a gap
     * @param answer the gap's answer, null for plain text and for a gap of the older form
     */
    public record Part(String text, boolean gap, @Nullable String answer) {
        static Part plain(String text) {
            return new Part(text, false, null);
        }

        static Part gap(@Nullable String answer) {
            return new Part("", true, answer);
        }

        /**
         * The right variants of a gap, in the order written: its answer split at the bar, so "[Brände|Feuer]" accepts
         * either word. Empty for plain text and for a gap of the older form.
         */
        public List<String> variants() {
            if (answer == null) return List.of();
            return Arrays.stream(answer.split("\\|"))
                    .map(String::strip)
                    .filter(variant -> !variant.isEmpty())
                    .toList();
        }

        /** The variant shown as a gap's solution, the first one written; the answer as written when it has none. */
        public @Nullable String shown() {
            var variants = variants();
            return variants.isEmpty() ? answer : variants.getFirst();
        }
    }

    /**
     * The pieces of a text in order. A bracket that is not closed is read as plain text, and underscores
     * are gaps only in a text without any closed bracket, so a text in brackets may hold an underscore.
     */
    public static List<Part> parse(@Nullable String text) {
        String source = Objects.requireNonNullElse(text, "");
        boolean bracketed = hasClosedBracket(source);
        var parts = new ArrayList<Part>();
        var plain = new StringBuilder();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c == '[') {
                int end = source.indexOf(']', i + 1);
                if (end > i) {
                    flush(parts, plain);
                    parts.add(Part.gap(source.substring(i + 1, end).strip()));
                    i = end + 1;
                    continue;
                }
            }
            if (c == '_' && !bracketed) {
                flush(parts, plain);
                while (i < source.length() && source.charAt(i) == '_') i++;
                parts.add(Part.gap(null));
                continue;
            }
            plain.append(c);
            i++;
        }
        flush(parts, plain);
        return parts;
    }

    private static boolean hasClosedBracket(String source) {
        int open = source.indexOf('[');
        return open >= 0 && source.indexOf(']', open + 1) > open;
    }

    private static void flush(List<Part> parts, StringBuilder plain) {
        if (plain.isEmpty()) return;
        parts.add(Part.plain(plain.toString()));
        plain.setLength(0);
    }

    /** The answers written in brackets, in order, each as its shown variant. */
    public static List<String> answersOf(@Nullable String text) {
        return parse(text).stream()
                .filter(part -> part.gap() && part.answer() != null)
                .map(Part::shown)
                .toList();
    }

    /**
     * The words that count as right in the gap at an index: its variants when the text gives any, otherwise the one
     * answer kept for it.
     */
    public static List<String> acceptedAt(List<List<String>> variants, List<String> answers, int index) {
        if (index < variants.size() && !variants.get(index).isEmpty()) return variants.get(index);
        return index < answers.size() ? List.of(answers.get(index).strip()) : List.of();
    }

    /**
     * The text with a further right variant added to the gap at an index, the gaps counted as {@link #variantsOf}
     * counts them. A variant the gap holds already leaves the text as it is.
     *
     * @return the text with the variant, or {@code null} when there is no such gap or the word cannot stand in a gap
     */
    public static @Nullable String withVariant(@Nullable String text, int gapIndex, String variant) {
        if (!fitsInAGap(variant)) return null;
        var written = new StringBuilder();
        int index = 0;
        boolean found = false;
        for (var part : parse(text)) {
            if (!part.gap()) {
                written.append(part.text());
                continue;
            }
            if (part.answer() == null) return null;
            String answer = part.answer();
            if (index++ == gapIndex) {
                found = true;
                boolean known =
                        part.variants().stream().anyMatch(existing -> existing.equalsIgnoreCase(variant.strip()));
                if (!known) answer = answer + "|" + variant.strip();
            }
            written.append('[').append(answer).append(']');
        }
        return found ? written.toString() : null;
    }

    /** Whether a word can stand in a gap's brackets: not empty and free of the brackets and the bar. */
    public static boolean fitsInAGap(String word) {
        String stripped = word.strip();
        return !stripped.isEmpty() && stripped.chars().noneMatch(c -> c == '[' || c == ']' || c == '|');
    }

    /** The right variants of every gap written in brackets, in order. */
    public static List<List<String>> variantsOf(@Nullable String text) {
        return parse(text).stream()
                .filter(part -> part.gap() && part.answer() != null)
                .map(Part::variants)
                .toList();
    }

    /** How many gaps the text has, in either form. */
    public static int gapCount(@Nullable String text) {
        return (int) parse(text).stream().filter(Part::gap).count();
    }

    /** The text as a learner sees it: every gap a neutral marker, no answer anywhere. */
    public static String withoutAnswers(@Nullable String text) {
        var shown = new StringBuilder();
        for (var part : parse(text)) shown.append(part.gap() ? GAP_MARKER : part.text());
        return shown.toString();
    }

    /**
     * Writes a text of the older form in brackets: the n-th run of underscores takes the n-th answer, a run
     * without an answer becomes "[?]", and answers left over are added to the end.
     */
    public static String fromOlderForm(@Nullable String text, @Nullable List<String> answers) {
        var given = Objects.requireNonNullElse(answers, List.<String>of());
        var written = new StringBuilder();
        int next = 0;
        for (var part : parse(text)) {
            if (!part.gap()) {
                written.append(part.text());
            } else if (part.answer() != null) {
                written.append('[').append(part.answer()).append(']');
            } else {
                written.append('[')
                        .append(next < given.size() ? given.get(next++).strip() : "?")
                        .append(']');
            }
        }
        for (; next < given.size(); next++) {
            if (!written.isEmpty()) written.append(' ');
            written.append('[').append(given.get(next).strip()).append(']');
        }
        return written.toString().strip();
    }

    /**
     * A gap question as it is kept: the text in brackets and the answers taken from it. A text of the older
     * form is written in brackets first; an empty text falls back to the title, where sheets and older
     * questions kept it, unless the title is the fixed one.
     *
     * @param config the config as given
     * @param title  the question's title as given, the text of a sheet row
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when no gap with an answer is left, or a gap has none
     */
    public static QuestionConfig.FillInTheBlank normalized(QuestionConfig.FillInTheBlank config, String title) {
        String text = Objects.requireNonNullElse(config.text(), "");
        if (text.isBlank() && !isFixedTitle(title)) text = title;
        boolean olderForm = parse(text).stream().anyMatch(part -> part.gap() && part.answer() == null);
        if (olderForm || answersOf(text).isEmpty()) text = fromOlderForm(text, config.answers());
        var answers = answersOf(text);
        if (answers.isEmpty()
                || answers.stream().anyMatch(String::isBlank)
                || answers.contains("?")
                || variantsOf(text).stream().anyMatch(List::isEmpty)) {
            throw QuizRefusal.QUIZ_GAP_TEXT_DOES_NOT_FIT.raise();
        }
        return new QuestionConfig.FillInTheBlank(text, answers, config.distractors(), config.pointsPerCorrect());
    }

    /** The text read as a plain sentence: every gap holds its answer, without brackets. */
    public static String plain(@Nullable String text) {
        var shown = new StringBuilder();
        for (var part : parse(text)) {
            shown.append(part.gap() ? Objects.requireNonNullElse(part.shown(), GAP_MARKER) : part.text());
        }
        return shown.toString();
    }

    /**
     * What names a question to a reader who sees only one line of it: for a gap question with the fixed
     * title its sentence, since that title is the same for all of them; otherwise the title.
     *
     * @param title      the question's title
     * @param configJson the question's config as stored
     */
    public static String nameOf(String title, @Nullable String configJson) {
        if (!isFixedTitle(title) || configJson == null) return title;
        try {
            var text = Json.MAPPER.readTree(configJson).path("text").asString("");
            return text.isBlank() ? title : plain(text);
        } catch (RuntimeException e) {
            return title;
        }
    }

    /** Whether a title is the fixed one, which never holds the text of a gap question. */
    public static boolean isFixedTitle(@Nullable String title) {
        return TITLE_DE.equals(title) || TITLE_EN.equals(title);
    }

    /** The fixed title of a gap question in a station's language. */
    public static String titleIn(String language) {
        return "en".equals(language) ? TITLE_EN : TITLE_DE;
    }
}
