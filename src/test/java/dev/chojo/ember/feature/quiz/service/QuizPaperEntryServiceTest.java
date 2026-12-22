/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService;
import dev.chojo.ember.feature.protocol.service.TestProtocolExaminerService;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * What was written on a returned sheet is read in the sheet's own terms and kept as a graded attempt of
 * the person who wrote it.
 */
class QuizPaperEntryServiceTest extends RepositoryTestBase {
    private static final String TERMS = "\"terms\":[{\"id\":\"t1\",\"text\":\"Strahlrohr\"},"
            + "{\"id\":\"t2\",\"text\":\"Kupplung\"},{\"id\":\"t3\",\"text\":\"Ablenker\"}]";

    private static QuizPaperEntryService entries;
    private static QuizPdfService pdf;
    private static QuizTestService testService;
    private static QuizPracticalService practical;

    @BeforeAll
    static void setup() {
        testService = new QuizTestService(
                quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), mock(RestrictionService.class));
        var backend = localStorage();
        var storage = new StorageService(new StorageBackendResolver(backend), backend);
        pdf = new QuizPdfService(
                quizTestRepo,
                quizCatalogRepo,
                new QuizQuestionImageService(new ImageVariants(storage), stationRepo),
                new QuizQuestionPictureService(quizQuestionPictureRepo, new ImageVariants(storage), stationRepo),
                stationRepo);
        var examiners = mock(TestProtocolExaminerService.class);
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
        entries = new QuizPaperEntryService(
                quizPaperSheetRepo,
                quizTestRepo,
                stationMemberRepo,
                memberNameResolver,
                new QuizAnswerGrader(),
                practical);
    }

    private static QuizTest testWith(Station station, QuizQuestionType type, String config, double points) {
        var catalog = quizCatalogRepo.create(station.id(), "Papier", "", false, CatalogMetadata.none(), null);
        var category = quizCatalogRepo.createCategory(station.id(), "Papier", "", 0);
        quizCatalogRepo.createQuestion(catalog.id(), category.id(), type, "Frage", "", null, points, false, config, 0);
        var test = quizTestRepo.create(station.id(), "Papiertest", "", 20, false, false, 0);
        var section = quizTestRepo.createSection(test.id(), "Teil", "", 0);
        quizTestRepo.createSource(section.id(), catalog.id(), List.of(category.id()), 1);
        testService.activateTest(test.id());
        return quizTestRepo.findById(test.id()).orElseThrow();
    }

    private static QuizPaperSheet sheetOf(QuizTest test, Integer memberId, long seed) {
        var snapshot = new PaperSheetSnapshot(seed, pdf.printableQuestions(test.id()));
        return quizPaperSheetRepo.create(
                test.id(), "S" + seed + test.id(), memberId, null, Json.MAPPER.writeValueAsString(snapshot));
    }

    private static StationMember member(Station station, String mail) {
        return stationMemberRepo.create(
                station.id(), accountRepo.create(mail, "Papier", "Person").id());
    }

    /** Ticks in printed positions are read back to the options they were printed for, whatever the shuffle. */
    @Test
    void ticksArePairedWithTheOptionsAsPrinted() {
        var station = stationRepo.create("Papier ticks");
        var person = member(station, "papier-ticks@test.com");
        var test = testWith(
                station,
                QuizQuestionType.MULTIPLE_CHOICE,
                "{\"options\":[{\"text\":\"Richtig\",\"correct\":true},{\"text\":\"Falsch\",\"correct\":false},"
                        + "{\"text\":\"Auch falsch\",\"correct\":false}],\"pointsPerCorrect\":1}",
                1);
        var sheet = sheetOf(test, person.id(), 7);
        var printed = (QuizSheetBody.SheetChoice)
                entries.entry(sheet).questions().getFirst().printed();
        int correctPosition = 0;
        while (!printed.options().get(correctPosition).correct()) correctPosition++;

        int attemptId = entries.enter(sheet, new PaperEntry.Request(null, Map.of(1, ticked(correctPosition))));

        var answer = quizTestRepo.findAnswers(attemptId).getFirst();
        assertEquals(1.0, answer.points());
        assertTrue(answer.graded());
        assertEquals(
                attemptId,
                quizPaperSheetRepo.findByCode(sheet.code()).orElseThrow().attemptId());
        assertTrue(quizTestRepo.findAttemptById(attemptId).orElseThrow().onPaper(), "the attempt is marked as paper");
        assertEquals(7L, quizTestRepo.findSeed(attemptId), "the attempt is shuffled as the sheet was printed");
        assertEquals(0, quizTestRepo.findAttemptQuestions(attemptId).getFirst().position());
    }

    /** Marker numbers written beside terms become placements on the places those markers stand for. */
    @Test
    void markerNumbersBecomePlacements() {
        var station = stationRepo.create("Papier label");
        var test = testWith(
                station,
                QuizQuestionType.IMAGE_LABEL,
                "{\"mode\":\"MARKERS\",\"places\":[{\"id\":\"p1\",\"x\":0.2,\"y\":0.2,\"termId\":\"t1\"},"
                        + "{\"id\":\"p2\",\"x\":0.8,\"y\":0.8,\"termId\":\"t2\"}]," + TERMS + "}",
                2);
        var sheet = sheetOf(test, null, 11);
        var question = sheet.snapshot().questions().getFirst();
        var written = new PaperEntry.Written(
                null, null, null, null, null, Map.of("t1", 1, "t2", 2, "t3", 1), null, null, null, null);

        var answer = (QuizAnswerValue.ImageLabel) QuizPaperEntryService.answerOf(sheet, question, written);

        assertNotNull(answer);
        assertEquals("p1", answer.placements().get("t1").placeId());
        assertEquals("p2", answer.placements().get("t2").placeId());
    }

    /** A circled point is kept as the point it is, and graded against the term's zone. */
    @Test
    void circledPointsAreKeptAsPoints() {
        var station = stationRepo.create("Papier zones");
        var test = testWith(
                station,
                QuizQuestionType.IMAGE_LABEL,
                "{\"mode\":\"ZONES\",\"places\":[{\"id\":\"p1\",\"x\":0.2,\"y\":0.2,"
                        + "\"zone\":{\"x\":0.2,\"y\":0.2,\"rx\":0.1,\"ry\":0.1},\"termId\":\"t1\"}]," + TERMS + "}",
                1);
        var sheet = sheetOf(test, null, 13);
        var question = sheet.snapshot().questions().getFirst();
        var written = new PaperEntry.Written(
                null, null, null, null, null, null, Map.of("t1", new PaperEntry.Point(0.22, 0.18)), null, null, null);

        var answer = (QuizAnswerValue.ImageLabel) QuizPaperEntryService.answerOf(sheet, question, written);

        assertEquals(0.22, answer.placements().get("t1").x());
    }

    /** A term number written under a picture becomes the term the sheet printed under that number. */
    @Test
    void termNumbersUnderPicturesBecomeMatches() {
        var station = stationRepo.create("Papier match");
        var test = testWith(
                station,
                QuizQuestionType.IMAGE_MATCH,
                "{\"items\":[{\"id\":\"i1\",\"pictureKey\":null,\"termId\":\"t1\"}]," + TERMS + "}",
                1);
        var sheet = sheetOf(test, null, 17);
        var question = sheet.snapshot().questions().getFirst();
        var printed = (QuizSheetBody.SheetMatching)
                entries.entry(sheet).questions().getFirst().printed();
        int number = printed.terms().stream()
                .filter(term -> term.id().equals("t1"))
                .findFirst()
                .orElseThrow()
                .number();
        var written =
                new PaperEntry.Written(null, null, null, null, null, null, null, Map.of("i1", number), null, null);

        var answer = (QuizAnswerValue.ImageMatch) QuizPaperEntryService.answerOf(sheet, question, written);

        assertEquals(Map.of("i1", "t1"), answer.matches());
    }

    /** Numbers written beside printed steps put the steps in the order those numbers give. */
    @Test
    void writtenNumbersOrderThePrintedSteps() {
        var station = stationRepo.create("Papier order");
        var test = testWith(
                station,
                QuizQuestionType.ORDERING,
                "{\"items\":[\"Eins\",\"Zwei\",\"Drei\"],\"pointsPerCorrect\":1}",
                3);
        var sheet = sheetOf(test, null, 19);
        var question = sheet.snapshot().questions().getFirst();
        var printed = (QuizSheetBody.SheetOrdering)
                entries.entry(sheet).questions().getFirst().printed();
        var numbers = new HashMap<String, Integer>();
        for (int position = 0; position < printed.order().size(); position++) {
            numbers.put(String.valueOf(position), printed.order().get(position) + 1);
        }
        var written = new PaperEntry.Written(null, null, null, null, numbers, null, null, null, null, null);

        var answer = (QuizAnswerValue.Ordering) QuizPaperEntryService.answerOf(sheet, question, written);

        assertEquals(List.of(0, 1, 2), answer.order());
    }

    @Test
    void aSheetIsEnteredOnceForSomeoneWithoutAnAttempt() {
        var station = stationRepo.create("Papier refusals");
        var person = member(station, "papier-refusals@test.com");
        var other = stationRepo.create("Papier elsewhere");
        var stranger = member(other, "papier-elsewhere@test.com");
        var test = testWith(station, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 1);
        var blank = sheetOf(test, null, 23);
        var second = sheetOf(test, null, 29);
        var voided = sheetOf(test, null, 31);

        assertRefused(
                QuizRefusal.QUIZ_PAPER_PERSON_MISSING, () -> entries.enter(blank, new PaperEntry.Request(null, null)));
        assertRefused(
                QuizRefusal.QUIZ_PAPER_PERSON_NOT_HERE,
                () -> entries.enter(blank, new PaperEntry.Request(stranger.id(), null)));
        entries.enter(blank, new PaperEntry.Request(person.id(), null));
        var entered = quizPaperSheetRepo.findByCode(blank.code()).orElseThrow();
        assertRefused(
                QuizRefusal.QUIZ_PAPER_SHEET_ENTERED,
                () -> entries.enter(entered, new PaperEntry.Request(person.id(), null)));
        assertRefused(
                QuizRefusal.QUIZ_PAPER_PERSON_HAS_AN_ATTEMPT,
                () -> entries.enter(second, new PaperEntry.Request(person.id(), null)));
        entries.voidSheet(voided);
        var gone = quizPaperSheetRepo.findByCode(voided.code()).orElseThrow();
        assertRefused(
                QuizRefusal.QUIZ_PAPER_SHEET_VOIDED,
                () -> entries.enter(gone, new PaperEntry.Request(person.id(), null)));
        assertRefused(QuizRefusal.QUIZ_PAPER_SHEET_NOT_HERE, () -> entries.requireSheet(other.id(), second.code()));
    }

    /** Steps without a number written stay unplaced, and a number given twice counts once. */
    @Test
    void stepsWithoutANumberStayUnplaced() {
        var ordering = new QuizSheetBody.SheetOrdering(List.of("C", "A", "B"), List.of(2, 0, 1));
        var written =
                new PaperEntry.Written(null, null, null, null, Map.of("1", 1, "2", 1), null, null, null, null, null);

        assertEquals(List.of(0, -1, -1), QuizPaperEntryService.orderOf(ordering, written));
    }

    /** A sheet is graded against the question as printed, whatever was changed on it since. */
    @Test
    void aSheetIsGradedAgainstTheQuestionAsPrinted() {
        var station = stationRepo.create("Papier printed");
        var person = member(station, "papier-printed@test.com");
        var test = testWith(station, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 1);
        var sheet = sheetOf(test, person.id(), 37);
        var live = quizCatalogRepo
                .findQuestionById(sheet.snapshot().questions().getFirst().questionId())
                .orElseThrow();
        quizCatalogRepo.updateQuestion(
                live.id(),
                live.categoryId(),
                live.title(),
                live.description(),
                null,
                5,
                false,
                "{\"correctAnswer\":false}",
                live.position());
        var written = new PaperEntry.Written(null, true, null, null, null, null, null, null, null, null);

        int attemptId = entries.enter(sheet, new PaperEntry.Request(null, Map.of(1, written)));

        assertEquals(1.0, quizTestRepo.findAnswers(attemptId).getFirst().points());
    }

    /** A number written beside a left-hand item becomes the right-hand text printed at that position. */
    @Test
    void writtenConnectionsBecomeTheRightHandTexts() {
        var station = stationRepo.create("Papier connect");
        var test = testWith(
                station,
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"LF\",\"right\":\"Loeschfahrzeug\"},"
                        + "{\"left\":\"DLK\",\"right\":\"Drehleiter\"}],\"pointsPerCorrect\":1}",
                2);
        var sheet = sheetOf(test, null, 41);
        var question = sheet.snapshot().questions().getFirst();
        var printed = (QuizSheetBody.SheetConnect)
                entries.entry(sheet).questions().getFirst().printed();
        int ladder = 0;
        while (!printed.right().get(ladder).text().equals("Drehleiter")) ladder++;
        var written =
                new PaperEntry.Written(null, null, null, Map.of("DLK", ladder), null, null, null, null, null, null);

        var answer = (QuizAnswerValue.Connect) QuizPaperEntryService.answerOf(sheet, question, written);

        assertEquals(Map.of("1", "Drehleiter"), answer.pairs());
    }

    private static int printedPlace(QuizSheetBody.SheetConnect printed, String right) {
        int place = 0;
        while (!printed.right().get(place).text().equals(right)) place++;
        return place;
    }

    /** Pairs entered by the place of their left entry are graded, and one joined to a right distractor earns nothing. */
    @Test
    void enteredPairsAreGradedAndARightDistractorEarnsNothing() {
        var station = stationRepo.create("Papier connect distractor");
        var person = member(station, "papier-connect-right@test.com");
        var test = testWith(
                station,
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"LF\",\"right\":\"Loeschfahrzeug\"},"
                        + "{\"left\":\"DLK\",\"right\":\"Drehleiter\"}],"
                        + "\"distractors\":[\"Ruestwagen\"],\"distractorSide\":\"RIGHT\",\"pointsPerCorrect\":1}",
                2);
        var sheet = sheetOf(test, person.id(), 53);
        var printed = (QuizSheetBody.SheetConnect)
                entries.entry(sheet).questions().getFirst().printed();
        var written = new PaperEntry.Written(
                null,
                null,
                null,
                Map.of("0", printedPlace(printed, "Loeschfahrzeug"), "1", printedPlace(printed, "Ruestwagen")),
                null,
                null,
                null,
                null,
                null,
                null);

        int attemptId = entries.enter(sheet, new PaperEntry.Request(null, Map.of(1, written)));

        assertEquals(3, printed.right().size());
        assertEquals(1.0, quizTestRepo.findAnswers(attemptId).getFirst().points());
    }

    /** A left distractor left without a line costs nothing; one given a line is kept and earns nothing. */
    @Test
    void aLeftDistractorIsKeptAndEarnsNothing() {
        var station = stationRepo.create("Papier connect left");
        var person = member(station, "papier-connect-left@test.com");
        var test = testWith(
                station,
                QuizQuestionType.CONNECT,
                "{\"pairs\":[{\"left\":\"LF\",\"right\":\"Loeschfahrzeug\"},"
                        + "{\"left\":\"DLK\",\"right\":\"Drehleiter\"}],"
                        + "\"distractors\":[\"RW\"],\"distractorSide\":\"LEFT\",\"pointsPerCorrect\":1}",
                2);
        var sheet = sheetOf(test, person.id(), 59);
        var printed = (QuizSheetBody.SheetConnect)
                entries.entry(sheet).questions().getFirst().printed();
        var written = new PaperEntry.Written(
                null,
                null,
                null,
                Map.of(
                        "0", printedPlace(printed, "Loeschfahrzeug"),
                        "1", printedPlace(printed, "Drehleiter"),
                        "2", printedPlace(printed, "Drehleiter")),
                null,
                null,
                null,
                null,
                null,
                null);

        int attemptId = entries.enter(sheet, new PaperEntry.Request(null, Map.of(1, written)));

        assertEquals(3, printed.left().size());
        assertEquals(2.0, quizTestRepo.findAnswers(attemptId).getFirst().points());
    }

    /** Words in gaps and a marked true or false are kept as written; nothing marked stays unanswered. */
    @Test
    void gapsAndTrueOrFalseAreKeptAsWritten() {
        var station = stationRepo.create("Papier gaps");
        var gapsTest = testWith(
                station,
                QuizQuestionType.FILL_IN_THE_BLANK,
                "{\"text\":\"Ein _ ist rot\",\"answers\":[\"Hydrant\"]}",
                1);
        var gapsSheet = sheetOf(gapsTest, null, 43);
        var trueFalseTest = testWith(station, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 1);
        var trueFalseSheet = sheetOf(trueFalseTest, null, 47);

        var gaps = (QuizAnswerValue.FillInTheBlank) QuizPaperEntryService.answerOf(
                gapsSheet,
                gapsSheet.snapshot().questions().getFirst(),
                new PaperEntry.Written(null, null, Map.of("0", "Hydrant"), null, null, null, null, null, null, null));
        var marked = QuizPaperEntryService.answerOf(
                trueFalseSheet,
                trueFalseSheet.snapshot().questions().getFirst(),
                new PaperEntry.Written(null, false, null, null, null, null, null, null, null, null));
        var unmarked = QuizPaperEntryService.answerOf(
                trueFalseSheet,
                trueFalseSheet.snapshot().questions().getFirst(),
                new PaperEntry.Written(null, null, null, null, null, null, null, null, null, null));

        assertEquals(Map.of("0", "Hydrant"), gaps.gaps());
        assertEquals(new QuizAnswerValue.TrueFalse(false), marked);
        assertNull(unmarked);
    }

    /** A question deleted since printing is left out, and the attempt is worth only what remains. */
    @Test
    void aQuestionDeletedSincePrintingIsLeftOut() {
        var station = stationRepo.create("Papier deleted");
        var person = member(station, "papier-deleted@test.com");
        var test = testWith(station, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 3);
        var sheet = sheetOf(test, person.id(), 53);
        quizCatalogRepo.deleteQuestion(sheet.snapshot().questions().getFirst().questionId());

        int attemptId = entries.enter(sheet, new PaperEntry.Request(null, null));

        assertTrue(quizTestRepo.findAnswers(attemptId).isEmpty());
        assertEquals(0.0, quizTestRepo.findAttemptById(attemptId).orElseThrow().maxPoints());
    }

    /** A sheet printed for someone with an attempt leads to that attempt before anything is typed. */
    @Test
    void aSheetForSomeoneWithAnAttemptLeadsToIt() {
        var station = stationRepo.create("Papier existing");
        var person = member(station, "papier-existing@test.com");
        var test = testWith(station, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 1);
        int first = entries.enter(sheetOf(test, person.id(), 59), new PaperEntry.Request(null, null));
        var second = sheetOf(test, person.id(), 61);

        assertEquals(
                List.of(new PaperEntry.WriterAttempt(person.id(), first)),
                entries.entry(second).attempts());
    }

    /** Entering a sheet of a test with a practical part puts the writer on its run, as handing in does. */
    @Test
    void enteringASheetJoinsThePracticalRun() {
        var station = stationRepo.create("Papier practical");
        var person = member(station, "papier-practical@test.com");
        var test = testWith(station, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 1);
        var protocol = testProtocolRepo.createProtocol(station.id(), "Praxis", "", 5);
        var run = testProtocolRepo.createRun(
                protocol.id(), station.id(), "Abnahme", LocalDate.of(2026, 3, 12), person.id());
        practical.linkRun(test, run.id(), null);

        entries.enter(sheetOf(test, person.id(), 67), new PaperEntry.Request(null, null));

        assertTrue(testProtocolRepo.findRunMember(run.id(), person.id()).isPresent());
    }

    private static PaperEntry.Written ticked(int position) {
        return new PaperEntry.Written(List.of(position), null, null, null, null, null, null, null, null, null);
    }

    private static void assertRefused(QuizRefusal refusal, Runnable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call::run).refusal());
    }
}
