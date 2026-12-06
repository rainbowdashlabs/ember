/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;

import java.util.List;
import java.util.Map;

/**
 * The order an attempt shows the answers of its questions in. It is drawn from the attempt's seed and each
 * question's number with the same code that shuffles a printed sheet, so the screen, the solution and a
 * sheet entered as the attempt show the same order.
 */
public final class QuizAttemptOrder {
    private QuizAttemptOrder() {}

    /**
     * The order of every question of an attempt whose question is still known.
     *
     * @param seed      the attempt's seed
     * @param questions the attempt's questions, numbered by their position from one
     * @param byId      the questions in full, by id
     * @return one order per attempt question
     */
    public static List<QuestionOrder> of(
            long seed, List<QuizTestAttemptQuestion> questions, Map<Integer, QuizQuestion> byId) {
        return questions.stream()
                .filter(question -> byId.containsKey(question.questionId()))
                .map(question -> orderOf(seed, question.position() + 1, byId.get(question.questionId())))
                .toList();
    }

    /**
     * The order of one question shown under a number.
     */
    static QuestionOrder orderOf(long seed, int number, QuizQuestion question) {
        var body = QuizSheetBody.of(question.config(), false, key -> key, QuizPdfService.shuffleOf(seed, number));
        return switch (body) {
            case QuizSheetBody.SheetChoice choice ->
                QuestionOrder.indices(
                        question.id(),
                        choice.options().stream()
                                .map(QuizSheetBody.SheetChoice.SheetOption::index)
                                .toList());
            case QuizSheetBody.SheetConnect connect ->
                new QuestionOrder(
                        question.id(),
                        connect.right().stream()
                                .map(QuizSheetBody.SheetConnect.SheetEntry::index)
                                .toList(),
                        List.of(),
                        List.of(),
                        List.of(),
                        connect.left().stream()
                                .map(QuizSheetBody.SheetConnect.SheetEntry::index)
                                .toList());
            case QuizSheetBody.SheetOrdering ordering -> QuestionOrder.indices(question.id(), ordering.order());
            case QuizSheetBody.SheetGaps gaps ->
                new QuestionOrder(question.id(), List.of(), List.of(), List.of(), gaps.words(), List.of());
            case QuizSheetBody.SheetLabelling labelling ->
                new QuestionOrder(
                        question.id(),
                        List.of(),
                        labelling.terms().stream()
                                .map(QuizSheetBody.SheetLabelling.SheetLabelTerm::id)
                                .toList(),
                        List.of(),
                        List.of(),
                        List.of());
            case QuizSheetBody.SheetMatching matching ->
                new QuestionOrder(
                        question.id(),
                        List.of(),
                        matching.terms().stream()
                                .map(QuizSheetBody.SheetMatching.SheetMatchTerm::id)
                                .toList(),
                        matching.pictures().stream()
                                .map(QuizSheetBody.SheetMatching.SheetPicture::itemId)
                                .toList(),
                        List.of(),
                        List.of());
            default -> new QuestionOrder(question.id(), List.of(), List.of(), List.of(), List.of(), List.of());
        };
    }

    /**
     * How one question of an attempt is shown.
     *
     * @param questionId the question
     * @param indices    the config positions of its options, right entries or steps in the order shown
     * @param terms      the ids of its terms in the order shown, for labelling and matching
     * @param items      the ids of its matching pictures in the order shown
     * @param words      the word list of a gap question in the order shown, empty where it has none
     * @param left       the config positions of the left entries of a matching question in the order shown, empty
     *                   where it has none
     */
    public record QuestionOrder(
            int questionId,
            List<Integer> indices,
            List<String> terms,
            List<String> items,
            List<String> words,
            List<Integer> left) {
        static QuestionOrder indices(int questionId, List<Integer> indices) {
            return new QuestionOrder(questionId, indices, List.of(), List.of(), List.of(), List.of());
        }
    }
}
