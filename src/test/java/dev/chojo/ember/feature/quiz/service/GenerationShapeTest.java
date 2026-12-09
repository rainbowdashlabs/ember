/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.GenerationShape.ShapeRange;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The parts an AI builds a question of: defaults per type, their limits, and whether a written question keeps them. */
class GenerationShapeTest {

    private static GenerationShape choice(ShapeRange right, ShapeRange wrong) {
        return new GenerationShape(right, wrong, null, null, null, null, null, null, null, null, null, null);
    }

    private static QuestionConfig.MultipleChoice options(int right, int wrong) {
        var options = new ArrayList<QuestionConfig.MultipleChoice.ChoiceOption>();
        for (int i = 0; i < right; i++) options.add(new QuestionConfig.MultipleChoice.ChoiceOption("R" + i, true));
        for (int i = 0; i < wrong; i++) options.add(new QuestionConfig.MultipleChoice.ChoiceOption("W" + i, false));
        return new QuestionConfig.MultipleChoice(options, 0);
    }

    @Test
    void partsLeftOutTakeTheTypesDefaultsAndChosenOnesStay() {
        var shape = choice(new ShapeRange(2, 3), null).completedFor(QuizQuestionType.MULTIPLE_CHOICE);

        assertEquals(new ShapeRange(2, 3), shape.right());
        assertEquals(new ShapeRange(2, 3), shape.wrong());
        assertEquals(
                new ShapeRange(1, 5),
                GenerationShape.none()
                        .completedFor(QuizQuestionType.FILL_IN_THE_BLANK)
                        .sentences());
    }

    @Test
    void aMultipleChoiceQuestionHasOneToFourRightAnswersAndAtLeastTwoWrongOnes() {
        assertDoesNotThrow(
                () -> choice(new ShapeRange(1, 4), new ShapeRange(2, 2)).check(QuizQuestionType.MULTIPLE_CHOICE));
        for (var unfit : List.of(
                choice(new ShapeRange(1, 5), new ShapeRange(2, 3)),
                choice(new ShapeRange(1, 2), new ShapeRange(1, 3)),
                choice(new ShapeRange(3, 2), new ShapeRange(2, 3)))) {
            var refusal = assertThrows(RefusalResponse.class, () -> unfit.check(QuizQuestionType.MULTIPLE_CHOICE));
            assertEquals(QuizRefusal.AI_GENERATION_SHAPE_UNFIT, refusal.refusal());
        }
    }

    @Test
    void anEnumerationAcceptsAtLeastAsManyAnswersAsItExpects() {
        var fewer = new GenerationShape(
                null,
                null,
                null,
                new ShapeRange(3, 5),
                new ShapeRange(3, 4),
                false,
                null,
                null,
                null,
                null,
                null,
                null);

        assertThrows(RefusalResponse.class, () -> fewer.check(QuizQuestionType.ENUMERATION));
    }

    @Test
    void aWrittenQuestionKeepsToItsPartsOrIsDropped() {
        var shape = choice(new ShapeRange(1, 2), new ShapeRange(2, 3)).completedFor(QuizQuestionType.MULTIPLE_CHOICE);

        assertTrue(shape.fits(options(1, 3)));
        assertFalse(shape.fits(options(3, 2)));
        assertFalse(shape.fits(options(1, 1)));

        var typedGaps = new GenerationShape(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        new ShapeRange(1, 1),
                        new ShapeRange(1, 2),
                        false,
                        null,
                        null,
                        null)
                .completedFor(QuizQuestionType.FILL_IN_THE_BLANK);
        assertTrue(typedGaps.fits(new QuestionConfig.FillInTheBlank("Der [Helm] schützt.", null, List.of(), 0)));
        assertFalse(typedGaps.fits(new QuestionConfig.FillInTheBlank("Der [Helm] schützt.", null, List.of("Hut"), 0)));
    }

    @Test
    void aGapTextStatesWhetherItOffersWrongWords() {
        var typed = new GenerationShape(null, null, null, null, null, null, null, null, false, null, null, null)
                .completedFor(QuizQuestionType.FILL_IN_THE_BLANK);

        assertEquals(
                List.of("sentences", "gaps", "noWrongWords"),
                typed.rulesFor(QuizQuestionType.FILL_IN_THE_BLANK).stream()
                        .map(GenerationShape.Rule::part)
                        .toList());
    }

    private static GenerationShape shape(QuizQuestionType type, GenerationShape parts) {
        return parts.completedFor(type);
    }

    @Test
    void everyTypeIsHeldToItsOwnParts() {
        var enumeration = GenerationShape.none().completedFor(QuizQuestionType.ENUMERATION);
        assertTrue(enumeration.fits(new QuestionConfig.Enumeration(List.of("A", "B", "C", "D"), 3, false, 0)));
        assertFalse(enumeration.fits(new QuestionConfig.Enumeration(List.of("A", "B"), 3, false, 0)));
        assertFalse(enumeration.fits(new QuestionConfig.Enumeration(List.of("A", "B", "C", "D"), 3, true, 0)));
        assertFalse(enumeration.fits(new QuestionConfig.Enumeration(List.of("A", "B", "C", "D"), 4, false, 0)));

        var matching = GenerationShape.none().completedFor(QuizQuestionType.CONNECT);
        var pair = new QuestionConfig.Connect.Pair("L", "R");
        assertTrue(matching.fits(new QuestionConfig.Connect(List.of(pair, pair, pair), List.of("X"), null, 0)));
        assertFalse(matching.fits(new QuestionConfig.Connect(List.of(pair, pair), List.of("X"), null, 0)));
        assertFalse(matching.fits(new QuestionConfig.Connect(List.of(pair, pair, pair), List.of(), null, 0)));

        var ordering = GenerationShape.none().completedFor(QuizQuestionType.ORDERING);
        assertTrue(ordering.fits(new QuestionConfig.Ordering(List.of("1", "2", "3"), 0)));
        assertFalse(ordering.fits(new QuestionConfig.Ordering(List.of("1", "2", "3", "4", "5", "6"), 0)));

        var free = GenerationShape.none().completedFor(QuizQuestionType.FREE_ANSWER);
        assertFalse(free.fits(new QuestionConfig.FreeAnswer(List.of(), 2, 0)));
    }

    @Test
    void everyTypeRefusesRangesBeyondItsLimitsOrTurnedRound() {
        var none = GenerationShape.none();
        var refused = List.of(
                shape(
                        QuizQuestionType.FILL_IN_THE_BLANK,
                        new GenerationShape(
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                new ShapeRange(1, 11),
                                null,
                                null,
                                null,
                                null,
                                null)),
                shape(
                        QuizQuestionType.FILL_IN_THE_BLANK,
                        new GenerationShape(
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                new ShapeRange(0, 2),
                                null,
                                null,
                                null,
                                null)),
                shape(
                        QuizQuestionType.FILL_IN_THE_BLANK,
                        new GenerationShape(
                                null,
                                new ShapeRange(0, 20),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                true,
                                null,
                                null,
                                null)),
                shape(
                        QuizQuestionType.CONNECT,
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
                                new ShapeRange(5, 3),
                                null,
                                null)),
                shape(
                        QuizQuestionType.CONNECT,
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
                                new ShapeRange(0, 7),
                                null)),
                shape(
                        QuizQuestionType.ORDERING,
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
                                new ShapeRange(1, 5))));
        var types = List.of(
                QuizQuestionType.FILL_IN_THE_BLANK,
                QuizQuestionType.FILL_IN_THE_BLANK,
                QuizQuestionType.FILL_IN_THE_BLANK,
                QuizQuestionType.CONNECT,
                QuizQuestionType.CONNECT,
                QuizQuestionType.ORDERING);
        for (int i = 0; i < refused.size(); i++) {
            var unfit = refused.get(i);
            var type = types.get(i);
            assertThrows(RefusalResponse.class, () -> unfit.check(type), type + " " + i);
        }
        var typedWithStrayWords = shape(
                QuizQuestionType.FILL_IN_THE_BLANK,
                new GenerationShape(
                        null, new ShapeRange(0, 20), null, null, null, null, null, null, false, null, null, null));
        assertDoesNotThrow(() -> typedWithStrayWords.check(QuizQuestionType.FILL_IN_THE_BLANK));
        for (var type : QuizQuestionType.values()) {
            if (type.writtenByAi())
                assertDoesNotThrow(() -> none.completedFor(type).check(type), type.name());
        }
    }

    @Test
    void aStoredQuestionKeepsItsOwnSizeInsideTheLimits() {
        var own = GenerationShape.ownedBy(options(1, 5)).completedFor(QuizQuestionType.MULTIPLE_CHOICE);

        assertEquals(new ShapeRange(1, 1), own.right());
        assertEquals(new ShapeRange(5, 5), own.wrong());
        assertEquals(
                new ShapeRange(2, 2), GenerationShape.ownedBy(options(1, 1)).wrong());
        assertDoesNotThrow(() -> own.check(QuizQuestionType.MULTIPLE_CHOICE));
        assertTrue(own.fits(options(1, 5)));
    }

    @Test
    void everyStoredQuestionKeepsItsOwnPartsAndPassesTheCheck() {
        var enumeration =
                GenerationShape.ownedBy(new QuestionConfig.Enumeration(List.of("A", "B", "C", "D"), 3, true, 0));
        assertEquals(new ShapeRange(3, 3), enumeration.expected());
        assertEquals(new ShapeRange(4, 4), enumeration.accepted());
        assertEquals(true, enumeration.ordered());
        assertEquals(
                new ShapeRange(4, 4),
                GenerationShape.ownedBy(new QuestionConfig.Enumeration(List.of("A", "B", "C", "D"), 0, false, 0))
                        .expected());

        var typed = GenerationShape.ownedBy(new QuestionConfig.FillInTheBlank(
                "Die [Feuerwehr] löscht [Brände], [rettet] und [schützt].", null, List.of(), 0));
        assertEquals(false, typed.wrongWords());
        assertEquals(null, typed.wrong());
        assertEquals(new ShapeRange(1, 4), typed.gaps());
        var listed = GenerationShape.ownedBy(
                new QuestionConfig.FillInTheBlank("Der [Helm].", null, List.of("Hut", "Jacke"), 0));
        assertEquals(new ShapeRange(2, 2), listed.wrong());
        assertEquals(new ShapeRange(1, 2), listed.gaps());

        var pair = new QuestionConfig.Connect.Pair("L", "R");
        assertEquals(
                new ShapeRange(0, 0),
                GenerationShape.ownedBy(new QuestionConfig.Connect(List.of(pair, pair), List.of(), null, 0))
                        .distractors());
        assertEquals(
                new ShapeRange(2, 2),
                GenerationShape.ownedBy(new QuestionConfig.Ordering(List.of("1"), 0))
                        .steps());
        assertEquals(
                new ShapeRange(12, 12),
                GenerationShape.ownedBy(new QuestionConfig.Ordering(java.util.Collections.nCopies(20, "x"), 0))
                        .steps());
        assertEquals(GenerationShape.none(), GenerationShape.ownedBy(new QuestionConfig.TrueFalse(true)));

        for (var type : QuizQuestionType.values()) {
            if (!type.writtenByAi()) continue;
            for (var config : List.of("{}", oversized(type))) {
                var own = GenerationShape.ownedBy(type.parseConfig(config)).completedFor(type);
                assertDoesNotThrow(() -> own.check(type), type + " " + config);
            }
        }
    }

    private static String oversized(QuizQuestionType type) {
        String many = "[" + String.join(",", java.util.Collections.nCopies(40, "\"x\"")) + "]";
        String pairs =
                "[" + String.join(",", java.util.Collections.nCopies(40, "{\"left\":\"l\",\"right\":\"r\"}")) + "]";
        String options =
                "[" + String.join(",", java.util.Collections.nCopies(40, "{\"text\":\"o\",\"correct\":true}")) + "]";
        return switch (type) {
            case MULTIPLE_CHOICE -> "{\"options\":" + options + "}";
            case FREE_ANSWER -> "{\"answers\":" + many + ",\"lines\":2}";
            case ENUMERATION -> "{\"answers\":" + many + ",\"requiredCount\":40}";
            case FILL_IN_THE_BLANK -> "{\"text\":\"" + "[a] ".repeat(40) + "\",\"distractors\":" + many + "}";
            case CONNECT -> "{\"pairs\":" + pairs + ",\"distractors\":" + many + "}";
            case ORDERING -> "{\"items\":" + many + "}";
            default -> "{}";
        };
    }
}
