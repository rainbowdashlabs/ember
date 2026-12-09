/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionConfigView;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionView;
import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Strips the solution out of a question so it can be handed to the member taking the
 * test. The projection is driven by the question type, not by the stored config variant:
 * a question whose config failed to parse still renders, it just falls back to the empty
 * defaults for its type.
 */
@Singleton
public class QuizQuestionSanitizer {

    private static final int DEFAULT_FREE_ANSWER_LINES = 3;
    private static final int DEFAULT_ENUMERATION_REQUIRED_COUNT = 3;

    /**
     * Projects a question onto its answer-free view.
     */
    public QuizQuestionView sanitize(QuizQuestion question) {
        return new QuizQuestionView(
                question.id(),
                question.catalogId(),
                question.categoryId(),
                question.quizQuestionType(),
                question.title(),
                question.description(),
                question.imageUrl(),
                question.points(),
                question.position(),
                sanitizeConfig(question.quizQuestionType(), question.config()));
    }

    /**
     * Projects a question config onto the answer-free view its type prescribes.
     */
    public QuizQuestionConfigView sanitizeConfig(QuizQuestionType type, QuestionConfig config) {
        return switch (type) {
            case MULTIPLE_CHOICE -> multipleChoice(config);
            case FREE_ANSWER -> freeAnswer(config);
            case FILL_IN_THE_BLANK -> fillInTheBlank(config);
            case CONNECT -> connect(config);
            case ORDERING -> ordering(config);
            case ENUMERATION -> enumeration(config);
            case IMAGE_LABEL -> imageLabel(config);
            case IMAGE_MATCH -> imageMatch(config);
            case TRUE_FALSE, IMAGE_TEXT -> new QuizQuestionConfigView.EmptyView();
        };
    }

    private QuizQuestionConfigView multipleChoice(QuestionConfig config) {
        var choices = config instanceof QuestionConfig.MultipleChoice choice ? choice.options() : null;
        if (choices == null) {
            return new QuizQuestionConfigView.MultipleChoiceView(List.of(), false);
        }
        var options = choices.stream()
                .map(option -> new QuizQuestionConfigView.MultipleChoiceView.ChoiceOptionView(option.text()))
                .toList();
        long correct = choices.stream()
                .filter(QuestionConfig.MultipleChoice.ChoiceOption::correct)
                .count();
        return new QuizQuestionConfigView.MultipleChoiceView(options, correct > 1);
    }

    private QuizQuestionConfigView freeAnswer(QuestionConfig config) {
        if (!(config instanceof QuestionConfig.FreeAnswer free)) {
            return new QuizQuestionConfigView.FreeAnswerView(DEFAULT_FREE_ANSWER_LINES);
        }
        return new QuizQuestionConfigView.FreeAnswerView(free.lines());
    }

    private QuizQuestionConfigView fillInTheBlank(QuestionConfig config) {
        if (!(config instanceof QuestionConfig.FillInTheBlank fill)) {
            return new QuizQuestionConfigView.FillInTheBlankView("", List.of(), 0);
        }
        var wordBank = new ArrayList<String>();
        if (fill.offersWordList()) {
            wordBank.addAll(Objects.requireNonNullElse(fill.answers(), List.<String>of()));
            wordBank.addAll(Objects.requireNonNullElse(fill.distractors(), List.<String>of()));
            Collections.shuffle(wordBank);
        }
        return new QuizQuestionConfigView.FillInTheBlankView(
                QuizGapText.withoutAnswers(fill.text()), wordBank, QuizGapText.gapCount(fill.text()));
    }

    private QuizQuestionConfigView connect(QuestionConfig config) {
        if (!(config instanceof QuestionConfig.Connect connect)) {
            return new QuizQuestionConfigView.ConnectView(List.of(), List.of());
        }
        return new QuizQuestionConfigView.ConnectView(connect.leftEntries(), connect.rightEntries());
    }

    /**
     * The picture to label without the answer: markers carry no term, zones are left out entirely, and
     * the terms come in a random order, so their order hints at no place. The order a test shows them in
     * comes with the attempt and places them by id.
     */
    private QuizQuestionConfigView imageLabel(QuestionConfig config) {
        if (!(config instanceof QuestionConfig.ImageLabel label)) {
            return new QuizQuestionConfigView.ImageLabelView(
                    QuestionConfig.ImageLabel.LabelMode.MARKERS, List.of(), List.of());
        }
        var mode = label.modeOrDefault();
        var places = mode == QuestionConfig.ImageLabel.LabelMode.ZONES
                ? List.<QuizQuestionConfigView.ImageLabelView.MarkerView>of()
                : Objects.requireNonNullElse(label.places(), List.<QuestionConfig.ImageLabel.LabelPlace>of()).stream()
                        .map(place ->
                                new QuizQuestionConfigView.ImageLabelView.MarkerView(place.id(), place.x(), place.y()))
                        .toList();
        var terms = new ArrayList<>(
                Objects.requireNonNullElse(label.terms(), List.<QuestionConfig.ImageLabel.LabelTerm>of()).stream()
                        .map(term -> new QuizQuestionConfigView.TermView(term.id(), term.text()))
                        .toList());
        Collections.shuffle(terms);
        return new QuizQuestionConfigView.ImageLabelView(mode, places, List.copyOf(terms));
    }

    /**
     * The pictures to match without the answer: each picture keeps its key but not its term, and both
     * the pictures and the terms come in a random order, since config order pairs them up. The order a test
     * shows them in comes with the attempt and places them by id.
     */
    private QuizQuestionConfigView imageMatch(QuestionConfig config) {
        if (!(config instanceof QuestionConfig.ImageMatch match)) {
            return new QuizQuestionConfigView.ImageMatchView(List.of(), List.of());
        }
        var items = new ArrayList<>(
                Objects.requireNonNullElse(match.items(), List.<QuestionConfig.ImageMatch.MatchItem>of()).stream()
                        .map(item ->
                                new QuizQuestionConfigView.ImageMatchView.MatchItemView(item.id(), item.pictureKey()))
                        .toList());
        var terms = new ArrayList<>(
                Objects.requireNonNullElse(match.terms(), List.<QuestionConfig.ImageLabel.LabelTerm>of()).stream()
                        .map(term -> new QuizQuestionConfigView.TermView(term.id(), term.text()))
                        .toList());
        Collections.shuffle(items);
        Collections.shuffle(terms);
        return new QuizQuestionConfigView.ImageMatchView(List.copyOf(items), List.copyOf(terms));
    }

    private QuizQuestionConfigView ordering(QuestionConfig config) {
        var items = config instanceof QuestionConfig.Ordering order ? order.items() : null;
        return new QuizQuestionConfigView.OrderingView(Objects.requireNonNullElse(items, List.of()));
    }

    private QuizQuestionConfigView enumeration(QuestionConfig config) {
        if (!(config instanceof QuestionConfig.Enumeration enumeration)) {
            return new QuizQuestionConfigView.EnumerationView(DEFAULT_ENUMERATION_REQUIRED_COUNT);
        }
        int accepted = Objects.requireNonNullElse(enumeration.answers(), List.<String>of())
                .size();
        int expected = enumeration.requiredCount() > 0 ? enumeration.requiredCount() : accepted;
        return new QuizQuestionConfigView.EnumerationView(expected > 0 ? expected : DEFAULT_ENUMERATION_REQUIRED_COUNT);
    }
}
