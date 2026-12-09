/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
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
            case QuestionConfig.MultipleChoice choice -> choices(choice.options());
            case QuestionConfig.TrueFalse trueFalse ->
                List.of("Richtige Antwort: " + (trueFalse.correctAnswer() ? "wahr" : "falsch"));
            case QuestionConfig.FreeAnswer free -> prefixed("Musterantwort: ", free.answers());
            case QuestionConfig.Enumeration enumeration -> enumeration(enumeration);
            case QuestionConfig.Connect connect -> pairs(connect);
            case QuestionConfig.Ordering ordering -> order(ordering.items());
            case QuestionConfig.FillInTheBlank fill -> gaps(fill.text(), fill.distractors());
            case QuestionConfig.ImageText image -> imageAnswer(image.answer());
            case QuestionConfig.ImageLabel label -> terms(label.terms(), placedTerms(label.places()));
            case QuestionConfig.ImageMatch match -> terms(match.terms(), matchedTerms(match.items()));
            case QuestionConfig.Unknown unknown -> List.of();
        };
    }

    private static List<String> enumeration(QuestionConfig.Enumeration enumeration) {
        var answers = enumeration.answers() == null ? List.<String>of() : enumeration.answers();
        int expected = enumeration.requiredCount() > 0 ? enumeration.requiredCount() : answers.size();
        var lines = new ArrayList<String>();
        lines.add("Erwartet: " + expected
                + (enumeration.orderedRequired()
                        ? " Antworten, in beliebiger Reihenfolge; Zusatzpunkte, wenn alle in dieser Reihenfolge stehen"
                        : " Antworten, in beliebiger Reihenfolge"));
        lines.addAll(prefixed(
                enumeration.orderedRequired()
                        ? "Richtige Antworten in ihrer Reihenfolge: "
                        : "Richtige Antworten, nicht unbedingt alle: ",
                answers));
        return lines;
    }

    private static List<String> choices(@Nullable List<QuestionConfig.MultipleChoice.ChoiceOption> options) {
        if (options == null) return List.of();
        return options.stream()
                .map(option -> (option.correct() ? "- richtig: " : "- falsch: ") + option.text())
                .toList();
    }

    private static List<String> pairs(QuestionConfig.Connect connect) {
        var lines = new ArrayList<String>();
        var pairs = connect.pairs();
        if (pairs != null) pairs.forEach(pair -> lines.add("- " + pair.left() + " gehört zu " + pair.right()));
        var side = connect.sideOrDefault() == QuestionConfig.Connect.Side.LEFT ? "links" : "rechts";
        connect.distractors().forEach(term -> lines.add("- passt zu nichts (" + side + "): " + term));
        return lines;
    }

    private static List<String> order(@Nullable List<String> items) {
        var lines = new ArrayList<String>();
        if (items == null) return lines;
        lines.add("Richtige Reihenfolge:");
        IntStream.range(0, items.size())
                .mapToObj(index -> (index + 1) + ". " + items.get(index))
                .forEach(lines::add);
        return lines;
    }

    private static List<String> gaps(@Nullable String text, @Nullable List<String> distractors) {
        var lines = new ArrayList<String>();
        lines.add(
                "Lückentext, die richtigen Wörter stehen in eckigen Klammern, mehrere richtige Wörter einer Lücke mit |"
                        + " getrennt: " + (text != null ? text : ""));
        lines.addAll(prefixed("Falsches Wort: ", distractors));
        return lines;
    }

    private static Set<String> placedTerms(@Nullable List<QuestionConfig.ImageLabel.LabelPlace> places) {
        if (places == null) return Set.of();
        return places.stream().map(QuestionConfig.ImageLabel.LabelPlace::termId).collect(Collectors.toSet());
    }

    private static Set<String> matchedTerms(@Nullable List<QuestionConfig.ImageMatch.MatchItem> items) {
        if (items == null) return Set.of();
        return items.stream().map(QuestionConfig.ImageMatch.MatchItem::termId).collect(Collectors.toSet());
    }

    private static List<String> imageAnswer(@Nullable String answer) {
        return answer == null ? List.of() : List.of("Antwort zum Bild: " + answer);
    }

    private static List<String> terms(@Nullable List<QuestionConfig.ImageLabel.LabelTerm> terms, Set<String> named) {
        if (terms == null) return List.of();
        return terms.stream()
                .map(term -> (named.contains(term.id()) ? "- Begriff am Bild: " : "- falscher Begriff: ") + term.text())
                .toList();
    }

    private static List<String> prefixed(String prefix, @Nullable List<String> values) {
        if (values == null) return List.of();
        return values.stream().map(value -> prefix + value).toList();
    }
}
