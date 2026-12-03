/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.IntFunction;

/**
 * What a printed test shows below a question's title: the part that differs per question type,
 * as plain values for the sheet template. The template reads {@code kind} to pick the layout.
 *
 * <p>The question sheet shuffles what a reader could otherwise copy from the order (choices, the
 * right-hand side of a pairing, the steps to order and the word bank); the solution sheet keeps
 * the order the question was written in.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
public sealed interface QuizSheetBody {
    int DEFAULT_LINES = 3;
    int DEFAULT_REQUIRED_COUNT = 3;
    double MIN_GAP_WIDTH_CM = 1.5;

    /**
     * Builds the body for a question from its typed config.
     *
     * @param config the question's config; an unreadable one prints nothing below the title
     * @param withAnswers whether the body is for the solution sheet
     */
    static QuizSheetBody of(QuestionConfig config, boolean withAnswers) {
        return of(config, withAnswers, PictureFiles.NONE, new Random());
    }

    /**
     * Builds the body for a question from its typed config, printing further pictures from the files the
     * resolver names.
     *
     * @param config      the question's config; an unreadable one prints nothing below the title
     * @param withAnswers whether the body is for the solution sheet
     * @param pictures    the file each further picture is printed from
     * @param random      what shuffles the options, seeded for a printed sheet so its order can be told again
     */
    static QuizSheetBody of(QuestionConfig config, boolean withAnswers, PictureFiles pictures, Random random) {
        return switch (config) {
            case QuestionConfig.MultipleChoice choice -> Choice.of(choice, withAnswers, random);
            case QuestionConfig.TrueFalse trueFalse -> new TrueFalse(trueFalse.correctAnswer());
            case QuestionConfig.FreeAnswer free ->
                new FreeAnswer(texts(free.answers()), free.lines() > 0 ? free.lines() : DEFAULT_LINES);
            case QuestionConfig.FillInTheBlank blanks -> Gaps.of(blanks, withAnswers, random);
            case QuestionConfig.Connect connect -> Connect.of(connect, withAnswers, random);
            case QuestionConfig.Ordering ordering ->
                new Ordering(shuffledUnless(withAnswers, texts(ordering.items()), random));
            case QuestionConfig.ImageText imageText -> new ImageText(text(imageText.answer()));
            case QuestionConfig.Enumeration enumeration ->
                new Enumeration(
                        texts(enumeration.answers()),
                        enumeration.requiredCount() > 0 ? enumeration.requiredCount() : DEFAULT_REQUIRED_COUNT,
                        enumeration.orderedRequired());
            case QuestionConfig.ImageLabel label -> Labelling.of(label, withAnswers, random);
            case QuestionConfig.ImageMatch match -> Matching.of(match, withAnswers, pictures, random);
            case QuestionConfig.Unknown _ -> new None();
        };
    }

    private static <T> List<T> orEmpty(@Nullable List<T> list) {
        return list == null ? List.of() : list;
    }

    private static String text(@Nullable String value) {
        return Objects.requireNonNullElse(value, "");
    }

    private static List<String> texts(@Nullable List<String> values) {
        return orEmpty(values).stream().map(QuizSheetBody::text).toList();
    }

    private static <T> List<T> shuffledUnless(boolean keepOrder, List<T> list, Random random) {
        var copy = new ArrayList<>(orEmpty(list));
        if (!keepOrder) Collections.shuffle(copy, random);
        return copy;
    }

    /** Choices to tick, with the correct ones marked on the solution sheet. */
    @JsonTypeName("choice")
    record Choice(List<Option> options) implements QuizSheetBody {
        static Choice of(QuestionConfig.MultipleChoice config, boolean withAnswers, Random random) {
            return new Choice(shuffledUnless(
                    withAnswers,
                    orEmpty(config.options()).stream()
                            .map(option -> new Option(text(option.text()), option.correct()))
                            .toList(),
                    random));
        }

        public record Option(String text, boolean correct) {}
    }

    /** A statement to mark as true or false. */
    @JsonTypeName("trueFalse")
    record TrueFalse(boolean correct) implements QuizSheetBody {}

    /** Ruled lines to write on, or the accepted answers on the solution sheet. */
    @JsonTypeName("freeAnswer")
    record FreeAnswer(List<String> answers, int lines) implements QuizSheetBody {}

    /**
     * A text with gaps.
     *
     * @param words the word bank the question sheet offers, shuffled, or empty without one
     * @param parts the text split into its words and its gaps, or empty when the question has no text
     * @param answers the answers in gap order, listed on the solution sheet when there is no text
     * @param gapCount how many bare lines the question sheet draws when there is no text to gap
     */
    @JsonTypeName("gaps")
    record Gaps(List<String> words, List<Part> parts, List<String> answers, int gapCount) implements QuizSheetBody {
        static Gaps of(QuestionConfig.FillInTheBlank config, boolean withAnswers, Random random) {
            List<String> answers = texts(config.answers());
            List<String> distractors = texts(config.distractors());
            String text = Objects.requireNonNullElse(config.text(), "");
            boolean hasText = !text.isBlank();
            boolean hasAnswers = config.answers() != null;
            boolean wordBank = !distractors.isEmpty();
            var words = new ArrayList<>(answers);
            words.addAll(distractors);

            if (withAnswers) {
                if (!hasText || !hasAnswers) return new Gaps(List.of(), List.of(), answers, 0);
                return new Gaps(
                        List.of(),
                        split(text, index -> {
                            String answer = index < answers.size() ? answers.get(index) : "?";
                            Integer number = wordBank ? words.indexOf(answer) + 1 : null;
                            return Part.gap(answer, number, MIN_GAP_WIDTH_CM);
                        }),
                        answers,
                        0);
            }
            if (wordBank) {
                Collections.shuffle(words, random);
                List<Part> parts = hasText ? split(text, _ -> Part.gap(null, null, MIN_GAP_WIDTH_CM)) : List.of();
                return new Gaps(words, parts, answers, 0);
            }
            if (hasText && hasAnswers) {
                return new Gaps(
                        List.of(), split(text, index -> Part.gap(null, null, widthFor(answers, index))), answers, 0);
            }
            return new Gaps(List.of(), List.of(), answers, hasAnswers ? answers.size() : 1);
        }

        /** Room for the answer and a little more, and never less than a short word needs. */
        private static double widthFor(List<String> answers, int index) {
            int length = index < answers.size() ? answers.get(index).length() : 5;
            return Math.max(MIN_GAP_WIDTH_CM, (length + 2) * 0.25);
        }

        /** Splits a text at every run of two or more underscores, asking {@code gap} for each gap in turn. */
        static List<Part> split(String text, IntFunction<Part> gap) {
            var parts = new ArrayList<Part>();
            var segment = new StringBuilder();
            int gapIndex = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) == '_' && i + 1 < text.length() && text.charAt(i + 1) == '_') {
                    if (!segment.isEmpty()) parts.add(Part.text(segment.toString()));
                    segment.setLength(0);
                    while (i + 1 < text.length() && text.charAt(i + 1) == '_') i++;
                    parts.add(gap.apply(gapIndex++));
                } else {
                    segment.append(text.charAt(i));
                }
            }
            if (!segment.isEmpty()) parts.add(Part.text(segment.toString()));
            return parts;
        }

        /**
         * One piece of a gapped text.
         *
         * @param gap whether this piece is a gap rather than text
         * @param text the text, or for a gap on the solution sheet the answer that fills it, {@code null}
         *     for a gap on the question sheet
         * @param number the gap's word in the word bank, or {@code null} without one
         * @param width how wide the question sheet draws the gap, in centimetres
         */
        public record Part(
                boolean gap,
                @Nullable String text,
                @Nullable Integer number,
                double width) {
            static Part text(String text) {
                return new Part(false, text, null, 0);
            }

            static Part gap(@Nullable String answer, @Nullable Integer number, double width) {
                return new Part(true, answer, number, width);
            }
        }
    }

    /** Terms to pair up; the question sheet shuffles the right-hand side. */
    @JsonTypeName("connect")
    record Connect(List<Pair> pairs) implements QuizSheetBody {
        static Connect of(QuestionConfig.Connect config, boolean withAnswers, Random random) {
            var pairs = orEmpty(config.pairs());
            var left =
                    texts(pairs.stream().map(QuestionConfig.Connect.Pair::left).toList());
            var right = shuffledUnless(
                    withAnswers,
                    texts(pairs.stream().map(QuestionConfig.Connect.Pair::right).toList()),
                    random);
            var rows = new ArrayList<Pair>();
            for (int i = 0; i < pairs.size(); i++) rows.add(new Pair(left.get(i), right.get(i)));
            return new Connect(rows);
        }

        public record Pair(String left, String right) {}
    }

    /** Steps to put in order, shuffled on the question sheet and in order on the solution sheet. */
    @JsonTypeName("ordering")
    record Ordering(List<String> items) implements QuizSheetBody {}

    /** A picture to describe, with the expected answer on the solution sheet. */
    @JsonTypeName("imageText")
    record ImageText(String answer) implements QuizSheetBody {}

    /**
     * A number of things to name.
     *
     * @param answers the accepted answers, listed on the solution sheet
     * @param requiredCount how many the question asks for, one line each on the question sheet
     * @param ordered whether the order of the answers counts
     */
    @JsonTypeName("enumeration")
    record Enumeration(List<String> answers, int requiredCount, boolean ordered) implements QuizSheetBody {}

    /**
     * Terms to place on the question's main picture.
     *
     * <p>On the question sheet the terms are numbered and shuffled. With markers the picture shows the
     * numbered markers and every term gets a blank for its marker's number; with zones the picture shows
     * nothing and the learner circles a place and writes the term's number beside it. The solution sheet
     * names the term of every marker, or draws every zone with its term's number.
     *
     * @param zones whether places are zones rather than markers
     * @param marks the numbered markers drawn on the picture, empty for zones
     * @param areas the zones drawn on the solution sheet, labelled with their term's number
     * @param terms the terms in the order they are numbered
     */
    @JsonTypeName("imageLabel")
    record Labelling(boolean zones, List<Mark> marks, List<Area> areas, List<Term> terms) implements QuizSheetBody {
        static Labelling of(QuestionConfig.ImageLabel config, boolean withAnswers, Random random) {
            boolean zones = config.modeOrDefault() == QuestionConfig.ImageLabel.LabelMode.ZONES;
            var places = orEmpty(config.places());
            var markerOf = new HashMap<String, Integer>();
            var marks = new ArrayList<Mark>();
            for (int i = 0; i < places.size(); i++) {
                var place = places.get(i);
                markerOf.put(place.termId(), i + 1);
                if (!zones) marks.add(new Mark(i + 1, place.x(), place.y()));
            }
            var ordered = shuffledUnless(withAnswers, orEmpty(config.terms()), random);
            var terms = new ArrayList<Term>();
            var numberOf = new HashMap<String, Integer>();
            for (int i = 0; i < ordered.size(); i++) {
                var term = ordered.get(i);
                numberOf.put(term.id(), i + 1);
                terms.add(new Term(i + 1, text(term.text()), withAnswers && !zones ? markerOf.get(term.id()) : null));
            }
            var areas = new ArrayList<Area>();
            if (zones && withAnswers) {
                for (var place : places) {
                    var zone = place.zone();
                    Integer number = numberOf.get(place.termId());
                    if (zone != null && number != null) {
                        areas.add(new Area(
                                number, terms.get(number - 1).text(), zone.x(), zone.y(), zone.rx(), zone.ry()));
                    }
                }
            }
            return new Labelling(zones, marks, areas, terms);
        }

        /** A numbered marker, at fractions of the picture's width and height. */
        public record Mark(int number, double x, double y) {}

        /**
         * A zone drawn on the solution sheet, an ellipse in fractions of the picture, with its term's number
         * and text, so the solution reads without looking the number up.
         */
        public record Area(int number, String text, double x, double y, double rx, double ry) {}

        /**
         * A numbered term.
         *
         * @param marker the number of the marker it belongs to, on the solution sheet with markers only
         */
        public record Term(
                int number, String text, @Nullable Integer marker) {}
    }

    /**
     * Pictures to match terms to: lettered pictures, each with a blank for a term's number on the
     * question sheet and its term on the solution sheet, and the numbered terms.
     *
     * @param pictures the pictures in the order they are lettered
     * @param terms    the terms in the order they are numbered
     */
    @JsonTypeName("imageMatch")
    record Matching(List<Picture> pictures, List<Term> terms) implements QuizSheetBody {
        static Matching of(QuestionConfig.ImageMatch config, boolean withAnswers, PictureFiles files, Random random) {
            var textOf = new HashMap<String, String>();
            orEmpty(config.terms()).forEach(term -> textOf.put(term.id(), text(term.text())));
            var items = shuffledUnless(withAnswers, orEmpty(config.items()), random);
            var pictures = new ArrayList<Picture>();
            for (int i = 0; i < items.size(); i++) {
                var item = items.get(i);
                String file = item.pictureKey() != null ? files.fileOf(item.pictureKey()) : null;
                pictures.add(new Picture(letter(i), file, withAnswers ? textOf.get(item.termId()) : null));
            }
            var ordered = shuffledUnless(withAnswers, orEmpty(config.terms()), random);
            var terms = new ArrayList<Term>();
            for (int i = 0; i < ordered.size(); i++)
                terms.add(new Term(i + 1, text(ordered.get(i).text())));
            return new Matching(pictures, terms);
        }

        /**
         * The letter of a picture, as a spreadsheet names its columns: A to Z, then AA, AB and on, the same
         * as the screen shows.
         */
        static String letter(int index) {
            var letters = new StringBuilder();
            for (int rest = index; rest >= 0; rest = rest / 26 - 1) {
                letters.insert(0, (char) ('A' + rest % 26));
            }
            return letters.toString();
        }

        /**
         * A lettered picture.
         *
         * @param file the file it is printed from, null when it has none
         * @param term the term that belongs to it, on the solution sheet only
         */
        public record Picture(
                String letter,
                @Nullable String file,
                @Nullable String term) {}

        /** A numbered term. */
        public record Term(int number, String text) {}
    }

    /** The file a further picture of a question is printed from. */
    @FunctionalInterface
    interface PictureFiles {
        /** No further picture is printed. */
        PictureFiles NONE = key -> null;

        /**
         * The file the picture is printed from, null when it cannot be read.
         *
         * @param pictureKey the picture's key
         */
        @Nullable
        String fileOf(String pictureKey);
    }

    /** Nothing below the title, for a question whose config could not be read. */
    @JsonTypeName("none")
    record None() implements QuizSheetBody {}
}
