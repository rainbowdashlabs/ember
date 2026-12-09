/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Answer-free projection of a {@link QuestionConfig}, served to members who may take a
 * test but must not see the solution. One variant per question type; the variant carries
 * exactly the fields the question renderer needs and nothing that would reveal the
 * correct answer.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public sealed interface QuizQuestionConfigView {

    /**
     * Config for types whose renderer needs nothing beyond the question itself.
     */
    record EmptyView() implements QuizQuestionConfigView {}

    /**
     * @param options     the selectable options, stripped of their correct marker
     * @param multiSelect whether more than one option is correct, so the renderer can
     *                    offer checkboxes instead of radio buttons
     */
    record MultipleChoiceView(List<ChoiceOptionView> options, boolean multiSelect) implements QuizQuestionConfigView {

        /**
         * @param text the option label
         */
        public record ChoiceOptionView(String text) {}
    }

    /**
     * @param lines the number of answer lines to render
     */
    record FreeAnswerView(int lines) implements QuizQuestionConfigView {}

    /**
     * @param text     the gapped text
     * @param wordBank every word offered for the gaps, correct answers and distractors mixed together, or
     *                 none where the gaps are typed
     * @param gapCount the number of gaps to fill
     */
    record FillInTheBlankView(String text, List<String> wordBank, int gapCount) implements QuizQuestionConfigView {}

    /**
     * @param leftItems  the items to connect from
     * @param rightItems the items to connect to, in config order; an attempt puts them in its own order
     *                   them for display
     */
    record ConnectView(List<String> leftItems, List<String> rightItems) implements QuizQuestionConfigView {}

    /**
     * @param items the items to bring into the right order
     */
    record OrderingView(List<String> items) implements QuizQuestionConfigView {}

    /**
     * @param requiredCount how many entries the member has to name, every accepted answer where the question sets no
     *                      number, so the member gets one field per entry
     */
    record EnumerationView(int requiredCount) implements QuizQuestionConfigView {}

    /**
     * A picture to label: in marker mode the numbered markers without their terms, in zone mode no
     * places at all, and the terms; the order the attempt shows them in comes with the attempt.
     *
     * @param mode   how a place is named
     * @param places the markers in their numbered order, empty in zone mode
     * @param terms  the terms offered, in config order; an attempt puts them in its own order
     */
    record ImageLabelView(QuestionConfig.ImageLabel.LabelMode mode, List<MarkerView> places, List<TermView> terms)
            implements QuizQuestionConfigView {

        /**
         * A numbered marker.
         *
         * @param id the place's id, which the answer names
         * @param x  the horizontal position, a fraction of the width
         * @param y  the vertical position, a fraction of the height
         */
        public record MarkerView(String id, double x, double y) {}
    }

    /**
     * Pictures to match: each with its key but without its term. The attempt's own order of pictures and
     * terms comes with the attempt, so the config order hints at nothing on screen.
     *
     * @param items the pictures, in config order; an attempt puts them in its own order
     * @param terms the terms offered, in config order; an attempt puts them in its own order
     */
    record ImageMatchView(List<MatchItemView> items, List<TermView> terms) implements QuizQuestionConfigView {

        /**
         * A picture to match.
         *
         * @param id         the item's id, which the answer names
         * @param pictureKey the key of the picture to show, null when none is uploaded
         */
        public record MatchItemView(String id, @Nullable String pictureKey) {}
    }

    /**
     * A term offered to place or match.
     *
     * @param id   the term's id, which the answer names
     * @param text what the learner reads
     */
    record TermView(String id, String text) {}
}
