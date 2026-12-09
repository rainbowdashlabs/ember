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
            case QuestionConfig.MultipleChoice choice -> SheetChoice.of(choice, withAnswers, random);
            case QuestionConfig.TrueFalse trueFalse -> new SheetTrueFalse(trueFalse.correctAnswer());
            case QuestionConfig.FreeAnswer free ->
                new SheetFreeAnswer(texts(free.answers()), free.lines() > 0 ? free.lines() : DEFAULT_LINES);
            case QuestionConfig.FillInTheBlank blanks -> SheetGaps.of(blanks, withAnswers, random);
            case QuestionConfig.Connect connect -> SheetConnect.of(connect, withAnswers, random);
            case QuestionConfig.Ordering ordering -> SheetOrdering.of(ordering, withAnswers, random);
            case QuestionConfig.ImageText imageText -> new SheetImageText(text(imageText.answer()));
            case QuestionConfig.Enumeration enumeration ->
                new SheetEnumeration(
                        texts(enumeration.answers()),
                        enumeration.requiredCount() > 0 ? enumeration.requiredCount() : DEFAULT_REQUIRED_COUNT,
                        enumeration.orderedRequired());
            case QuestionConfig.ImageLabel label -> SheetLabelling.of(label, withAnswers, random);
            case QuestionConfig.ImageMatch match -> SheetMatching.of(match, withAnswers, pictures, random);
            case QuestionConfig.Unknown _ -> new SheetNone();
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
    record SheetChoice(List<SheetOption> options) implements QuizSheetBody {
        static SheetChoice of(QuestionConfig.MultipleChoice config, boolean withAnswers, Random random) {
            var options = orEmpty(config.options());
            var printed = new ArrayList<SheetOption>();
            for (int i = 0; i < options.size(); i++) {
                printed.add(new SheetOption(
                        text(options.get(i).text()), options.get(i).correct(), i));
            }
            return new SheetChoice(shuffledUnless(withAnswers, printed, random));
        }

        /**
         * A choice as printed.
         *
         * @param index the option's place in the question's config, which an entered tick is mapped back to
         */
        public record SheetOption(String text, boolean correct, int index) {}
    }

    /** A statement to mark as true or false. */
    @JsonTypeName("trueFalse")
    record SheetTrueFalse(boolean correct) implements QuizSheetBody {}

    /** Ruled lines to write on, or the accepted answers on the solution sheet. */
    @JsonTypeName("freeAnswer")
    record SheetFreeAnswer(List<String> answers, int lines) implements QuizSheetBody {}

    /**
     * A text with gaps.
     *
     * @param words the word bank the question sheet offers, shuffled, or empty without one
     * @param parts the text split into its words and its gaps, or empty when the question has no text
     * @param answers the answers in gap order, listed on the solution sheet when there is no text
     * @param gapCount how many bare lines the question sheet draws when there is no text to gap
     */
    @JsonTypeName("gaps")
    record SheetGaps(List<String> words, List<SheetGapPart> parts, List<String> answers, int gapCount)
            implements QuizSheetBody {
        static SheetGaps of(QuestionConfig.FillInTheBlank config, boolean withAnswers, Random random) {
            List<String> answers = texts(config.answers());
            List<String> distractors = texts(config.distractors());
            String text = Objects.requireNonNullElse(config.text(), "");
            boolean hasText = !text.isBlank();
            boolean hasAnswers = config.answers() != null;
            boolean wordBank = config.offersWordList();
            var words = new ArrayList<>(answers);
            words.addAll(distractors);

            if (withAnswers) {
                if (!hasText || !hasAnswers) return new SheetGaps(List.of(), List.of(), answers, 0);
                var variants = QuizGapText.variantsOf(text);
                return new SheetGaps(
                        List.of(),
                        split(text, index -> {
                            String answer = index < answers.size() ? answers.get(index) : "?";
                            Integer number = wordBank ? words.indexOf(answer) + 1 : null;
                            String shown = wordBank
                                            || index >= variants.size()
                                            || variants.get(index).size() < 2
                                    ? answer
                                    : String.join(" / ", variants.get(index));
                            return SheetGapPart.gap(shown, number, MIN_GAP_WIDTH_CM);
                        }),
                        answers,
                        0);
            }
            if (wordBank) {
                Collections.shuffle(words, random);
                List<SheetGapPart> parts =
                        hasText ? split(text, _ -> SheetGapPart.gap(null, null, MIN_GAP_WIDTH_CM)) : List.of();
                return new SheetGaps(words, parts, answers, 0);
            }
            if (hasText && hasAnswers) {
                return new SheetGaps(
                        List.of(),
                        split(text, index -> SheetGapPart.gap(null, null, widthFor(answers, index))),
                        answers,
                        0);
            }
            return new SheetGaps(List.of(), List.of(), answers, hasAnswers ? answers.size() : 1);
        }

        /** Room for the answer and a little more, and never less than a short word needs. */
        private static double widthFor(List<String> answers, int index) {
            int length = index < answers.size() ? answers.get(index).length() : 5;
            return Math.max(MIN_GAP_WIDTH_CM, (length + 2) * 0.25);
        }

        /** Splits a text at every run of two or more underscores, asking {@code gap} for each gap in turn. */
        static List<SheetGapPart> split(String text, IntFunction<SheetGapPart> gap) {
            var parts = new ArrayList<SheetGapPart>();
            int gapIndex = 0;
            for (var part : QuizGapText.parse(text)) {
                parts.add(part.gap() ? gap.apply(gapIndex++) : SheetGapPart.text(part.text()));
            }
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
        public record SheetGapPart(
                boolean gap,
                @Nullable String text,
                @Nullable Integer number,
                double width) {
            static SheetGapPart text(String text) {
                return new SheetGapPart(false, text, null, 0);
            }

            static SheetGapPart gap(@Nullable String answer, @Nullable Integer number, double width) {
                return new SheetGapPart(true, answer, number, width);
            }
        }
    }

    /**
     * Terms to pair up. The question sheet shuffles the right-hand side, and the left-hand side too when the
     * distractors stand there, so their place does not give them away. The solution sheet keeps the written order.
     *
     * @param pairs       the pairs in the order they were written, for the solution sheet
     * @param left        the left entries as printed
     * @param right       the right entries as printed
     * @param distractors the entries that pair with nothing, for the solution sheet
     */
    @JsonTypeName("connect")
    record SheetConnect(List<SheetPair> pairs, List<SheetEntry> left, List<SheetEntry> right, List<String> distractors)
            implements QuizSheetBody {
        static SheetConnect of(QuestionConfig.Connect config, boolean withAnswers, Random random) {
            var leftTexts = texts(config.leftEntries());
            var rightTexts = texts(config.rightEntries());
            var right = printed(rightTexts, shuffledUnless(withAnswers, indices(rightTexts.size()), random));
            boolean leftDistractors = config.sideOrDefault() == QuestionConfig.Connect.Side.LEFT
                    && !config.distractors().isEmpty();
            var leftOrder = leftDistractors
                    ? shuffledUnless(withAnswers, indices(leftTexts.size()), random)
                    : indices(leftTexts.size());
            var pairs = orEmpty(config.pairs()).stream()
                    .map(pair -> new SheetPair(text(pair.left()), text(pair.right())))
                    .toList();
            return new SheetConnect(pairs, printed(leftTexts, leftOrder), right, texts(config.distractors()));
        }

        private static List<Integer> indices(int size) {
            var indices = new ArrayList<Integer>();
            for (int i = 0; i < size; i++) indices.add(i);
            return indices;
        }

        private static List<SheetEntry> printed(List<String> texts, List<Integer> order) {
            return order.stream()
                    .map(index -> new SheetEntry(texts.get(index), index))
                    .toList();
        }

        public record SheetPair(String left, String right) {}

        /**
         * An entry as printed.
         *
         * @param index the entry's place among the entries of its side, which an entered line is mapped back to
         */
        public record SheetEntry(String text, int index) {}
    }

    /**
     * Steps to put in order, shuffled on the question sheet and in order on the solution sheet. {@code order}
     * holds the place of each printed step in the question's config, which an entered order is mapped back to.
     */
    @JsonTypeName("ordering")
    record SheetOrdering(List<String> items, List<Integer> order) implements QuizSheetBody {
        static SheetOrdering of(QuestionConfig.Ordering config, boolean withAnswers, Random random) {
            var items = texts(config.items());
            var indices = new ArrayList<Integer>();
            for (int i = 0; i < items.size(); i++) indices.add(i);
            var order = shuffledUnless(withAnswers, indices, random);
            return new SheetOrdering(order.stream().map(items::get).toList(), order);
        }
    }

    /** A picture to describe, with the expected answer on the solution sheet. */
    @JsonTypeName("imageText")
    record SheetImageText(String answer) implements QuizSheetBody {}

    /**
     * A number of things to name.
     *
     * @param answers the accepted answers, listed on the solution sheet
     * @param requiredCount how many the question asks for, one line each on the question sheet
     * @param ordered whether the order of the answers counts
     */
    @JsonTypeName("enumeration")
    record SheetEnumeration(List<String> answers, int requiredCount, boolean ordered) implements QuizSheetBody {}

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
    record SheetLabelling(boolean zones, List<SheetMark> marks, List<SheetArea> areas, List<SheetLabelTerm> terms)
            implements QuizSheetBody {
        static SheetLabelling of(QuestionConfig.ImageLabel config, boolean withAnswers, Random random) {
            boolean zones = config.modeOrDefault() == QuestionConfig.ImageLabel.LabelMode.ZONES;
            var places = orEmpty(config.places());
            var markerOf = new HashMap<String, Integer>();
            var marks = new ArrayList<SheetMark>();
            for (int i = 0; i < places.size(); i++) {
                var place = places.get(i);
                markerOf.put(place.termId(), i + 1);
                if (!zones) marks.add(new SheetMark(i + 1, place.x(), place.y(), place.id()));
            }
            var ordered = shuffledUnless(withAnswers, orEmpty(config.terms()), random);
            var terms = new ArrayList<SheetLabelTerm>();
            var numberOf = new HashMap<String, Integer>();
            for (int i = 0; i < ordered.size(); i++) {
                var term = ordered.get(i);
                numberOf.put(term.id(), i + 1);
                terms.add(new SheetLabelTerm(
                        i + 1, text(term.text()), withAnswers && !zones ? markerOf.get(term.id()) : null, term.id()));
            }
            var areas = new ArrayList<SheetArea>();
            if (zones && withAnswers) {
                for (var place : places) {
                    var zone = place.zone();
                    Integer number = numberOf.get(place.termId());
                    if (zone != null && number != null) {
                        areas.add(new SheetArea(
                                number, terms.get(number - 1).text(), zone.x(), zone.y(), zone.rx(), zone.ry()));
                    }
                }
            }
            return new SheetLabelling(zones, marks, areas, terms);
        }

        /** A numbered marker, at fractions of the picture's width and height. */
        public record SheetMark(int number, double x, double y, String placeId) {}

        /**
         * A zone drawn on the solution sheet, an ellipse in fractions of the picture, with its term's number
         * and text, so the solution reads without looking the number up.
         */
        public record SheetArea(int number, String text, double x, double y, double rx, double ry) {}

        /**
         * A numbered term.
         *
         * @param marker the number of the marker it belongs to, on the solution sheet with markers only
         * @param id     the term's id, which an entered answer names
         */
        public record SheetLabelTerm(
                int number, String text, @Nullable Integer marker, String id) {}
    }

    /**
     * Pictures to match terms to: lettered pictures, each with a blank for a term's number on the
     * question sheet and its term on the solution sheet, and the numbered terms.
     *
     * @param pictures the pictures in the order they are lettered
     * @param terms    the terms in the order they are numbered
     */
    @JsonTypeName("imageMatch")
    record SheetMatching(List<SheetPicture> pictures, List<SheetMatchTerm> terms) implements QuizSheetBody {
        static SheetMatching of(
                QuestionConfig.ImageMatch config, boolean withAnswers, PictureFiles files, Random random) {
            var textOf = new HashMap<String, String>();
            orEmpty(config.terms()).forEach(term -> textOf.put(term.id(), text(term.text())));
            var items = shuffledUnless(withAnswers, orEmpty(config.items()), random);
            var pictures = new ArrayList<SheetPicture>();
            for (int i = 0; i < items.size(); i++) {
                var item = items.get(i);
                String key = item.pictureKey();
                String file = key != null ? files.fileOf(key) : null;
                pictures.add(
                        new SheetPicture(letter(i), file, withAnswers ? textOf.get(item.termId()) : null, item.id()));
            }
            var ordered = shuffledUnless(withAnswers, orEmpty(config.terms()), random);
            var terms = new ArrayList<SheetMatchTerm>();
            for (int i = 0; i < ordered.size(); i++) {
                terms.add(new SheetMatchTerm(
                        i + 1, text(ordered.get(i).text()), ordered.get(i).id()));
            }
            return new SheetMatching(pictures, terms);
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
         * @param term   the term that belongs to it, on the solution sheet only
         * @param itemId the picture item's id, which an entered answer names
         */
        public record SheetPicture(
                String letter,
                @Nullable String file,
                @Nullable String term,
                String itemId) {}

        /**
         * A numbered term.
         *
         * @param id the term's id, which an entered answer names
         */
        public record SheetMatchTerm(int number, String text, String id) {}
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
    record SheetNone() implements QuizSheetBody {}
}
