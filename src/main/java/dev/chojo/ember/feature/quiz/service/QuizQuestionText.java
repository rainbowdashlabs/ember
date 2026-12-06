/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Writes a question out as plain text for an AI to rewrite: its type, what it asks, and its answers with the
 * right ones marked. A picture is described by its terms only, since the AI does not see it.
 */
final class QuizQuestionText {
    private QuizQuestionText() {}

    /**
     * The question as text.
     *
     * @param question the question to describe
     * @return the description, one fact per line
     */
    static String describe(QuizQuestion question) {
        var text = new StringBuilder("Bestehende Frage\n");
        text.append("Fragetyp: ").append(question.quizQuestionType().name()).append('\n');
        if (!question.title().isBlank())
            text.append("Frage: ").append(question.title()).append('\n');
        if (!question.description().isBlank()) {
            text.append("Beschreibung: ").append(question.description()).append('\n');
        }
        answers(question.config()).forEach(line -> text.append(line).append('\n'));
        return text.toString().stripTrailing();
    }

    private static List<String> answers(QuestionConfig config) {
        return switch (config) {
            case QuestionConfig.MultipleChoice choice ->
                listed(choice.options()).stream()
                        .map(option -> (option.correct() ? "- richtig: " : "- falsch: ") + option.text())
                        .toList();
            case QuestionConfig.TrueFalse trueFalse ->
                List.of("Richtige Antwort: " + (trueFalse.correctAnswer() ? "wahr" : "falsch"));
            case QuestionConfig.FreeAnswer free -> prefixed("Musterantwort: ", free.answers());
            case QuestionConfig.Enumeration enumeration -> prefixed("Zu nennen: ", enumeration.answers());
            case QuestionConfig.Connect connect ->
                listed(connect.pairs()).stream()
                        .map(pair -> "- " + pair.left() + " gehört zu " + pair.right())
                        .toList();
            case QuestionConfig.Ordering ordering -> {
                var items = listed(ordering.items());
                var lines = new ArrayList<String>();
                lines.add("Richtige Reihenfolge:");
                IntStream.range(0, items.size())
                        .mapToObj(index -> (index + 1) + ". " + items.get(index))
                        .forEach(lines::add);
                yield lines;
            }
            case QuestionConfig.FillInTheBlank fill -> {
                var lines = new ArrayList<String>();
                lines.add("Lückentext, die richtigen Wörter stehen in eckigen Klammern: "
                        + Objects.requireNonNullElse(fill.text(), ""));
                lines.addAll(prefixed("Falsches Wort: ", fill.distractors()));
                yield lines;
            }
            case QuestionConfig.ImageText image ->
                image.answer() == null ? List.of() : List.of("Antwort zum Bild: " + image.answer());
            case QuestionConfig.ImageLabel label ->
                terms(
                        label.terms(),
                        listed(label.places()).stream()
                                .map(QuestionConfig.ImageLabel.LabelPlace::termId)
                                .collect(Collectors.toSet()));
            case QuestionConfig.ImageMatch match ->
                terms(
                        match.terms(),
                        listed(match.items()).stream()
                                .map(QuestionConfig.ImageMatch.MatchItem::termId)
                                .collect(Collectors.toSet()));
            case QuestionConfig.Unknown unknown -> List.of();
        };
    }

    private static List<String> terms(List<QuestionConfig.ImageLabel.LabelTerm> terms, Set<String> named) {
        return listed(terms).stream()
                .map(term -> (named.contains(term.id()) ? "- Begriff am Bild: " : "- falscher Begriff: ") + term.text())
                .toList();
    }

    private static List<String> prefixed(String prefix, List<String> values) {
        return listed(values).stream().map(value -> prefix + value).toList();
    }

    private static <T> List<T> listed(List<T> values) {
        return values != null ? values : List.of();
    }
}
