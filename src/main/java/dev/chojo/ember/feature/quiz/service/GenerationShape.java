/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * How the questions an AI writes are built, as ranges per part of a question. Each type reads only the parts it has,
 * and a part left out takes the type's default, which matches what the AI wrote before the parts could be chosen.
 *
 * @param right       right answers of a multiple-choice question
 * @param wrong       wrong answers of a multiple-choice question, or wrong words of a gap text
 * @param samples     sample answers of a free answer
 * @param expected    items an enumeration expects a member to name
 * @param accepted    answers an enumeration counts as right, at least as many as it expects
 * @param ordered     whether an enumeration counts its items only in their order
 * @param sentences   sentences of a gap text
 * @param gaps        gaps per sentence of a gap text
 * @param wrongWords  whether a gap text offers wrong words beside the right ones
 * @param pairs       pairs of a matching question
 * @param distractors entries of a matching question that pair with nothing
 * @param steps       steps of an ordering question
 */
public record GenerationShape(
        @Nullable ShapeRange right,
        @Nullable ShapeRange wrong,
        @Nullable ShapeRange samples,
        @Nullable ShapeRange expected,
        @Nullable ShapeRange accepted,
        @Nullable Boolean ordered,
        @Nullable ShapeRange sentences,
        @Nullable ShapeRange gaps,
        @Nullable Boolean wrongWords,
        @Nullable ShapeRange pairs,
        @Nullable ShapeRange distractors,
        @Nullable ShapeRange steps) {

    /** The parts of a multiple-choice question: one to four right answers and at least two wrong ones. */
    private static final ShapeRange RIGHT_LIMITS = new ShapeRange(1, 4);

    private static final ShapeRange WRONG_CHOICE_LIMITS = new ShapeRange(2, 8);
    private static final ShapeRange WRONG_WORD_LIMITS = new ShapeRange(1, 10);
    private static final ShapeRange SAMPLE_LIMITS = new ShapeRange(1, 10);
    private static final ShapeRange ITEM_LIMITS = new ShapeRange(1, 30);
    private static final ShapeRange SENTENCE_LIMITS = new ShapeRange(1, 10);
    private static final ShapeRange GAP_LIMITS = new ShapeRange(1, 5);
    private static final ShapeRange PAIR_LIMITS = new ShapeRange(2, 12);
    private static final ShapeRange DISTRACTOR_LIMITS = new ShapeRange(0, 6);
    private static final ShapeRange STEP_LIMITS = new ShapeRange(2, 12);

    /**
     * A range from its lowest to its highest number, both included.
     *
     * @param min the lowest number
     * @param max the highest number
     */
    public record ShapeRange(int min, int max) {
        /** Whether the number lies in the range. */
        public boolean holds(int value) {
            return value >= min && value <= max;
        }

        private boolean inside(ShapeRange limits) {
            return min <= max && min >= limits.min() && max <= limits.max();
        }
    }

    /** One rule about a part of a question that goes into a prompt: the part's name and its range. */
    public record Rule(String part, int min, int max) {}

    /** No part chosen: every type writes its defaults. */
    public static GenerationShape none() {
        return new GenerationShape(null, null, null, null, null, null, null, null, null, null, null, null);
    }

    /** The parts a type is written with when nobody chose them. */
    public static GenerationShape defaultsFor(QuizQuestionType type) {
        return switch (type) {
            case MULTIPLE_CHOICE ->
                new GenerationShape(
                        new ShapeRange(1, 4),
                        new ShapeRange(2, 3),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null);
            case FREE_ANSWER ->
                new GenerationShape(
                        null, null, new ShapeRange(1, 3), null, null, null, null, null, null, null, null, null);
            case ENUMERATION ->
                new GenerationShape(
                        null,
                        null,
                        null,
                        new ShapeRange(3, 3),
                        new ShapeRange(3, 10),
                        false,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null);
            case FILL_IN_THE_BLANK ->
                new GenerationShape(
                        null,
                        new ShapeRange(2, 4),
                        null,
                        null,
                        null,
                        null,
                        new ShapeRange(1, 5),
                        new ShapeRange(1, 2),
                        true,
                        null,
                        null,
                        null);
            case CONNECT ->
                new GenerationShape(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        new ShapeRange(3, 5),
                        new ShapeRange(1, 3),
                        null);
            case ORDERING ->
                new GenerationShape(
                        null, null, null, null, null, null, null, null, null, null, null, new ShapeRange(3, 5));
            default -> none();
        };
    }

    /**
     * The parts a stored question is built of, each as the one number it has, kept inside the type's limits. Writing
     * the question again with them keeps its size. A gap text keeps its wrong words and takes the default sentences,
     * since the sentences of one are not counted reliably; its gaps per sentence reach up to the gaps it has, so a
     * text with many gaps in one sentence keeps them.
     */
    public static GenerationShape ownedBy(QuestionConfig config) {
        return switch (config) {
            case QuestionConfig.MultipleChoice choice -> {
                var options = choice.options() == null
                        ? List.<QuestionConfig.MultipleChoice.ChoiceOption>of()
                        : choice.options();
                int rightOnes = (int) options.stream()
                        .filter(QuestionConfig.MultipleChoice.ChoiceOption::correct)
                        .count();
                yield new GenerationShape(
                        exactly(rightOnes, RIGHT_LIMITS),
                        exactly(options.size() - rightOnes, WRONG_CHOICE_LIMITS),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null);
            }
            case QuestionConfig.FreeAnswer free ->
                new GenerationShape(
                        null,
                        null,
                        exactly(sizeOf(free.answers()), SAMPLE_LIMITS),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null);
            case QuestionConfig.Enumeration enumeration -> {
                int all = sizeOf(enumeration.answers());
                int expectedItems = enumeration.requiredCount() > 0 ? Math.min(enumeration.requiredCount(), all) : all;
                yield new GenerationShape(
                        null,
                        null,
                        null,
                        exactly(expectedItems, ITEM_LIMITS),
                        exactly(all, ITEM_LIMITS),
                        enumeration.orderedRequired(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null);
            }
            case QuestionConfig.FillInTheBlank fill -> {
                int words = sizeOf(fill.distractors());
                int gapsAllowed =
                        Math.clamp(Math.max(2, QuizGapText.gapCount(fill.text())), GAP_LIMITS.min(), GAP_LIMITS.max());
                yield new GenerationShape(
                        null,
                        words > 0 ? exactly(words, WRONG_WORD_LIMITS) : null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        new ShapeRange(1, gapsAllowed),
                        words > 0,
                        null,
                        null,
                        null);
            }
            case QuestionConfig.Connect connect ->
                new GenerationShape(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        exactly(sizeOf(connect.pairs()), PAIR_LIMITS),
                        exactly(sizeOf(connect.distractors()), DISTRACTOR_LIMITS),
                        null);
            case QuestionConfig.Ordering ordering ->
                new GenerationShape(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        exactly(sizeOf(ordering.items()), STEP_LIMITS));
            default -> none();
        };
    }

    private static ShapeRange exactly(int value, ShapeRange limits) {
        int kept = Math.clamp(value, limits.min(), limits.max());
        return new ShapeRange(kept, kept);
    }

    /** These parts, with every part left out taken from the type's defaults. */
    public GenerationShape completedFor(QuizQuestionType type) {
        var defaults = defaultsFor(type);
        return new GenerationShape(
                either(right, defaults.right()),
                either(wrong, defaults.wrong()),
                either(samples, defaults.samples()),
                either(expected, defaults.expected()),
                either(accepted, defaults.accepted()),
                either(ordered, defaults.ordered()),
                either(sentences, defaults.sentences()),
                either(gaps, defaults.gaps()),
                either(wrongWords, defaults.wrongWords()),
                either(pairs, defaults.pairs()),
                either(distractors, defaults.distractors()),
                either(steps, defaults.steps()));
    }

    /**
     * Refuses parts that cannot be written for the type: a range turned round, or one beyond what the type takes.
     * Expects the parts completed for the type.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a part does not fit
     */
    public void check(QuizQuestionType type) {
        boolean fits =
                switch (type) {
                    case MULTIPLE_CHOICE -> inside(right, RIGHT_LIMITS) && inside(wrong, WRONG_CHOICE_LIMITS);
                    case FREE_ANSWER -> inside(samples, SAMPLE_LIMITS);
                    case ENUMERATION ->
                        inside(expected, ITEM_LIMITS)
                                && inside(accepted, ITEM_LIMITS)
                                && accepted.min() >= expected.min()
                                && accepted.max() >= expected.max();
                    case FILL_IN_THE_BLANK ->
                        inside(sentences, SENTENCE_LIMITS)
                                && inside(gaps, GAP_LIMITS)
                                && (!Boolean.TRUE.equals(wrongWords) || inside(wrong, WRONG_WORD_LIMITS));
                    case CONNECT -> inside(pairs, PAIR_LIMITS) && inside(distractors, DISTRACTOR_LIMITS);
                    case ORDERING -> inside(steps, STEP_LIMITS);
                    default -> true;
                };
        if (!fits) throw QuizRefusal.AI_GENERATION_SHAPE_UNFIT.raise();
    }

    private static <T> @Nullable T either(@Nullable T chosen, @Nullable T fallback) {
        return chosen != null ? chosen : fallback;
    }

    private static boolean inside(@Nullable ShapeRange range, ShapeRange limits) {
        return range != null && range.inside(limits);
    }

    /**
     * The rules that go into the type's prompt, each a part and its range. A gap text without wrong words adds a rule of
     * its own for that, with no range. Expects the parts completed for the type.
     */
    public List<Rule> rulesFor(QuizQuestionType type) {
        var rules = new ArrayList<Rule>();
        switch (type) {
            case MULTIPLE_CHOICE -> {
                add(rules, "right", right);
                add(rules, "wrong", wrong);
            }
            case FREE_ANSWER -> add(rules, "samples", samples);
            case ENUMERATION -> {
                add(rules, "expected", expected);
                add(rules, "accepted", accepted);
                rules.add(new Rule(Boolean.TRUE.equals(ordered) ? "ordered" : "unordered", 0, 0));
            }
            case FILL_IN_THE_BLANK -> {
                add(rules, "sentences", sentences);
                add(rules, "gaps", gaps);
                if (Boolean.TRUE.equals(wrongWords)) add(rules, "wrongWords", wrong);
                else rules.add(new Rule("noWrongWords", 0, 0));
            }
            case CONNECT -> {
                add(rules, "pairs", pairs);
                add(rules, "distractors", distractors);
            }
            case ORDERING -> add(rules, "steps", steps);
            default -> {}
        }
        return rules;
    }

    private static void add(List<Rule> rules, String part, @Nullable ShapeRange range) {
        if (range != null) rules.add(new Rule(part, range.min(), range.max()));
    }

    /**
     * Whether a written question keeps to these parts. A gap text is held to its number of gaps in all, since the
     * sentences of one are not counted reliably. Expects the parts completed for the type.
     */
    public boolean fits(QuestionConfig config) {
        return switch (config) {
            case QuestionConfig.MultipleChoice choice -> {
                var options = Objects.requireNonNullElse(
                        choice.options(), List.<QuestionConfig.MultipleChoice.ChoiceOption>of());
                long rightOnes = options.stream()
                        .filter(QuestionConfig.MultipleChoice.ChoiceOption::correct)
                        .count();
                yield holds(right, rightOnes) && holds(wrong, options.size() - rightOnes);
            }
            case QuestionConfig.FreeAnswer free -> holds(samples, sizeOf(free.answers()));
            case QuestionConfig.Enumeration enumeration -> {
                int all = sizeOf(enumeration.answers());
                int expectedItems = enumeration.requiredCount() > 0 ? enumeration.requiredCount() : all;
                yield all >= expectedItems
                        && holds(expected, expectedItems)
                        && holds(accepted, all)
                        && enumeration.orderedRequired() == Boolean.TRUE.equals(ordered);
            }
            case QuestionConfig.FillInTheBlank fill -> {
                int gapCount = QuizGapText.gapCount(fill.text());
                int words = sizeOf(fill.distractors());
                boolean gapsFit = sentences == null
                        || gaps == null
                        || (gapCount >= sentences.min() * gaps.min() && gapCount <= sentences.max() * gaps.max());
                boolean wordsFit = Boolean.TRUE.equals(wrongWords) ? holds(wrong, words) : words == 0;
                yield gapsFit && wordsFit;
            }
            case QuestionConfig.Connect connect ->
                holds(pairs, sizeOf(connect.pairs())) && holds(distractors, sizeOf(connect.distractors()));
            case QuestionConfig.Ordering ordering -> holds(steps, sizeOf(ordering.items()));
            default -> true;
        };
    }

    private static boolean holds(@Nullable ShapeRange range, long value) {
        return range == null || range.holds((int) value);
    }

    private static int sizeOf(@Nullable List<?> list) {
        return list == null ? 0 : list.size();
    }
}
