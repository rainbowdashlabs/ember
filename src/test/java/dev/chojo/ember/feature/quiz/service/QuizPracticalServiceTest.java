/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.protocol.entity.TestProtocolRun;
import dev.chojo.ember.feature.protocol.entity.TestProtocolSection;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService.EvalMemberData;
import dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationService.EvaluationResponse;
import dev.chojo.ember.feature.protocol.service.TestProtocolExaminerService;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.repository.QuizPracticalRepository;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A test with a practical part puts the person on its protocol run when the theory is handed in, shows
 * where to go, and adds the run's points to the theory's when the run entry is complete.
 */
class QuizPracticalServiceTest extends RepositoryTestBase {
    private static QuizPracticalService practical;
    private static QuizAttemptService attempts;
    private static QuizTestService testService;
    private static TestProtocolEvaluationService evaluation;
    private static TestProtocolExaminerService examiners;

    @BeforeAll
    static void setup() {
        testService = new QuizTestService(
                quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), mock(RestrictionService.class));
        attempts = new QuizAttemptService(
                quizTestRepo,
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                new QuizAnswerGrader());
        evaluation = mock(TestProtocolEvaluationService.class);
        examiners = mock(TestProtocolExaminerService.class);
        when(examiners.examinersOf(anyInt())).thenReturn(List.of());
        practical = new QuizPracticalService(
                new QuizPracticalRepository(),
                attempts,
                testProtocolRepo,
                evaluation,
                examiners,
                memberNameResolver,
                stationRepo,
                stationMemberRepo);
    }

    private record Setup(
            Station station, StationMember person, QuizTest test, TestProtocolRun run, TestProtocolSection section) {}

    private static Setup setUp(String name) {
        var station = stationRepo.create(name);
        var person = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create(name.replace(' ', '-') + "@test.com", "Pia", "Praxis")
                        .id());
        var catalog = quizCatalogRepo.create(station.id(), "Theorie", "", false, CatalogMetadata.none(), null);
        var category = quizCatalogRepo.createCategory(station.id(), "Theorie", "", 0);
        quizCatalogRepo.createQuestion(
                catalog.id(),
                category.id(),
                QuizQuestionType.TRUE_FALSE,
                "Wahr?",
                "",
                null,
                10,
                false,
                "{\"correctAnswer\":true}",
                0);
        var created = quizTestRepo.create(station.id(), "Leistungsabzeichen", "", 20, false, false, 0);
        var section = quizTestRepo.createSection(created.id(), "Teil", "", 0);
        quizTestRepo.createSource(section.id(), catalog.id(), List.of(category.id()), 1);
        testService.activateTest(created.id());
        var protocol = testProtocolRepo.createProtocol(station.id(), "Praxis", "", 5);
        var protocolSection = testProtocolRepo.createSection(protocol.id(), null, "Löschangriff", "", null, 3, 0);
        var run = testProtocolRepo.createRun(
                protocol.id(), station.id(), "Abnahme", LocalDate.of(2026, 3, 12), person.id());
        return new Setup(station, person, quizTestRepo.findById(created.id()).orElseThrow(), run, protocolSection);
    }

    private static void evaluates(Setup setup, double sectionPoints) {
        when(evaluation.evaluate(any()))
                .thenReturn(new EvaluationResponse(
                        "Praxis",
                        setup.run().testDate(),
                        List.of(setup.section()),
                        Map.of(setup.section().id(), 10.0),
                        List.of(new EvalMemberData(
                                setup.person().id(),
                                sectionPoints,
                                Map.of(setup.section().id(), sectionPoints))),
                        5));
    }

    /** Handing in the theory puts the person on the run, and the attempt counts that run entry. */
    @Test
    void handingInJoinsTheRunAndCountsTheEntry() {
        var setup = setUp("Praxis join");
        practical.linkRun(setup.test(), setup.run().id(), 50);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        attempts.saveAnswer(
                attempt.id(),
                quizTestRepo.findAttemptQuestions(attempt.id()).getFirst().questionId(),
                "{\"value\":true}");

        assertTrue(practical.submit(attempt));

        var entry =
                testProtocolRepo.findRunMember(setup.run().id(), setup.person().id());
        assertTrue(entry.isPresent(), "the person is on the run");
        evaluates(setup, 0);
        var open = practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertTrue(open.practicalOpen(), "the practical part is open until the run entry is complete");
        assertNull(open.passed());
        assertTrue(practical.noteFor(setup.test(), setup.person().id()).isPresent());
    }

    /** A complete run entry adds its points; the protocol's own thresholds still apply. */
    @Test
    void aCompleteEntryAddsItsPointsAndKeepsTheProtocolsThresholds() {
        var setup = setUp("Praxis result");
        practical.linkRun(setup.test(), setup.run().id(), 50);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        practical.submit(attempt);
        var entry = testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .orElseThrow();
        quizTestRepo.gradeAttempt(attempt.id(), 10, setup.person().id());

        testProtocolRepo.completeMember(entry.id(), 8);
        evaluates(setup, 8);
        var passed =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertEquals(18.0, passed.total());
        assertEquals(Boolean.TRUE, passed.passed());

        testProtocolRepo.completeMember(entry.id(), 2);
        evaluates(setup, 2);
        var below =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertEquals(Boolean.FALSE, below.passed(), "below the section's threshold fails however high the total");
    }

    /** A run entry recorded before the test is offered and counted once; a closed run cannot be named. */
    @Test
    void anEarlierEntryIsOfferedAndTakenOverOnce() {
        var setup = setUp("Praxis take over");
        var entry =
                testProtocolRepo.addRunMember(setup.run().id(), setup.person().id());
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        attempts.submitAttempt(attempt.id());
        practical.linkRun(setup.test(), setup.run().id(), null);
        evaluates(setup, 0);

        var before =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertEquals(entry.id(), before.offeredEntry());

        practical.takeOver(attempt, entry.id());

        var after =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertNull(after.offeredEntry());
        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_ENTRY_TAKEN,
                assertThrows(RefusalResponse.class, () -> practical.takeOver(attempt, entry.id()))
                        .refusal());
        testProtocolRepo.closeRun(setup.run().id());
        var other = testProtocolRepo.createRun(
                setup.run().protocolId(),
                setup.station().id(),
                "Zu",
                LocalDate.of(2026, 4, 1),
                setup.person().id());
        testProtocolRepo.closeRun(other.id());
        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_RUN_CLOSED,
                assertThrows(RefusalResponse.class, () -> practical.linkRun(setup.test(), other.id(), null))
                        .refusal());
        assertFalse(
                practical.attemptsOfRun(setup.station().id(), setup.run().id()).isEmpty());
    }

    /** A run of another station and a threshold outside 0 to 100 percent are refused. */
    /**
     * Choosing a protocol starts the test's own run, named after the test and dated today while the test has no start;
     * choosing it again keeps that run, and a protocol of another station is refused.
     */
    @Test
    void aProtocolStartsTheTestsOwnRunAndKeepsItWhenChosenAgain() {
        var setup = setUp("Practical Template Station");
        int protocolId = setup.run().protocolId();

        practical.setPractical(setup.test(), protocolId, 50, setup.person().id());
        var runId = practical.practicalOf(setup.test().id()).runId();
        assertNotNull(runId);
        assertNotEquals(setup.run().id(), runId, "the test starts a run of its own");
        var run = testProtocolRepo.findRunById(runId).orElseThrow();
        assertEquals("Leistungsabzeichen", run.name());
        assertEquals(StationFormat.today(setup.station()), run.testDate());
        assertEquals(protocolId, run.protocolId());

        assertEquals(
                0,
                practical.setPractical(
                        setup.test(), protocolId, 60, setup.person().id()));
        assertEquals(runId, practical.practicalOf(setup.test().id()).runId(), "the same protocol keeps the run");

        var foreign = setUp("Practical Foreign Template Station");
        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> practical.setPractical(
                                        setup.test(),
                                        foreign.run().protocolId(),
                                        null,
                                        setup.person().id()))
                        .refusal());

        practical.setPractical(setup.test(), null, null, setup.person().id());
        assertNull(practical.practicalOf(setup.test().id()).runId());
    }

    /**
     * The test's own open run follows a new title and start of the test; a run another test counts too stays as it is.
     */
    @Test
    void theTestsOwnRunFollowsItsTitleAndStart() {
        var setup = setUp("Practical Follow Station");
        practical.setPractical(
                setup.test(), setup.run().protocolId(), null, setup.person().id());
        int runId =
                Objects.requireNonNull(practical.practicalOf(setup.test().id()).runId());

        var start = LocalDate.of(2031, 5, 17)
                .atTime(10, 0)
                .atZone(StationFormat.timezoneOf(setup.station()))
                .toInstant();
        var test = setup.test();
        quizTestRepo.update(test.id(), "Leistungsabzeichen Silber", "", 20, false, false, start, null);
        practical.followTest(quizTestRepo.findById(test.id()).orElseThrow());
        var followed = testProtocolRepo.findRunById(runId).orElseThrow();
        assertEquals("Leistungsabzeichen Silber", followed.name());
        assertEquals(LocalDate.of(2031, 5, 17), followed.testDate());

        var other = quizTestRepo.create(setup.station().id(), "Zweiter Test", "", 20, false, false, 0);
        practical.linkRun(other, runId, null);
        quizTestRepo.update(test.id(), "Leistungsabzeichen Gold", "", 20, false, false, start, null);
        practical.followTest(quizTestRepo.findById(test.id()).orElseThrow());
        assertEquals(
                "Leistungsabzeichen Silber",
                testProtocolRepo.findRunById(runId).orElseThrow().name());
    }

    @Test
    void aForeignRunOrAThresholdOutOfRangeIsRefused() {
        var setup = setUp("Praxis refused");
        var other = setUp("Praxis elsewhere");

        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> practical.linkRun(
                                        setup.test(), other.run().id(), null))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_THRESHOLD_OUT_OF_RANGE,
                assertThrows(RefusalResponse.class, () -> practical.linkRun(setup.test(), null, 120))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_THRESHOLD_OUT_OF_RANGE,
                assertThrows(
                                RefusalResponse.class,
                                () -> practical.setPractical(
                                        setup.test(), null, -1, setup.person().id()))
                        .refusal());
        when(evaluation.evaluate(any())).thenReturn(null);
        assertEquals(
                List.of(),
                practical.attemptsOfRun(setup.station().id(), setup.run().id()));
    }

    /** The settings offer the station's own protocols as templates, by name regardless of case. */
    @Test
    void theStationsProtocolsAreOfferedAsTemplatesByName() {
        var setup = setUp("Praxis templates");
        var setupElsewhere = setUp("Praxis templates elsewhere");
        testProtocolRepo.createProtocol(setup.station().id(), "abzeichen", "", 5);
        testProtocolRepo.createProtocol(setup.station().id(), "Zugübung", "", 5);

        assertEquals(
                List.of("abzeichen", "Praxis", "Zugübung"),
                practical.templates(setup.station().id()).stream()
                        .map(QuizPracticalService.PracticalTemplate::name)
                        .toList());
        assertEquals(
                List.of("Praxis"),
                practical.templates(setupElsewhere.station().id()).stream()
                        .map(QuizPracticalService.PracticalTemplate::name)
                        .toList());
    }

    /** The settings offer the station's open runs with their protocol's name, and still describe a closed one. */
    @Test
    void openRunsAreOfferedAndAClosedOneStillDescribed() {
        var setup = setUp("Praxis choices");
        practical.linkRun(setup.test(), setup.run().id(), null);
        var closed = testProtocolRepo.createRun(
                setup.run().protocolId(),
                setup.station().id(),
                "Vorbei",
                LocalDate.of(2026, 1, 5),
                setup.person().id());
        testProtocolRepo.closeRun(closed.id());

        var offered = practical.openRuns(setup.station().id());

        assertEquals(
                List.of(setup.run().id()),
                offered.stream().map(QuizPracticalService.PracticalRun::id).toList());
        assertEquals("Praxis", offered.getFirst().protocol());
        testProtocolRepo.closeRun(setup.run().id());
        var named = practical.runOf(practical.practicalOf(setup.test().id())).orElseThrow();
        assertEquals("Abnahme", named.name());
        assertFalse(named.open());
    }

    /** A section's threshold counts the points of its subsections, as the protocol's own evaluation does. */
    @Test
    void aSectionThresholdCountsItsSubsections() {
        var setup = setUp("Praxis subsections");
        var child = testProtocolRepo.createSection(
                setup.run().protocolId(), setup.section().id(), "Kupplung", "", null, null, 0);
        practical.linkRun(setup.test(), setup.run().id(), 10);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        practical.submit(attempt);
        var entry = testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .orElseThrow();
        quizTestRepo.gradeAttempt(attempt.id(), 0, setup.person().id());
        testProtocolRepo.completeMember(entry.id(), 8);
        when(evaluation.evaluate(any()))
                .thenReturn(new EvaluationResponse(
                        "Praxis",
                        setup.run().testDate(),
                        List.of(setup.section(), child),
                        Map.of(setup.section().id(), 0.0, child.id(), 10.0),
                        List.of(new EvalMemberData(
                                setup.person().id(), 8.0, Map.of(setup.section().id(), 0.0, child.id(), 8.0))),
                        5));

        var result =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());

        assertEquals(Boolean.TRUE, result.passed(), "the parent's threshold of 3 is met by its subsection's 8 points");
    }

    /** Only someone with an attempt at the test is shown the note; anyone else gets the same as for no part. */
    @Test
    void theNoteIsShownOnlyWithAnAttempt() {
        var setup = setUp("Praxis note");
        practical.linkRun(setup.test(), setup.run().id(), null);
        when(examiners.examinersOf(anyInt()))
                .thenReturn(List.of(new TestProtocolExaminerService.SectionExaminers(
                        setup.section().id(), List.of(setup.person().id()))));

        assertTrue(practical.noteFor(setup.test(), setup.person().id()).isEmpty());

        practical.submit(attempts.startAttempt(setup.test().id(), setup.person().id()));
        var note = practical.noteFor(setup.test(), setup.person().id()).orElseThrow();
        assertEquals(
                List.of("Löschangriff"),
                note.stops().stream()
                        .map(QuizPracticalService.PracticalNote.Stop::section)
                        .toList());
        assertEquals(1, note.stops().getFirst().examiners().size());
        assertFalse(note.complete());
        var entry = testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .orElseThrow();
        testProtocolRepo.completeMember(entry.id(), 5);
        assertTrue(practical
                .noteFor(setup.test(), setup.person().id())
                .orElseThrow()
                .complete());
        when(examiners.examinersOf(anyInt())).thenReturn(List.of());
    }

    /** Naming another run lets go of the counted entries and tells how many; keeping the run lets go of none. */
    @Test
    void namingAnotherRunReleasesTheCountedEntries() {
        var setup = setUp("Praxis release");
        practical.linkRun(setup.test(), setup.run().id(), null);
        practical.submit(attempts.startAttempt(setup.test().id(), setup.person().id()));
        var other = testProtocolRepo.createRun(
                setup.run().protocolId(),
                setup.station().id(),
                "Zweite",
                LocalDate.of(2026, 5, 2),
                setup.person().id());

        assertEquals(0, practical.linkRun(setup.test(), setup.run().id(), 60));
        assertEquals(1, practical.linkedAttempts(setup.test().id()));
        assertEquals(1, practical.linkRun(setup.test(), other.id(), 60));
        assertEquals(0, practical.linkedAttempts(setup.test().id()));
    }

    /** Handing in on a test whose run has closed leaves the person off the run. */
    @Test
    void aClosedRunTakesNobodyNew() {
        var setup = setUp("Praxis closed");
        practical.linkRun(setup.test(), setup.run().id(), null);
        testProtocolRepo.closeRun(setup.run().id());

        practical.submit(attempts.startAttempt(setup.test().id(), setup.person().id()));

        assertTrue(testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .isEmpty());
    }

    /** A run of another station and an entry that is not the person's own are refused. */
    @Test
    void foreignRunsAndEntriesAreRefused() {
        var setup = setUp("Praxis foreign");
        var other = setUp("Praxis foreign other");
        practical.linkRun(setup.test(), setup.run().id(), null);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        attempts.submitAttempt(attempt.id());
        var strangerEntry =
                testProtocolRepo.addRunMember(setup.run().id(), other.person().id());

        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_RUN_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> practical.attemptsOfRun(
                                        setup.station().id(), other.run().id()))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_ENTRY_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> practical.takeOver(attempt, strangerEntry.id()))
                        .refusal());
    }

    /** The attempt list gets every attempt's result with the run evaluated once; an open part has no total. */
    @Test
    void theAttemptListEvaluatesTheRunOnce() {
        var setup = setUp("Praxis list");
        var second = stationMemberRepo.create(
                setup.station().id(),
                accountRepo.create("praxis-list-2@test.com", "Paul", "Praxis").id());
        practical.linkRun(setup.test(), setup.run().id(), null);
        practical.submit(attempts.startAttempt(setup.test().id(), setup.person().id()));
        practical.submit(attempts.startAttempt(setup.test().id(), second.id()));
        evaluates(setup, 0);
        clearInvocations(evaluation);

        var results = practical.attemptResults(setup.test().id());

        assertEquals(2, results.size());
        assertTrue(results.stream().allMatch(row -> row.result().practicalOpen()));
        assertTrue(results.stream().allMatch(row -> row.result().total() == null));
        verify(evaluation, times(1)).evaluate(any());
    }

    /** A handed-in attempt not graded yet gets no total and no verdict, whatever the run entry holds. */
    @Test
    void nothingIsDecidedBeforeTheTheoryIsGraded() {
        var setup = setUp("Praxis ungraded");
        practical.linkRun(setup.test(), setup.run().id(), 10);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        practical.submit(attempt);
        var entry = testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .orElseThrow();
        testProtocolRepo.completeMember(entry.id(), 8);
        evaluates(setup, 8);

        var result =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());

        assertFalse(result.theoryGraded());
        assertEquals(8.0, result.practical());
        assertNull(result.total());
        assertNull(result.passed());
    }

    /** A person the practical part is waived for joins no run, gets no note and passes on the theory alone. */
    @Test
    void aWaivedPersonIsJudgedOnTheTheoryAloneAndJoinsNoRun() {
        var setup = setUp("Praxis waived");
        practical.linkRun(setup.test(), setup.run().id(), 50);
        practical.setExemption(setup.test(), setup.person().id(), true);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());

        assertTrue(practical.submit(attempt));
        quizTestRepo.gradeAttempt(attempt.id(), 10, setup.person().id());

        assertTrue(testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .isEmpty());
        var result =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertTrue(result.practicalExempt());
        assertFalse(result.practicalOpen());
        assertNull(result.total());
        assertEquals(Boolean.TRUE, result.passed());
        assertTrue(practical.noteFor(setup.test(), setup.person().id()).isEmpty());
    }

    /** Waiving lets go of the counted run entry; asking the part again offers that entry to be counted anew. */
    @Test
    void waivingLetsGoOfTheEntryAndAskingAgainCountsItAnew() {
        var setup = setUp("Praxis waived later");
        practical.linkRun(setup.test(), setup.run().id(), 50);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        practical.submit(attempt);
        var entry = testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .orElseThrow();
        evaluates(setup, 0);
        var practicalRepository = new QuizPracticalRepository();

        practical.setExemption(setup.test(), setup.person().id(), true);
        var waived =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertTrue(waived.practicalExempt());
        assertFalse(waived.practicalOpen());
        assertNull(waived.offeredEntry());
        assertFalse(practicalRepository.findCountedRunMembers(setup.run().id()).contains(entry.id()));

        practical.setExemption(setup.test(), setup.person().id(), false);
        var asked =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertFalse(asked.practicalExempt());
        assertTrue(asked.practicalOpen());
        assertTrue(practicalRepository.findCountedRunMembers(setup.run().id()).contains(entry.id()));
    }

    /** Waived before the hand-in, nobody joins the run; asked again afterwards, the person joins it then. */
    @Test
    void aPersonWaivedBeforeHandingInJoinsTheRunOnceAskedAgain() {
        var setup = setUp("Praxis waived early");
        practical.linkRun(setup.test(), setup.run().id(), 50);
        practical.setExemption(setup.test(), setup.person().id(), true);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        practical.submit(attempt);
        assertTrue(testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .isEmpty());

        practical.setExemption(setup.test(), setup.person().id(), false);

        var entry = testProtocolRepo
                .findRunMember(setup.run().id(), setup.person().id())
                .orElseThrow();
        assertTrue(new QuizPracticalRepository()
                .findCountedRunMembers(setup.run().id())
                .contains(entry.id()));
    }

    /** A run entry cannot be counted into the attempt of a person the practical part is waived for. */
    @Test
    void noEntryIsTakenOverWhileWaived() {
        var setup = setUp("Praxis waived take over");
        var entry =
                testProtocolRepo.addRunMember(setup.run().id(), setup.person().id());
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        attempts.submitAttempt(attempt.id());
        practical.linkRun(setup.test(), setup.run().id(), null);
        practical.setExemption(setup.test(), setup.person().id(), true);

        assertEquals(
                QuizRefusal.QUIZ_PRACTICAL_WAIVED,
                assertThrows(RefusalResponse.class, () -> practical.takeOver(attempt, entry.id()))
                        .refusal());
    }

    /** Waived, the theory alone decides: the protocol's thresholds no longer count, the test's own threshold does. */
    @Test
    void aWaivedPersonPassesOrFailsOnTheTestsThresholdAlone() {
        var setup = setUp("Praxis waived threshold");
        practical.linkRun(setup.test(), setup.run().id(), 50);
        var attempt = attempts.startAttempt(setup.test().id(), setup.person().id());
        practical.submit(attempt);
        evaluates(setup, 0);
        practical.setExemption(setup.test(), setup.person().id(), true);

        quizTestRepo.gradeAttempt(attempt.id(), 10, setup.person().id());
        var passed =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertEquals(Boolean.TRUE, passed.passed(), "the protocol's failed threshold no longer counts");
        assertTrue(passed.withoutOffer().practicalExempt());

        quizTestRepo.gradeAttempt(attempt.id(), 4, setup.person().id());
        var failed =
                practical.resultOf(quizTestRepo.findAttemptById(attempt.id()).orElseThrow());
        assertEquals(Boolean.FALSE, failed.passed(), "4 of 10 stays below the test's threshold of 50 percent");
    }

    /** Asking the practical part again works for a member who has left, since it only removes the test's record. */
    @Test
    void aFormerMembersPracticalPartIsAskedAgain() {
        var setup = setUp("Praxis waived former");
        practical.setExemption(setup.test(), setup.person().id(), true);
        stationMemberRepo.setFormer(setup.person().id(), true);

        practical.setExemption(setup.test(), setup.person().id(), false);

        assertFalse(new QuizPracticalRepository()
                .isExempt(setup.test().id(), setup.person().id()));
    }

    /** Only a current member of the test's station can have the practical part waived. */
    @Test
    void aMemberOfAnotherStationIsNotWaived() {
        var setup = setUp("Praxis waived elsewhere");
        var other = setUp("Praxis waived other");

        assertEquals(
                QuizRefusal.QUIZ_MEMBER_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> practical.setExemption(
                                        setup.test(), other.person().id(), true))
                        .refusal());
    }
}
