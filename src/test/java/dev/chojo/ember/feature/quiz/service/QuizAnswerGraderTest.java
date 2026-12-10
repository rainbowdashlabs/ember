/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuizAnswerGraderTest {
    private static final String EMPTY_CONFIG = "{}";

    private final QuizAnswerGrader grader = new QuizAnswerGrader();

    private static QuizQuestion question(QuizQuestionType type, String configJson, double points) {
        return new QuizQuestion(
                1,
                1,
                null,
                type,
                "Question",
                "",
                null,
                points,
                false,
                type.parseConfig(configJson),
                0,
                null,
                null,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void blankAnswerScoresZero() {
        assertEquals(0, grader.autoGrade(question(QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 2), "  "));
        assertEquals(0, grader.autoGrade(question(QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 2), null));
    }

    @Test
    void unparsableAnswerNeedsManualGrading() {
        assertTrue(
                grader.autoGrade(question(QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 2), "nonsense") < 0);
    }

    @Test
    void manualTypesAreNotGraded() {
        assertTrue(
                grader.autoGrade(question(QuizQuestionType.FREE_ANSWER, EMPTY_CONFIG, 5), "{\"text\":\"answer\"}") < 0);
        assertTrue(
                grader.autoGrade(question(QuizQuestionType.IMAGE_TEXT, EMPTY_CONFIG, 5), "{\"text\":\"answer\"}") < 0);
    }

    @Test
    void multipleChoiceAwardsPerCorrectAndPenalisesWrong() {
        var q = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                "{\"options\":[{\"text\":\"A\",\"correct\":true},{\"text\":\"B\",\"correct\":false},"
                        + "{\"text\":\"C\",\"correct\":true}],\"pointsPerCorrect\":1.0}",
                3);
        assertEquals(2, grader.autoGrade(q, "{\"selected\":[0,2]}"));
        assertEquals(0, grader.autoGrade(q, "{\"selected\":[1]}"));
        assertEquals(0, grader.autoGrade(q, "{\"selected\":[0,1]}"));
        assertEquals(1, grader.autoGrade(q, "{\"selected\":[0]}"));
    }

    @Test
    void aRightAnswerPickedTwiceCountsOnce() {
        var q = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                "{\"options\":[{\"text\":\"A\",\"correct\":true},{\"text\":\"B\",\"correct\":true}],"
                        + "\"pointsPerCorrect\":1.0}",
                2);
        assertEquals(1, grader.autoGrade(q, "{\"selected\":[0,0]}"));
    }

    @Test
    void multipleChoiceWithoutOptionsOrSelectionScoresZero() {
        assertEquals(0, grader.autoGrade(question(QuizQuestionType.MULTIPLE_CHOICE, "[]", 3), "{\"selected\":[0]}"));
        assertEquals(
                0,
                grader.autoGrade(
                        question(
                                QuizQuestionType.MULTIPLE_CHOICE,
                                "{\"options\":[{\"text\":\"A\",\"correct\":true}]}",
                                3),
                        EMPTY_CONFIG));
    }

    @Test
    void trueFalseComparesTheGivenValue() {
        var q = question(QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 2);
        assertEquals(2, grader.autoGrade(q, "{\"value\":true}"));
        assertEquals(0, grader.autoGrade(q, "{\"value\":false}"));
        assertEquals(0, grader.autoGrade(q, "{\"other\":true}"));
        assertEquals(0, grader.autoGrade(question(QuizQuestionType.TRUE_FALSE, "[]", 2), "{\"value\":true}"));
    }

    @Test
    void connectScoresMatchedPairs() {
        var q = question(
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"A\",\"right\":\"1\"},{\"left\":\"B\",\"right\":\"2\"}],\"pointsPerCorrect\":1}",
                2);
        assertEquals(2, grader.autoGrade(q, "{\"pairs\":{\"0\":\"1\",\"1\":\"2\"}}"));
        assertEquals(1, grader.autoGrade(q, "{\"pairs\":{\"0\":\"1\",\"1\":\"9\"}}"));
        assertEquals(0, grader.autoGrade(q, EMPTY_CONFIG));
        assertEquals(0, grader.autoGrade(question(QuizQuestionType.CONNECT, "[]", 2), "{\"pairs\":{}}"));
    }

    @Test
    void orderingScoresPositionsInPlace() {
        var q = question(QuizQuestionType.ORDERING, "{\"items\":[\"A\",\"B\",\"C\"],\"pointsPerCorrect\":1}", 3);
        assertEquals(3, grader.autoGrade(q, "{\"order\":[0,1,2]}"));
        assertEquals(1, grader.autoGrade(q, "{\"order\":[0,2,1]}"));
        assertEquals(0, grader.autoGrade(q, EMPTY_CONFIG));
        assertEquals(0, grader.autoGrade(question(QuizQuestionType.ORDERING, "[]", 3), "{\"order\":[0]}"));
    }

    @Test
    void everyPartRightEarnsAllPointsWhateverThePointsPerPart() {
        var ordering = question(QuizQuestionType.ORDERING, "{\"items\":[\"A\",\"B\",\"C\",\"D\"]}", 4);
        assertEquals(4, grader.autoGrade(ordering, "{\"order\":[0,1,2,3]}"));
        assertEquals(1, grader.autoGrade(ordering, "{\"order\":[0,1,3,2]}"));

        var connect = question(
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"A\",\"right\":\"1\"},{\"left\":\"B\",\"right\":\"2\"},"
                        + "{\"left\":\"C\",\"right\":\"3\"}],\"pointsPerCorrect\":1.3333}",
                4);
        assertEquals(4, grader.autoGrade(connect, "{\"pairs\":{\"0\":\"1\",\"1\":\"2\",\"2\":\"3\"}}"));
    }

    @Test
    void fillInTheBlankScoresGapsAndLegacyText() {
        var q = question(QuizQuestionType.FILL_IN_THE_BLANK, "{\"answers\":[\"Paris\",\"Berlin\"]}", 4);
        assertEquals(2, grader.autoGrade(q, "{\"gaps\":{\"0\":\"paris \",\"1\":\"Berlin\"}}"));
        assertEquals(1, grader.autoGrade(q, "{\"gaps\":{\"0\":\"Paris\",\"1\":\"Rome\"}}"));
        assertEquals(1, grader.autoGrade(q, "{\"text\":\"Berlin\"}"));
        assertEquals(0, grader.autoGrade(q, "{\"text\":\"Rome\"}"));
        assertEquals(0, grader.autoGrade(q, "{\"text\":\"  \"}"));
    }

    @Test
    void aGapCountsForAnyOfItsVariants() {
        var q = question(
                QuizQuestionType.FILL_IN_THE_BLANK,
                "{\"text\":\"Die Feuerwehr löscht [Brände|Feuer] und rettet [Menschen].\"}",
                2);
        assertEquals(2, grader.autoGrade(q, "{\"gaps\":{\"0\":\"feuer\",\"1\":\"Menschen\"}}"));
        assertEquals(2, grader.autoGrade(q, "{\"gaps\":{\"0\":\"Brände\",\"1\":\"Menschen\"}}"));
        assertEquals(1, grader.autoGrade(q, "{\"gaps\":{\"0\":\"Brand\",\"1\":\"Menschen\"}}"));
        var oneGap =
                question(QuizQuestionType.FILL_IN_THE_BLANK, "{\"text\":\"Die Feuerwehr löscht [Brände|Feuer].\"}", 1);
        assertEquals(1, grader.autoGrade(oneGap, "{\"text\":\"Feuer\"}"));
    }

    @Test
    void fillInTheBlankWithoutAnswersNeedsManualGrading() {
        assertTrue(grader.autoGrade(question(QuizQuestionType.FILL_IN_THE_BLANK, "[]", 4), "{\"text\":\"x\"}") < 0);
        assertTrue(grader.autoGrade(
                        question(QuizQuestionType.FILL_IN_THE_BLANK, "{\"answers\":[]}", 4), "{\"text\":\"x\"}")
                < 0);
    }

    @Test
    void enumerationScoresAnyOrderByDefault() {
        var q = question(
                QuizQuestionType.ENUMERATION, "{\"answers\":[\"red\",\"blue\",\"green\"],\"requiredCount\":3}", 3);
        assertEquals(3, grader.autoGrade(q, "{\"items\":[\"green\",\"red\",\"blue\"]}"));
        assertEquals(1, grader.autoGrade(q, "{\"items\":[\"red\",\"pink\",\"grey\"]}"));
        assertEquals(0, grader.autoGrade(q, EMPTY_CONFIG));
        assertEquals(3, grader.autoGrade(q, "{\"items\":[\"\",\"green\",\" \",\"red\",\"blue\",\"\"]}"));
    }

    @Test
    void anEnumerationWithoutAnExpectedNumberExpectsEveryAnswer() {
        var q = question(QuizQuestionType.ENUMERATION, "{\"answers\":[\"red\",\"blue\"],\"requiredCount\":0}", 2);
        assertEquals(2, grader.autoGrade(q, "{\"items\":[\"blue\",\"red\"]}"));
        assertEquals(1, grader.autoGrade(q, "{\"items\":[\"blue\"]}"));
    }

    /** The items count in any order; naming all of them in their order adds the order points on top. */
    @Test
    void enumerationAddsPointsForTheGivenOrder() {
        var q = question(
                QuizQuestionType.ENUMERATION,
                "{\"answers\":[\"red\",\"blue\",\"green\"],\"requiredCount\":3,\"orderedRequired\":true}",
                4);
        assertEquals(4, grader.autoGrade(q, "{\"items\":[\"red\",\"blue\",\"green\"]}"));
        assertEquals(3, grader.autoGrade(q, "{\"items\":[\"red\",\"green\",\"blue\"]}"));
        assertEquals(2, grader.autoGrade(q, "{\"items\":[\"red\",\"blue\"]}"));
        var doubled = question(
                QuizQuestionType.ENUMERATION,
                "{\"answers\":[\"red\",\"blue\"],\"requiredCount\":2,\"orderedRequired\":true,\"orderPoints\":2}",
                4);
        assertEquals(4, grader.autoGrade(doubled, "{\"items\":[\"red\",\"blue\"]}"));
    }

    /** One line may name several answers in its words, with typos and in any case, and each answer counts once. */
    @Test
    void enumerationFindsAnswersInsideALineForgivingTypos() {
        var answers = "[\"Sofortmaßnahmen\",\"Notruf\",\"Erste Hilfe\",\"Rettungsdienst\",\"Krankenhaus\"]";
        var line = "{\"items\":[\"Eigenschutz und Absichern, Erste Hilfe und Sofortmaßnahmen, Weitere erste Hilfe,"
                + " Übergabe an den Rettungsdienst und das KRankenhaus\"]}";
        assertEquals(
                4,
                grader.autoGrade(
                        question(QuizQuestionType.ENUMERATION, "{\"answers\":" + answers + ",\"requiredCount\":5}", 5),
                        line));
        assertEquals(
                4,
                grader.autoGrade(
                        question(
                                QuizQuestionType.ENUMERATION,
                                "{\"answers\":" + answers + ",\"requiredCount\":5,\"orderedRequired\":true}",
                                6),
                        line));

        var q = question(
                QuizQuestionType.ENUMERATION,
                "{\"answers\":[\"Wasser\",\"Schaum\",\"Pulver\"],\"requiredCount\":3}",
                3);
        assertEquals(2, grader.autoGrade(q, "{\"items\":[\"Waser\",\"schaum.\"]}"));
        assertEquals(1, grader.autoGrade(q, "{\"items\":[\"Wasser\",\"Wasser\",\"Wasser\"]}"));
    }

    /** Only as many fields as items are expected are read, so further guesses earn nothing. */
    @Test
    void enumerationReadsOnlyTheExpectedNumberOfFields() {
        var q = question(
                QuizQuestionType.ENUMERATION,
                "{\"answers\":[\"Wasser\",\"Schaum\",\"Pulver\"],\"requiredCount\":2}",
                2);
        assertEquals(0, grader.autoGrade(q, "{\"items\":[\"Sand\",\"Erde\",\"Wasser\",\"Schaum\"]}"));
        assertEquals(1, grader.autoGrade(q, "{\"items\":[\"Sand\",\"Wasser\",\"Pulver\"]}"));
    }

    @Test
    void enumerationWithoutAnswersNeedsManualGrading() {
        assertTrue(grader.autoGrade(question(QuizQuestionType.ENUMERATION, "[]", 3), "{\"items\":[\"red\"]}") < 0);
    }

    private static final String LABEL_PLACES = "\"places\":["
            + "{\"id\":\"p1\",\"x\":0.2,\"y\":0.2,\"zone\":{\"x\":0.2,\"y\":0.2,\"rx\":0.1,\"ry\":0.1},\"termId\":\"t1\"},"
            + "{\"id\":\"p2\",\"x\":0.8,\"y\":0.8,\"zone\":{\"x\":0.8,\"y\":0.8,\"rx\":0.1,\"ry\":0.1},\"termId\":\"t2\"}],"
            + "\"terms\":[{\"id\":\"t1\",\"text\":\"A\"},{\"id\":\"t2\",\"text\":\"B\"},{\"id\":\"t3\",\"text\":\"C\"}]";

    /** A term on its own marker counts, a term on another marker does not, and a distractor costs nothing. */
    @Test
    void labelMarkersCountEachTermOnItsOwnMarker() {
        var q = question(
                QuizQuestionType.IMAGE_LABEL, "{\"mode\":\"MARKERS\"," + LABEL_PLACES + ",\"pointsPerCorrect\":1}", 2);

        assertEquals(
                2, grader.autoGrade(q, "{\"placements\":{\"t1\":{\"placeId\":\"p1\"},\"t2\":{\"placeId\":\"p2\"}}}"));
        assertEquals(
                0, grader.autoGrade(q, "{\"placements\":{\"t1\":{\"placeId\":\"p2\"},\"t2\":{\"placeId\":\"p1\"}}}"));
        assertEquals(
                1, grader.autoGrade(q, "{\"placements\":{\"t1\":{\"placeId\":\"p1\"},\"t3\":{\"placeId\":\"p2\"}}}"));
    }

    /** In zone mode a term counts when its point lies inside its own zone, wherever exactly. */
    @Test
    void labelZonesCountAPointInsideTheTermsZone() {
        var q = question(
                QuizQuestionType.IMAGE_LABEL, "{\"mode\":\"ZONES\"," + LABEL_PLACES + ",\"pointsPerCorrect\":1}", 2);

        assertEquals(
                2,
                grader.autoGrade(q, "{\"placements\":{\"t1\":{\"x\":0.25,\"y\":0.15},\"t2\":{\"x\":0.8,\"y\":0.85}}}"));
        assertEquals(
                1, grader.autoGrade(q, "{\"placements\":{\"t1\":{\"x\":0.2,\"y\":0.2},\"t2\":{\"x\":0.5,\"y\":0.5}}}"));
        assertEquals(0, grader.autoGrade(q, "{\"placements\":{\"t1\":{\"placeId\":\"p1\"}}}"));
    }

    /** Points per correct term never add up past the question's points. */
    @Test
    void labelPointsStopAtTheQuestionsPoints() {
        var q = question(
                QuizQuestionType.IMAGE_LABEL, "{\"mode\":\"MARKERS\"," + LABEL_PLACES + ",\"pointsPerCorrect\":3}", 4);

        assertEquals(
                4, grader.autoGrade(q, "{\"placements\":{\"t1\":{\"placeId\":\"p1\"},\"t2\":{\"placeId\":\"p2\"}}}"));
    }

    /** A picture given its own term counts; a distractor or a swapped term counts nothing. */
    @Test
    void imageMatchCountsEachPictureGivenItsOwnTerm() {
        var q = question(
                QuizQuestionType.IMAGE_MATCH,
                "{\"items\":[{\"id\":\"i1\",\"pictureKey\":null,\"termId\":\"t1\"},"
                        + "{\"id\":\"i2\",\"pictureKey\":null,\"termId\":\"t2\"}],"
                        + "\"terms\":[{\"id\":\"t1\",\"text\":\"A\"},{\"id\":\"t2\",\"text\":\"B\"},"
                        + "{\"id\":\"t3\",\"text\":\"C\"}],\"pointsPerCorrect\":1}",
                2);

        assertEquals(2, grader.autoGrade(q, "{\"matches\":{\"i1\":\"t1\",\"i2\":\"t2\"}}"));
        assertEquals(1, grader.autoGrade(q, "{\"matches\":{\"i1\":\"t1\",\"i2\":\"t3\"}}"));
        assertEquals(0, grader.autoGrade(q, "{\"matches\":{\"i1\":\"t2\",\"i2\":\"t1\"}}"));
    }

    /** Distractors earn nothing and cost nothing beyond the pair that was missed. */
    @Test
    void connectDistractorsEarnNothing() {
        var right = question(
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"A\",\"right\":\"1\"},{\"left\":\"B\",\"right\":\"2\"}],"
                        + "\"distractors\":[\"9\"],\"distractorSide\":\"RIGHT\",\"pointsPerCorrect\":1}",
                2);
        var left = question(
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"A\",\"right\":\"1\"},{\"left\":\"B\",\"right\":\"2\"}],"
                        + "\"distractors\":[\"C\"],\"distractorSide\":\"LEFT\",\"pointsPerCorrect\":1}",
                2);

        assertEquals(1, grader.autoGrade(right, "{\"pairs\":{\"0\":\"1\",\"1\":\"9\"}}"));
        assertEquals(2, grader.autoGrade(left, "{\"pairs\":{\"0\":\"1\",\"1\":\"2\",\"2\":\"1\"}}"));
        assertEquals(1, grader.autoGrade(left, "{\"pairs\":{\"0\":\"1\",\"2\":\"2\"}}"));
    }
}
