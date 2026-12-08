/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionConfigView;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuizQuestionSanitizerTest {

    private final QuizQuestionSanitizer sanitizer = new QuizQuestionSanitizer();

    private QuizQuestion question(QuizQuestionType type, QuestionConfig config) {
        return new QuizQuestion(
                7,
                3,
                9,
                type,
                "Question title",
                "Question description",
                "image.png",
                2.5,
                true,
                config,
                4,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    private String json(QuizQuestionType type, QuestionConfig config) {
        return Json.MAPPER.writeValueAsString(sanitizer.sanitizeConfig(type, config));
    }

    @Test
    void sanitizeCopiesPresentationFieldsAndDropsGradingFields() {
        var view = sanitizer.sanitize(question(QuizQuestionType.TRUE_FALSE, new QuestionConfig.TrueFalse(true)));

        assertEquals(7, view.id());
        assertEquals(3, view.catalogId());
        assertEquals(9, view.categoryId().intValue());
        assertEquals(QuizQuestionType.TRUE_FALSE, view.quizQuestionType());
        assertEquals("Question title", view.title());
        assertEquals("Question description", view.description());
        assertEquals("image.png", view.imageUrl());
        assertEquals(2.5, view.points());
        assertEquals(4, view.position());
        assertEquals(
                "{\"id\":7,\"catalogId\":3,\"categoryId\":9,\"quizQuestionType\":\"TRUE_FALSE\","
                        + "\"title\":\"Question title\",\"description\":\"Question description\","
                        + "\"imageUrl\":\"image.png\",\"points\":2.5,\"position\":4,\"config\":{}}",
                Json.MAPPER.writeValueAsString(view));
    }

    @Test
    void sanitizeKeepsNullableFieldsAsNull() {
        var question = new QuizQuestion(
                1,
                1,
                null,
                QuizQuestionType.IMAGE_TEXT,
                "T",
                null,
                null,
                1,
                false,
                new QuestionConfig.ImageText("img", "answer"),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);

        var view = sanitizer.sanitize(question);

        assertEquals(
                "{\"id\":1,\"catalogId\":1,\"categoryId\":null,\"quizQuestionType\":\"IMAGE_TEXT\","
                        + "\"title\":\"T\",\"description\":null,\"imageUrl\":null,\"points\":1.0,"
                        + "\"position\":0,\"config\":{}}",
                Json.MAPPER.writeValueAsString(view));
    }

    @Test
    void multipleChoiceDropsCorrectMarkerAndReportsSingleSelect() {
        var config = new QuestionConfig.MultipleChoice(
                List.of(
                        new QuestionConfig.MultipleChoice.ChoiceOption("A", true),
                        new QuestionConfig.MultipleChoice.ChoiceOption("B", false)),
                1);

        var view = assertInstanceOf(
                QuizQuestionConfigView.MultipleChoiceView.class,
                sanitizer.sanitizeConfig(QuizQuestionType.MULTIPLE_CHOICE, config));

        assertEquals(2, view.options().size());
        assertEquals("A", view.options().getFirst().text());
        assertFalse(view.multiSelect());
        assertEquals(
                "{\"options\":[{\"text\":\"A\"},{\"text\":\"B\"}],\"multiSelect\":false}",
                json(QuizQuestionType.MULTIPLE_CHOICE, config));
    }

    @Test
    void multipleChoiceReportsMultiSelectWhenMoreThanOneOptionIsCorrect() {
        var config = new QuestionConfig.MultipleChoice(
                List.of(
                        new QuestionConfig.MultipleChoice.ChoiceOption("A", true),
                        new QuestionConfig.MultipleChoice.ChoiceOption("B", true)),
                1);

        assertEquals(
                "{\"options\":[{\"text\":\"A\"},{\"text\":\"B\"}],\"multiSelect\":true}",
                json(QuizQuestionType.MULTIPLE_CHOICE, config));
    }

    @Test
    void multipleChoiceFallsBackToEmptyOptions() {
        assertEquals(
                "{\"options\":[],\"multiSelect\":false}",
                json(QuizQuestionType.MULTIPLE_CHOICE, new QuestionConfig.MultipleChoice(null, 1)));
        assertEquals(
                "{\"options\":[],\"multiSelect\":false}",
                json(QuizQuestionType.MULTIPLE_CHOICE, new QuestionConfig.Unknown()));
    }

    @Test
    void trueFalseAndImageTextRevealNothing() {
        assertEquals("{}", json(QuizQuestionType.TRUE_FALSE, new QuestionConfig.TrueFalse(true)));
        assertEquals("{}", json(QuizQuestionType.IMAGE_TEXT, new QuestionConfig.ImageText("img", "secret")));
        assertEquals("{}", json(QuizQuestionType.TRUE_FALSE, new QuestionConfig.Unknown()));
    }

    @Test
    void freeAnswerKeepsLineCountAndDropsAnswers() {
        assertEquals(
                "{\"lines\":6}",
                json(QuizQuestionType.FREE_ANSWER, new QuestionConfig.FreeAnswer(List.of("secret"), 6, 1)));
    }

    @Test
    void freeAnswerFallsBackToThreeLines() {
        assertEquals("{\"lines\":3}", json(QuizQuestionType.FREE_ANSWER, new QuestionConfig.Unknown()));
    }

    @Test
    void fillInTheBlankMixesAnswersAndDistractorsIntoOneWordBank() {
        var config = new QuestionConfig.FillInTheBlank(
                "The capital is _ and _", List.of("Paris", "Berlin"), List.of("Rome"), 1);

        var view = assertInstanceOf(
                QuizQuestionConfigView.FillInTheBlankView.class,
                sanitizer.sanitizeConfig(QuizQuestionType.FILL_IN_THE_BLANK, config));

        assertEquals(Set.of("Paris", "Berlin", "Rome"), Set.copyOf(view.wordBank()));
        assertEquals(2, view.gapCount());
    }

    @Test
    void fillInTheBlankWithoutWrongWordsHandsOutNoWords() {
        var config = new QuestionConfig.FillInTheBlank("Der [Helm] schützt den Kopf.", List.of("Helm"), List.of(), 1);

        var view = assertInstanceOf(
                QuizQuestionConfigView.FillInTheBlankView.class,
                sanitizer.sanitizeConfig(QuizQuestionType.FILL_IN_THE_BLANK, config));

        assertEquals(List.of(), view.wordBank());
        assertEquals(1, view.gapCount());
    }

    @Test
    void fillInTheBlankToleratesMissingParts() {
        assertEquals(
                "{\"text\":\"\",\"wordBank\":[],\"gapCount\":0}",
                json(QuizQuestionType.FILL_IN_THE_BLANK, new QuestionConfig.FillInTheBlank(null, null, null, 0)));
        assertEquals(
                "{\"text\":\"\",\"wordBank\":[],\"gapCount\":0}",
                json(QuizQuestionType.FILL_IN_THE_BLANK, new QuestionConfig.Unknown()));
    }

    @Test
    void connectSplitsPairsIntoTwoColumns() {
        var config = new QuestionConfig.Connect(
                List.of(
                        new QuestionConfig.Connect.Pair("left1", "right1"),
                        new QuestionConfig.Connect.Pair("left2", "right2")),
                1);

        assertEquals(
                "{\"leftItems\":[\"left1\",\"left2\"],\"rightItems\":[\"right1\",\"right2\"]}",
                json(QuizQuestionType.CONNECT, config));
    }

    /** Distractors join their side without being marked, so the view keeps the solution to itself. */
    @Test
    void connectAddsDistractorsToTheirSide() {
        var config = new QuestionConfig.Connect(
                List.of(new QuestionConfig.Connect.Pair("left1", "right1")),
                List.of("left2"),
                QuestionConfig.Connect.Side.LEFT,
                1);

        assertEquals(
                "{\"leftItems\":[\"left1\",\"left2\"],\"rightItems\":[\"right1\"]}",
                json(QuizQuestionType.CONNECT, config));
    }

    @Test
    void connectFallsBackToEmptyColumns() {
        assertEquals(
                "{\"leftItems\":[],\"rightItems\":[]}",
                json(QuizQuestionType.CONNECT, new QuestionConfig.Connect(null, 1)));
        assertEquals(
                "{\"leftItems\":[],\"rightItems\":[]}", json(QuizQuestionType.CONNECT, new QuestionConfig.Unknown()));
    }

    @Test
    void orderingKeepsItems() {
        assertEquals(
                "{\"items\":[\"A\",\"B\"]}",
                json(QuizQuestionType.ORDERING, new QuestionConfig.Ordering(List.of("A", "B"), 1)));
    }

    @Test
    void orderingFallsBackToEmptyItems() {
        assertEquals("{\"items\":[]}", json(QuizQuestionType.ORDERING, new QuestionConfig.Ordering(null, 1)));
        assertEquals("{\"items\":[]}", json(QuizQuestionType.ORDERING, new QuestionConfig.Unknown()));
    }

    @Test
    void enumerationKeepsOnlyTheRequiredCount() {
        assertEquals(
                "{\"requiredCount\":2}",
                json(
                        QuizQuestionType.ENUMERATION,
                        new QuestionConfig.Enumeration(List.of("red", "blue"), 2, false, 1)));
    }

    @Test
    void enumerationFallsBackToThree() {
        assertEquals("{\"requiredCount\":3}", json(QuizQuestionType.ENUMERATION, new QuestionConfig.Unknown()));
    }

    /** Markers keep their place and number but lose their term; the terms carry no hint of the answer. */
    @Test
    void imageLabelMarkersHideWhichTermBelongsWhere() {
        var config = new QuestionConfig.ImageLabel(
                QuestionConfig.ImageLabel.LabelMode.MARKERS,
                List.of(new QuestionConfig.ImageLabel.LabelPlace("p1", 0.2, 0.3, null, "t1")),
                List.of(
                        new QuestionConfig.ImageLabel.LabelTerm("t1", "Strahlrohr"),
                        new QuestionConfig.ImageLabel.LabelTerm("t2", "Verteiler")),
                1);

        var view =
                (QuizQuestionConfigView.ImageLabelView) sanitizer.sanitizeConfig(QuizQuestionType.IMAGE_LABEL, config);

        assertEquals(List.of(new QuizQuestionConfigView.ImageLabelView.MarkerView("p1", 0.2, 0.3)), view.places());
        assertEquals(2, view.terms().size());
        assertFalse(json(QuizQuestionType.IMAGE_LABEL, config).contains("termId"));
    }

    /** In zone mode nothing shows where the places are. */
    @Test
    void imageLabelZonesShowNoPlaces() {
        var config = new QuestionConfig.ImageLabel(
                QuestionConfig.ImageLabel.LabelMode.ZONES,
                List.of(new QuestionConfig.ImageLabel.LabelPlace(
                        "p1", 0.2, 0.3, new QuestionConfig.ImageLabel.LabelZone(0.2, 0.3, 0.1, 0.1), "t1")),
                List.of(new QuestionConfig.ImageLabel.LabelTerm("t1", "Strahlrohr")),
                1);

        String json = json(QuizQuestionType.IMAGE_LABEL, config);

        assertEquals("{\"mode\":\"ZONES\",\"places\":[],\"terms\":[{\"id\":\"t1\",\"text\":\"Strahlrohr\"}]}", json);
    }

    /** Pictures keep their key but lose their term. */
    @Test
    void imageMatchHidesWhichTermBelongsToWhichPicture() {
        var config = new QuestionConfig.ImageMatch(
                List.of(new QuestionConfig.ImageMatch.MatchItem("i1", "00000000-0000-0000-0000-000000000001", "t1")),
                List.of(new QuestionConfig.ImageLabel.LabelTerm("t1", "Hydrant")),
                1);

        String json = json(QuizQuestionType.IMAGE_MATCH, config);

        assertEquals(
                "{\"items\":[{\"id\":\"i1\",\"pictureKey\":\"00000000-0000-0000-0000-000000000001\"}],"
                        + "\"terms\":[{\"id\":\"t1\",\"text\":\"Hydrant\"}]}",
                json);
    }

    @Test
    void everyQuestionTypeIsProjected() {
        for (var type : QuizQuestionType.values()) {
            assertFalse(json(type, new QuestionConfig.Unknown()).isEmpty(), "no projection for " + type);
        }
    }

    /**
     * Terms, pictures and the word bank come in a random order, since config order pairs every term with
     * its place or picture and puts the answers before the distractors.
     */
    @Test
    void picturesTermsAndWordsComeInARandomOrder() {
        var terms = List.of(
                new QuestionConfig.ImageLabel.LabelTerm("t1", "A"),
                new QuestionConfig.ImageLabel.LabelTerm("t2", "B"),
                new QuestionConfig.ImageLabel.LabelTerm("t3", "C"),
                new QuestionConfig.ImageLabel.LabelTerm("t4", "D"));
        var label = new QuestionConfig.ImageLabel(QuestionConfig.ImageLabel.LabelMode.MARKERS, List.of(), terms, 1);
        var configOrder = List.of("t1", "t2", "t3", "t4");
        var seen = new HashSet<List<String>>();

        for (int i = 0; i < 30; i++) {
            var view = (QuizQuestionConfigView.ImageLabelView)
                    sanitizer.sanitizeConfig(QuizQuestionType.IMAGE_LABEL, label);
            seen.add(view.terms().stream()
                    .map(QuizQuestionConfigView.TermView::id)
                    .toList());
        }

        assertTrue(seen.size() > 1, "the order changes between calls");
        assertTrue(seen.stream().anyMatch(order -> !order.equals(configOrder)));
    }
}
