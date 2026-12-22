/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService;
import dev.chojo.ember.feature.protocol.service.TestProtocolExaminerService;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizPaperSheet;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.repository.QuizPracticalRepository;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.PdfText;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A test prints as blank sheets or as sheets for chosen people, every sheet under a code of its own and
 * with its questions kept as printed.
 */
class QuizPaperSheetServiceTest extends RepositoryTestBase {
    private static QuizPaperSheetService sheets;
    private static QuizPracticalService practical;
    private static QuizTestService testService;

    @BeforeAll
    static void setup() {
        try {
            new ProcessBuilder(System.getenv().getOrDefault("TYPST_BIN", "typst"), "--version")
                    .start()
                    .waitFor();
        } catch (Exception e) {
            assumeTrue(false, "typst binary not available, skipping PDF test");
        }
        testService = new QuizTestService(
                quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), mock(RestrictionService.class));
        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        var pdf = new QuizPdfService(
                quizTestRepo,
                quizCatalogRepo,
                new QuizQuestionImageService(new ImageVariants(storage), stationRepo),
                new QuizQuestionPictureService(quizQuestionPictureRepo, new ImageVariants(storage), stationRepo),
                stationRepo);
        var examiners = mock(TestProtocolExaminerService.class);
        when(examiners.examinersOf(anyInt())).thenReturn(List.of());
        practical = new QuizPracticalService(
                new QuizPracticalRepository(),
                new QuizAttemptService(
                        quizTestRepo,
                        new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                        new QuizAnswerGrader()),
                testProtocolRepo,
                mock(TestProtocolEvaluationService.class),
                examiners,
                memberNameResolver,
                stationRepo,
                stationMemberRepo);
        sheets = new QuizPaperSheetService(
                quizPaperSheetRepo, pdf, stationMemberRepo, memberNameResolver, stationRepo, new Api(), practical);
    }

    /** A test with a practical part prints its run and stations under the title of every sheet. */
    @Test
    void aTestWithAPracticalPartPrintsIt() {
        var station = stationRepo.create("Papier practical print");
        var person = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("papier-practical-print@test.com", "Pia", "Praxis")
                        .id());
        var test = activeTest(station, true);
        var protocol = testProtocolRepo.createProtocol(station.id(), "Praxis", "", 5);
        testProtocolRepo.createSection(protocol.id(), null, "Löschangriff", "", null, null, 0);
        var run = testProtocolRepo.createRun(
                protocol.id(), station.id(), "Abnahme", LocalDate.of(2026, 3, 12), person.id());
        practical.linkRun(test, run.id(), null);

        var plan = practical.planOf(test).orElseThrow();
        var printed = sheets.print(test, 1, List.of(), null);

        assertEquals("Abnahme", plan.run());
        assertEquals(
                List.of("Löschangriff"),
                plan.stops().stream()
                        .map(QuizPracticalService.PracticalNote.Stop::section)
                        .toList());
        assertTrue(printed.bytes().length > 0);
    }

    private static QuizTest activeTest(Station station, boolean withQuestions) {
        var catalog = quizCatalogRepo.create(station.id(), "Papier", "", false, CatalogMetadata.none(), null);
        var category = quizCatalogRepo.createCategory(station.id(), "Papier", "", 0);
        if (withQuestions) {
            quizCatalogRepo.createQuestion(
                    catalog.id(),
                    category.id(),
                    QuizQuestionType.MULTIPLE_CHOICE,
                    "Welche Farbe hat ein Hydrantenschild?",
                    "",
                    null,
                    1,
                    false,
                    Json.MAPPER.writeValueAsString(Map.of(
                            "options",
                            List.of(
                                    Map.of("text", "Weiß mit rotem Rand", "correct", true),
                                    Map.of("text", "Blau", "correct", false),
                                    Map.of("text", "Grün", "correct", false)))),
                    0);
        }
        var test = quizTestRepo.create(station.id(), "Papiertest", "", 20, false, false, 0);
        var section = quizTestRepo.createSection(test.id(), "Teil 1", "", 0);
        quizTestRepo.createSource(section.id(), catalog.id(), List.of(category.id()), withQuestions ? 1 : 0);
        if (withQuestions) testService.activateTest(test.id());
        return quizTestRepo.findById(test.id()).orElseThrow();
    }

    @Test
    void blankSheetsGetCodesOfTheirOwnAndKeepTheirQuestions() throws Exception {
        var station = stationRepo.create("Papier blank");
        var test = activeTest(station, true);

        var pdf = sheets.print(test, 3, List.of(), null);

        var printed = quizPaperSheetRepo.findByTest(test.id());
        assertEquals(3, printed.size());
        Set<String> codes = printed.stream().map(QuizPaperSheet::code).collect(Collectors.toSet());
        assertEquals(3, codes.size(), "every sheet has a code of its own");
        assertTrue(printed.stream().allMatch(sheet -> sheet.memberId() == null));
        assertEquals(1, printed.getFirst().snapshot().questions().size());
        String text = PdfText.extract(pdf.bytes());
        assertNotNull(text);
        for (String code : codes) assertTrue(text.contains(code), "the code " + code + " is printed");
    }

    @Test
    void aSheetForAPersonCarriesTheirName() throws Exception {
        var station = stationRepo.create("Papier person");
        var account = accountRepo.create("papier-person@test.com", "Pia", "Papier");
        var member = stationMemberRepo.create(station.id(), account.id());
        var test = activeTest(station, true);

        var pdf = sheets.print(test, 0, List.of(member.id()), member.id());

        var printed = quizPaperSheetRepo.findByTest(test.id());
        assertEquals(1, printed.size());
        assertEquals(member.id(), printed.getFirst().memberId());
        assertEquals(member.id(), printed.getFirst().printedBy());
        assertNull(printed.getFirst().attemptId());
        assertTrue(PdfText.extract(pdf.bytes()).contains("Papier"));
    }

    @Test
    void aPrintThatCannotBeMadeIsRefused() {
        var station = stationRepo.create("Papier refused");
        var other = stationRepo.create("Papier other");
        var account = accountRepo.create("papier-other@test.com", "Otto", "Anders");
        var stranger = stationMemberRepo.create(other.id(), account.id());
        var test = activeTest(station, true);
        var empty = activeTest(station, false);

        assertEquals(
                QuizRefusal.QUIZ_PAPER_COUNT_OUT_OF_RANGE,
                assertThrows(RefusalResponse.class, () -> sheets.print(test, 0, List.of(), null))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_PAPER_COUNT_OUT_OF_RANGE,
                assertThrows(RefusalResponse.class, () -> sheets.print(test, 101, List.of(), null))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_PAPER_PERSON_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> sheets.print(test, 0, List.of(stranger.id()), null))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_PAPER_NOTHING_TO_PRINT,
                assertThrows(RefusalResponse.class, () -> sheets.print(empty, 1, List.of(), null))
                        .refusal());
        assertTrue(quizPaperSheetRepo.findByTest(test.id()).isEmpty(), "a refused print leaves no sheet behind");
    }

    /** The same seed and number shuffle a question the same way every time, which is what entering relies on. */
    @Test
    void aSheetsOrderCanBeToldAgain() {
        var config = new QuestionConfig.MultipleChoice(
                List.of(
                        new QuestionConfig.MultipleChoice.ChoiceOption("A", true),
                        new QuestionConfig.MultipleChoice.ChoiceOption("B", false),
                        new QuestionConfig.MultipleChoice.ChoiceOption("C", false),
                        new QuestionConfig.MultipleChoice.ChoiceOption("D", false)),
                1);
        var first = QuizSheetBody.of(config, false, QuizSheetBody.PictureFiles.NONE, QuizPdfService.shuffleOf(42, 3));
        var again = QuizSheetBody.of(config, false, QuizSheetBody.PictureFiles.NONE, QuizPdfService.shuffleOf(42, 3));

        assertEquals(first, again);
    }
}
