/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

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

        public record ChoiceOption(String text, boolean correct) {}
    }

    record Connect(@Nullable List<Pair> pairs, double pointsPerCorrect) implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : PARTIAL_POINTS_PER_CORRECT;
        }

        @Override
        public int gradableItemCount() {
            return pairs == null ? 0 : pairs.size();
        }

        public record Pair(String left, String right) {}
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
            boolean useDropdown,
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
    }

    record Enumeration(
            @Nullable List<String> answers, int requiredCount, boolean orderedRequired, double pointsPerCorrect)
            implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : PARTIAL_POINTS_PER_CORRECT;
        }

        @Override
        public int gradableItemCount() {
            return answers == null ? 0 : answers.size();
        }
    }

    record FreeAnswer(@Nullable List<String> answers, int lines, double pointsPerCorrect) implements QuestionConfig {
        @Override
        public double pointsPerCorrect() {
            return pointsPerCorrect > 0 ? pointsPerCorrect : 1;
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
