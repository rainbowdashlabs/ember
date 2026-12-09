/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Typed question config records for Jackson deserialization.
 * Each record maps directly to the JSON config structure of its question type.
 * The config class is stored on {@link QuizQuestionType} for direct parsing.
 *
 * <p>A stored config is read leniently, so a list a config of an older version never carried
 * comes back as null rather than empty.
 */
public sealed interface QuestionConfig {
    /**
     * Points per correct item of the types that ask for many small parts: enumerations, connections and orderings.
     */
    double PARTIAL_POINTS_PER_CORRECT = 0.5;

    /** The points an enumeration adds for the right order unless it sets others. */
    double ORDER_POINTS = 1;

    default double pointsPerCorrect() {
        return 1;
    }

    default int gradableItemCount() {
        return 1;
    }

    default double autoPoints() {
        return gradableItemCount() * pointsPerCorrect();
    }

    record MultipleChoice(@Nullable List<ChoiceOption> options, double pointsPerCorrect) implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : 1;
        }

        @Override
        public int gradableItemCount() {
            return options == null
                    ? 0
                    : (int) options.stream().filter(ChoiceOption::correct).count();
        }

        /** The same question with other options; the stored points per correct option stay as they were. */
        public MultipleChoice withOptions(List<ChoiceOption> options) {
            return new MultipleChoice(options, pointsPerCorrect);
        }

        public record ChoiceOption(String text, boolean correct) {}
    }

    /**
     * Terms to pair up. Distractors are further entries on one side that pair with nothing, so that side is longer
     * than the other. Left entries are the pairs' left terms followed by left distractors, right entries the pairs'
     * right terms followed by right distractors; an answer names a left entry by its index there.
     *
     * <p>Distractors that are blank or repeat an entry of their side are dropped, so every entry of a side is
     * distinct.
     *
     * @param pairs            the pairs to find
     * @param distractors      entries that pair with nothing, never null once read
     * @param distractorSide   the side the distractors stand on, right when not set; kept as chosen even while
     *                         there are no distractors yet
     * @param pointsPerCorrect points per correct pair
     */
    record Connect(
            @Nullable List<Pair> pairs,
            List<String> distractors,
            @Nullable Side distractorSide,
            double pointsPerCorrect)
            implements QuestionConfig {

        public Connect {
            distractors = distinctDistractors(pairs, distractors, distractorSide);
        }

        public Connect(@Nullable List<Pair> pairs, double pointsPerCorrect) {
            this(pairs, List.of(), null, pointsPerCorrect);
        }

        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : PARTIAL_POINTS_PER_CORRECT;
        }

        @Override
        public int gradableItemCount() {
            return pairs == null ? 0 : pairs.size();
        }

        /** The same question with other distractors; the stored points per correct pair stay as they were. */
        public Connect withDistractors(List<String> distractors) {
            return new Connect(pairs, distractors, distractorSide, pointsPerCorrect);
        }

        /** The side the distractors stand on. */
        public Side sideOrDefault() {
            return distractorSide == null ? Side.RIGHT : distractorSide;
        }

        /** The left entries: the pairs' left terms, then the left distractors. */
        public List<String> leftEntries() {
            return entries(Side.LEFT, Pair::left);
        }

        /** The right entries: the pairs' right terms, then the right distractors. */
        public List<String> rightEntries() {
            return entries(Side.RIGHT, Pair::right);
        }

        private List<String> entries(Side side, Function<Pair, String> term) {
            var entries = new ArrayList<String>();
            if (pairs != null) pairs.forEach(pair -> entries.add(term.apply(pair)));
            if (sideOrDefault() == side) entries.addAll(distractors);
            return List.copyOf(entries);
        }

        private static List<String> distinctDistractors(
                @Nullable List<Pair> pairs, @Nullable List<String> distractors, @Nullable Side side) {
            if (distractors == null) return List.of();
            var taken = new HashSet<String>();
            if (pairs != null) {
                pairs.stream()
                        .map(pair -> side == Side.LEFT ? pair.left() : pair.right())
                        .filter(Objects::nonNull)
                        .forEach(term -> taken.add(comparable(term)));
            }
            return distractors.stream()
                    .filter(Objects::nonNull)
                    .map(String::strip)
                    .filter(term -> !term.isEmpty() && taken.add(comparable(term)))
                    .toList();
        }

        private static String comparable(String term) {
            return term.strip().toLowerCase(Locale.ROOT);
        }

        public record Pair(String left, String right) {}

        /** A side of a matching question. */
        public enum Side {
            LEFT,
            RIGHT
        }
    }

    record Ordering(@Nullable List<String> items, double pointsPerCorrect) implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : PARTIAL_POINTS_PER_CORRECT;
        }

        @Override
        public int gradableItemCount() {
            return items == null ? 0 : items.size();
        }
    }

    record FillInTheBlank(
            @Nullable String text,
            @Nullable List<String> answers,
            @Nullable List<String> distractors,
            double pointsPerCorrect)
            implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : 1;
        }

        @Override
        public int gradableItemCount() {
            return answers == null ? 0 : answers.size();
        }

        /**
         * Whether the gaps are filled from a list of words rather than typed, which is the case exactly when
         * wrong words are given: they only make sense in a list to choose from.
         */
        public boolean offersWordList() {
            return distractors != null && !distractors.isEmpty();
        }
    }

    /**
     * @param orderPoints the points added for naming every expected answer in its order, when the order counts; one
     *                    when none are set
     */
    record Enumeration(
            @Nullable List<String> answers,
            int requiredCount,
            boolean orderedRequired,
            double pointsPerCorrect,
            double orderPoints)
            implements QuestionConfig {
        /**
         * An enumeration always states how many items it expects: without a number every accepted answer is expected.
         * The number gives the fields a member fills and the points it can reach.
         */
        public Enumeration {
            if (requiredCount <= 0 && answers != null) requiredCount = answers.size();
            if (orderPoints <= 0) orderPoints = ORDER_POINTS;
        }

        /** An enumeration with the default points for the order. */
        public Enumeration(
                @Nullable List<String> answers, int requiredCount, boolean orderedRequired, double pointsPerCorrect) {
            this(answers, requiredCount, orderedRequired, pointsPerCorrect, ORDER_POINTS);
        }

        /** The points for the order a member can earn on top of the answers: none where the order does not count. */
        public double orderBonus() {
            return orderedRequired ? orderPoints : 0;
        }

        @Override
        public double autoPoints() {
            return gradableItemCount() * pointsPerCorrect() + orderBonus();
        }

        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : PARTIAL_POINTS_PER_CORRECT;
        }

        /**
         * The items a member names and earns points for: the expected number when one is set, every answer otherwise.
         * Answers beyond the expected number are alternatives that count as right, not further points.
         */
        @Override
        public int gradableItemCount() {
            int all = answers == null ? 0 : answers.size();
            return requiredCount > 0 ? Math.min(requiredCount, all) : all;
        }
    }

    record FreeAnswer(@Nullable List<String> answers, int lines, double pointsPerCorrect) implements QuestionConfig {
        /** The step a grader moves points in: the points per correct item when set, halves otherwise. */
        public static final double HALF = 0.5;

        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : 1;
        }

        /** The step a grader moves points in: the points per correct item when the question sets them, else halves. */
        public double gradingStep() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : HALF;
        }

        /** The same question asking for the given items, with its points per item as they are stored. */
        public FreeAnswer withAnswers(List<String> items) {
            return new FreeAnswer(List.copyOf(items), lines, pointsPerCorrect);
        }

        @Override
        public int gradableItemCount() {
            return answers == null || answers.isEmpty() ? 1 : answers.size();
        }
    }

    record TrueFalse(boolean correctAnswer) implements QuestionConfig {}

    record ImageText(@Nullable String imageUrl, @Nullable String answer) implements QuestionConfig {}

    /**
     * Terms placed on the question's main picture.
     *
     * <p>Every place takes exactly one term; terms no place names are distractors. Positions and zones
     * are fractions of the picture's width and height, so every rendered size and the printed sheet
     * agree.
     *
     * @param mode             how the learner names a place: by a numbered marker or anywhere on the
     *                         picture, graded against the place's zone
     * @param places           the places, in the order their markers are numbered
     * @param terms            the terms offered, correct ones and distractors alike
     * @param pointsPerCorrect points per correctly placed term, 1 when not set
     */
    record ImageLabel(
            @Nullable LabelMode mode,
            @Nullable List<LabelPlace> places,
            @Nullable List<LabelTerm> terms,
            double pointsPerCorrect)
            implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : 1;
        }

        @Override
        public int gradableItemCount() {
            return places == null ? 0 : places.size();
        }

        /** The mode, markers when the config names none. */
        public LabelMode modeOrDefault() {
            return mode != null ? mode : LabelMode.MARKERS;
        }

        /** How a learner names a place on the picture. */
        public enum LabelMode {
            /** A numbered marker shows each place; the learner puts a term on a marker. */
            MARKERS,
            /** Nothing shows the places; the learner puts a term anywhere and it counts inside its zone. */
            ZONES
        }

        /**
         * One place on the picture.
         *
         * @param id     the place's own id, random so it hints at no term
         * @param x      the marker's horizontal position, a fraction of the width
         * @param y      the marker's vertical position, a fraction of the height
         * @param zone   the area a term counts in when the mode is zones
         * @param termId the term that belongs here
         */
        public record LabelPlace(
                String id, double x, double y, @Nullable LabelZone zone, String termId) {}

        /**
         * An ellipse on the picture, in fractions of its width and height.
         *
         * @param x  the centre's horizontal position
         * @param y  the centre's vertical position
         * @param rx the horizontal radius
         * @param ry the vertical radius
         */
        public record LabelZone(double x, double y, double rx, double ry) {
            /** Whether a point lies inside the ellipse. */
            public boolean contains(double px, double py) {
                if (rx <= 0 || ry <= 0) return false;
                double dx = (px - x) / rx;
                double dy = (py - y) / ry;
                return dx * dx + dy * dy <= 1;
            }
        }

        /**
         * A term offered to place.
         *
         * @param id   the term's own id, random so it hints at no place
         * @param text what the learner reads
         */
        public record LabelTerm(String id, String text) {}
    }

    /**
     * Terms matched to pictures.
     *
     * <p>Every picture takes exactly one term; terms no picture names are distractors. Each picture is a
     * further picture of the question, named by its key; a picture not uploaded yet has no key.
     *
     * @param items            the pictures with the term that belongs to each
     * @param terms            the terms offered, correct ones and distractors alike
     * @param pointsPerCorrect points per correctly matched picture, 1 when not set
     */
    record ImageMatch(
            @Nullable List<MatchItem> items, @Nullable List<ImageLabel.LabelTerm> terms, double pointsPerCorrect)
            implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : 1;
        }

        @Override
        public int gradableItemCount() {
            return items == null ? 0 : items.size();
        }

        /**
         * One picture to match.
         *
         * @param id         the item's own id, random so it hints at no term
         * @param pictureKey the key of the question's further picture it shows, null until one is uploaded
         * @param termId     the term that belongs to it
         */
        public record MatchItem(String id, @Nullable String pictureKey, String termId) {}
    }

    record Unknown() implements QuestionConfig {}
}
