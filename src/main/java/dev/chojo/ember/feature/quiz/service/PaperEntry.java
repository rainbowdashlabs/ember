/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * A printed sheet as the entry page shows it: every question in the order and shuffle it was printed
 * with, beside the same question with its answers.
 *
 * @param code       the sheet's code
 * @param testId     the test it was printed from
 * @param testTitle  the test's title
 * @param memberId   the person it was printed for, null for a blank sheet
 * @param memberName that person's name
 * @param attemptId  the attempt its answers were entered as, null until then
 * @param voided     whether the sheet was voided
 * @param questions  the questions as printed
 * @param attempts   who already has an attempt at the test (only the named person for a sheet printed for one), while the sheet takes answers
 */
public record PaperEntry(
        String code,
        int testId,
        String testTitle,
        @Nullable Integer memberId,
        @Nullable String memberName,
        @Nullable Integer attemptId,
        boolean voided,
        List<EntryQuestion> questions,
        List<WriterAttempt> attempts) {

    /**
     * A person who already has an attempt at the test, which entering a sheet for them would be refused for.
     *
     * @param memberId  the person
     * @param attemptId their attempt
     */
    public record WriterAttempt(int memberId, int attemptId) {}

    /**
     * One question of a sheet.
     *
     * @param number     its number on the sheet
     * @param questionId the question it was printed from
     * @param type       its type
     * @param title      its title
     * @param points     what it was worth when printed
     * @param hasImage   whether the question has a main picture, which the entry page shows
     * @param printed    what the sheet shows, in the printed order; a matching picture's file is its key
     * @param key        the same question with its answers, as the solution sheet shows it
     */
    public record EntryQuestion(
            int number,
            int questionId,
            QuizQuestionType type,
            String title,
            double points,
            boolean hasImage,
            QuizSheetBody printed,
            QuizSheetBody key) {}

    /**
     * What was written on a sheet, as it reads on paper.
     *
     * @param memberId the person who wrote it, needed for a blank sheet
     * @param answers  the answer to each question, by its number on the sheet
     */
    public record Request(
            @Nullable Integer memberId, @Nullable Map<Integer, Written> answers) {}

    /**
     * What was written for one question, in the terms of the printed sheet. Only the part that fits the
     * question's type is read.
     *
     * @param ticked      the printed positions of the choices ticked, from zero
     * @param value       true or false as marked
     * @param gaps        the word written into each gap, by the gap's index
     * @param connections the printed position of the right-hand item each left-hand item was joined to
     * @param order       the number written beside each printed step, by the step's printed position
     * @param markers     the marker number written beside each term, by the term's id
     * @param points      where a term was circled on the picture, by the term's id
     * @param letters     the term number written under each picture, by the picture item's id
     * @param items       the things named, in the order written
     * @param text        the text written
     */
    public record Written(
            @Nullable List<Integer> ticked,
            @Nullable Boolean value,
            @Nullable Map<String, String> gaps,
            @Nullable Map<String, Integer> connections,
            @Nullable Map<String, Integer> order,
            @Nullable Map<String, Integer> markers,
            @Nullable Map<String, Point> points,
            @Nullable Map<String, Integer> letters,
            @Nullable List<String> items,
            @Nullable String text) {}

    /**
     * A point on a picture, in fractions of its width and height.
     */
    public record Point(double x, double y) {}
}
