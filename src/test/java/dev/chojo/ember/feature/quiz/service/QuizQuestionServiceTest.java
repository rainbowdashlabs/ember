/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizQuestionServiceTest extends RepositoryTestBase {
    private static QuizQuestionService service;
    private static Station station;
    private static int catalogId;
    private static int categoryId;
    private static int questionId;

    @BeforeAll
    static void setup() {
        service = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        station = stationRepo.create("QuizQuestionSvcStation");
        catalogId = quizCatalogRepo
                .create(station.id(), "Question Catalog", "Questions", false, CatalogMetadata.none(), null)
                .id();
        categoryId = quizCatalogRepo
                .createCategory(station.id(), "QuestionCat", "", 0)
                .id();
    }

    @AfterAll
    static void cleanup() {
        for (var question : service.findQuestions(catalogId)) {
            quizCatalogRepo.deleteQuestion(question.id());
        }
        quizCatalogRepo.deleteCategory(categoryId);
        quizCatalogRepo.delete(catalogId);
        stationRepo.delete(station.id());
    }

    @Test
    @Order(1)
    void createQuestion() {
        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.TRUE_FALSE, "Is the sky blue?")
                        .category(categoryId)
                        .description("Sky color")
                        .points(2.0)
                        .autoPoints(false)
                        .configJson("{\"correctAnswer\":true}")
                        .build());
        assertEquals("Is the sky blue?", question.title());
        assertEquals(2.0, question.points());
        questionId = question.id();
    }

    @Test
    @Order(2)
    void createQuestionDerivesAutoPoints() {
        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.MULTIPLE_CHOICE, "What is 2+2?")
                        .configJson("{\"options\":[{\"text\":\"4\",\"correct\":true}],\"pointsPerCorrect\":3.0}")
                        .position(1)
                        .build());
        assertEquals(3.0, question.points());
        service.deleteQuestion(question.id());
    }

    /** A question graded part by part takes its points from its parts even when points are given by hand. */
    @Test
    @Order(2)
    void aQuestionGradedByPartsAlwaysTakesItsAutomaticPoints() {
        String config = "{\"answers\":[\"A\",\"B\",\"C\"],\"requiredCount\":3,"
                + "\"orderedRequired\":true,\"pointsPerCorrect\":1}";
        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.ENUMERATION, "Rettungskette")
                        .points(5.0)
                        .autoPoints(false)
                        .configJson(config)
                        .position(1)
                        .build());
        assertEquals(4.0, question.points());
        assertTrue(question.autoPoints());

        assertTrue(service.updateQuestion(question.id(), null, "Rettungskette", "", null, 9.0, false, config, 1));
        assertEquals(4.0, service.findQuestion(question.id()).orElseThrow().points());
        service.deleteQuestion(question.id());
    }

    @Test
    @Order(3)
    void createQuestionKeepsPointsWhenConfigYieldsNone() {
        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.MULTIPLE_CHOICE, "Nothing correct")
                        .points(7.0)
                        .configJson("{\"options\":[]}")
                        .position(2)
                        .build());
        assertEquals(7.0, question.points());
        service.deleteQuestion(question.id());
    }

    @Test
    @Order(4)
    void createQuestionSerializesTypedConfig() {
        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.TRUE_FALSE, "Typed config")
                        .points(1.0)
                        .autoPoints(false)
                        .config(new QuestionConfig.TrueFalse(true))
                        .position(3)
                        .build());
        assertInstanceOf(QuestionConfig.TrueFalse.class, question.config());
        service.deleteQuestion(question.id());
    }

    @Test
    @Order(10)
    void findQuestions() {
        assertTrue(service.findQuestions(catalogId).stream().anyMatch(q -> q.id() == questionId));
    }

    @Test
    @Order(11)
    void findQuestion() {
        assertTrue(service.findQuestion(questionId).isPresent());
        assertTrue(service.findQuestion(99999).isEmpty());
    }

    @Test
    @Order(12)
    void findQuestionsByIds() {
        assertEquals(1, service.findQuestionsByIds(List.of(questionId)).size());
    }

    @Test
    @Order(13)
    void countQuestions() {
        assertTrue(service.countQuestions(catalogId) >= 1);
    }

    @Test
    @Order(20)
    void updateQuestion() {
        assertTrue(service.updateQuestion(
                questionId, categoryId, "Is water wet?", "Water", null, 2.0, false, "{\"correctAnswer\":true}", 0));
        assertFalse(service.updateQuestion(99999, null, "Nothing", "", null, 1.0, false, "{}", 0));
    }

    @Test
    @Order(21)
    void updateQuestionRecalculatesAutoPoints() {
        assertTrue(service.updateQuestion(
                questionId, categoryId, "Pick the right ones", "", null, 1.0, true, "{\"correctAnswer\":true}", 0));
    }

    @Test
    @Order(23)
    void updateQuestionKeepsPointsForUnparsableConfig() {
        assertTrue(service.updateQuestion(questionId, categoryId, "Broken config", "", null, 9.0, true, "[1,2,3]", 0));
        assertEquals(9.0, service.findQuestion(questionId).orElseThrow().points());
    }

    @Test
    @Order(90)
    void deleteQuestion() {
        assertTrue(service.deleteQuestion(questionId));
        assertFalse(service.deleteQuestion(questionId));
    }

    /** A picture to label whose places name a term it does not have is neither created nor changed into. */
    @Test
    @Order(50)
    void aPictureToLabelThatDoesNotFitIsRefused() {
        String broken = "{\"mode\":\"MARKERS\",\"places\":[{\"id\":\"p1\",\"x\":0.5,\"y\":0.5,\"termId\":\"t9\"}],"
                + "\"terms\":[{\"id\":\"t1\",\"text\":\"Strahlrohr\"}]}";
        var create = assertThrows(
                RefusalResponse.class,
                () -> service.createQuestion(
                        CreateQuestionCommand.builder(catalogId, QuizQuestionType.IMAGE_LABEL, "Beschrifte")
                                .configJson(broken)
                                .build()));
        assertEquals(QuizRefusal.QUIZ_IMAGE_LABEL_DOES_NOT_FIT, create.refusal());

        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.IMAGE_LABEL, "Beschrifte")
                        .configJson("{\"mode\":\"MARKERS\"}")
                        .build());
        var update = assertThrows(
                RefusalResponse.class,
                () -> service.updateQuestion(question.id(), null, "Beschrifte", "", null, 1, false, broken, 0));
        assertEquals(QuizRefusal.QUIZ_IMAGE_LABEL_DOES_NOT_FIT, update.refusal());

        var unreadable = assertThrows(
                RefusalResponse.class,
                () -> service.updateQuestion(
                        question.id(), null, "Beschrifte", "", null, 1, false, "{\"places\":\"abc\"}", 0));
        assertEquals(QuizRefusal.QUIZ_IMAGE_LABEL_DOES_NOT_FIT, unreadable.refusal());
    }

    /** A matching question may show only its own further pictures. */
    @Test
    @Order(51)
    void aMatchingQuestionNamingAPictureOfAnotherQuestionIsRefused() {
        var question = service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.IMAGE_MATCH, "Ordne zu")
                        .configJson("{}")
                        .build());
        var own = quizQuestionPictureRepo.create(question.id(), UUID.randomUUID());
        String config = "{\"items\":[{\"id\":\"i1\",\"pictureKey\":\"%s\",\"termId\":\"t1\"}],"
                + "\"terms\":[{\"id\":\"t1\",\"text\":\"Hydrant\"}]}";

        assertTrue(service.updateQuestion(
                question.id(), null, "Ordne zu", "", null, 1, false, config.formatted(own.key()), 0));
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.updateQuestion(
                        question.id(), null, "Ordne zu", "", null, 1, false, config.formatted(UUID.randomUUID()), 0));
        assertEquals(QuizRefusal.QUIZ_IMAGE_MATCH_DOES_NOT_FIT, refused.refusal());
    }

    /** A question set up from scratch has no pictures yet, so naming one is refused. */
    @Test
    @Order(52)
    void aNewMatchingQuestionNamingAPictureIsRefused() {
        String config = "{\"items\":[{\"id\":\"i1\",\"pictureKey\":\"%s\",\"termId\":\"t1\"}],"
                + "\"terms\":[{\"id\":\"t1\",\"text\":\"Hydrant\"}]}";
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.createNewQuestion(
                        CreateQuestionCommand.builder(catalogId, QuizQuestionType.IMAGE_MATCH, "Ordne zu")
                                .configJson(config.formatted(UUID.randomUUID()))
                                .build()));
        assertEquals(QuizRefusal.QUIZ_IMAGE_MATCH_DOES_NOT_FIT, refused.refusal());
    }

    private QuestionConfig.FillInTheBlank gapConfig(QuizQuestion question) {
        return (QuestionConfig.FillInTheBlank) question.config();
    }

    private QuizQuestion gap(int catalog, String title, String configJson) {
        return service.createQuestion(CreateQuestionCommand.builder(catalog, QuizQuestionType.FILL_IN_THE_BLANK, title)
                .configJson(configJson)
                .build());
    }

    /** A gap question keeps its answers in brackets and carries the fixed title, whatever title it was given. */
    @Test
    void aGapQuestionKeepsItsAnswersInBracketsUnderTheFixedTitle() {
        var question = gap(catalogId, "Eigener Titel", "{\"text\":\"Ein C-Schlauch ist [15 Meter] lang.\"}");

        assertEquals("Ergänze den Lückentext.", question.title());
        assertEquals(List.of("15 Meter"), gapConfig(question).answers());
    }

    /** A sheet row holds the sentence in the title, in brackets or with underscores and an answer column. */
    @Test
    void aSheetRowIsReadFromItsTitle() {
        var bracketed = gap(catalogId, "Ein C-Schlauch ist [15 Meter] lang.", "{\"text\":\"\",\"answers\":[]}");
        var underscored = gap(catalogId, "Ein B-Schlauch ist ____ lang.", "{\"text\":\"\",\"answers\":[\"20 Meter\"]}");
        var withoutGap = gap(catalogId, "Wasser löscht", "{\"text\":\"\",\"answers\":[\"Feuer\"]}");

        assertEquals("Ein C-Schlauch ist [15 Meter] lang.", gapConfig(bracketed).text());
        assertEquals(
                "Ein B-Schlauch ist [20 Meter] lang.", gapConfig(underscored).text());
        assertEquals("Wasser löscht [Feuer]", gapConfig(withoutGap).text());
    }

    @Test
    void aGapQuestionInAnEnglishStationIsTitledInEnglish() {
        var english = stationRepo.create("QuizQuestionSvcStationEn");
        stationRepo.updateLocale(english.id(), "en-GB");
        int catalog = quizCatalogRepo
                .create(english.id(), "Gaps", "", false, CatalogMetadata.none(), null)
                .id();

        var question = gap(catalog, "Own title", "{\"text\":\"A C hose is [15 metres] long.\"}");

        assertEquals("Fill in the gaps.", question.title());
        stationRepo.delete(english.id());
    }

    /** Saving a gap question again keeps the fixed title and takes the answers from its new text. */
    @Test
    void updatingAGapQuestionKeepsTheRules() {
        var question = gap(catalogId, "", "{\"text\":\"Ein C-Schlauch ist [15 Meter] lang.\"}");

        service.updateQuestion(
                question.id(),
                null,
                "Ein anderer Titel",
                "",
                null,
                1,
                false,
                "{\"text\":\"Ein C-Schlauch ist [15 m] und ein B-Schlauch [20 m] lang.\"}",
                0);

        var stored = quizCatalogRepo.findQuestionById(question.id()).orElseThrow();
        assertEquals("Ergänze den Lückentext.", stored.title());
        assertEquals(List.of("15 m", "20 m"), gapConfig(stored).answers());
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.updateQuestion(
                        question.id(), null, "", "", null, 1, false, "{\"text\":\"Ohne Lücke.\"}", 0));
        assertEquals(QuizRefusal.QUIZ_GAP_TEXT_DOES_NOT_FIT, refused.refusal());
    }

    @Test
    void aGapQuestionWithoutAGapIsRefused() {
        var refused =
                assertThrows(RefusalResponse.class, () -> gap(catalogId, "Ergänze den Lückentext.", "{\"text\":\"\"}"));

        assertEquals(QuizRefusal.QUIZ_GAP_TEXT_DOES_NOT_FIT, refused.refusal());
    }
}
