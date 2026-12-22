/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository.GradedAttempt;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService.AttemptView;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService.CombinedResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A graded result is read by its member and their guardians only, and only while its attempt is graded. */
class QuizResultServiceTest {
    private static final int STATION = 3;
    private static final int WARD = 40;
    private static final int STRANGER = 50;

    private final QuizTestRepository tests = mock(QuizTestRepository.class);
    private final QuizAttemptService attempts = mock(QuizAttemptService.class);
    private final QuizPracticalService practical = mock(QuizPracticalService.class);
    private final GuardianPolicy guardians = mock(GuardianPolicy.class);
    private final QuizResultService service = new QuizResultService(tests, attempts, practical, guardians);
    private final StationSession reader = StationSession.of(TestSessions.member(STATION));

    private static QuizTestAttempt attempt(int id, int memberId, AttemptStatus status) {
        return new QuizTestAttempt(
                id, 6, memberId, status, Instant.EPOCH, Instant.EPOCH, null, null, 4, 5, false, 0, false);
    }

    @BeforeEach
    void setUp() {
        when(guardians.mayActFor(any(), eq(TestSessions.MEMBER_ID))).thenReturn(true);
        when(guardians.mayActFor(any(), eq(WARD))).thenReturn(true);
        var test = mock(QuizTest.class);
        when(test.stationId()).thenReturn(STATION);
        when(test.title()).thenReturn("Grundlehrgang");
        when(tests.findById(6)).thenReturn(Optional.of(test));
        when(practical.resultOf(any()))
                .thenReturn(new CombinedResult(4, 5, true, null, null, null, null, false, true, 77, false));
        when(attempts.view(any())).thenReturn(new AttemptView(List.of(), List.of(), List.of()));
    }

    @Test
    void aGuardianListsTheResultsOfAWardWithoutARunEntryToCount() {
        when(tests.findGradedAttempts(WARD, STATION))
                .thenReturn(List.of(new GradedAttempt(attempt(9, WARD, AttemptStatus.GRADED), "Grundlehrgang")));

        var results = service.results(reader, WARD);

        assertEquals(1, results.size());
        assertEquals("Grundlehrgang", results.getFirst().testTitle());
        assertNull(results.getFirst().result().offeredEntry());
    }

    @Test
    void theResultsOfSomebodyElseAreRefused() {
        var refusal = assertThrows(RefusalResponse.class, () -> service.results(reader, STRANGER));

        assertEquals(QuizRefusal.QUIZ_RESULT_NOT_YOURS, refusal.refusal());
        verify(tests, never()).findGradedAttempts(anyInt(), anyInt());
    }

    @Test
    void aGradedResultCarriesTheOwnAnswersAndTheChangedQuestions() {
        when(attempts.findAttemptById(9))
                .thenReturn(Optional.of(attempt(9, TestSessions.MEMBER_ID, AttemptStatus.GRADED)));
        var answer = new QuizTestAnswer(1, 9, 3, null, "{}", 1.0, true, 0, null, null, false, null, null);
        when(attempts.findOwnAnswers(9)).thenReturn(List.of(answer));
        when(tests.findQuestionsChangedAfterHandIn(9)).thenReturn(List.of(3));

        var result = service.result(reader.stationId(), reader.user(), 9);

        assertEquals("Grundlehrgang", result.testTitle());
        assertEquals(List.of(answer), result.answers());
        assertEquals(List.of(3), result.changedQuestionIds());
        verify(attempts, never()).findAnswers(anyInt());
    }

    @Test
    void anAttemptNotGradedOrOpenedAgainShowsNoResult() {
        when(attempts.findAttemptById(9)).thenReturn(Optional.of(attempt(9, WARD, AttemptStatus.SUBMITTED)));
        when(attempts.findAttemptById(10)).thenReturn(Optional.of(attempt(10, WARD, AttemptStatus.IN_PROGRESS)));

        assertEquals(
                QuizRefusal.QUIZ_RESULT_NOT_GRADED,
                assertThrows(RefusalResponse.class, () -> service.result(reader.stationId(), reader.user(), 9))
                        .refusal());
        assertEquals(
                QuizRefusal.QUIZ_RESULT_NOT_GRADED,
                assertThrows(RefusalResponse.class, () -> service.result(reader.stationId(), reader.user(), 10))
                        .refusal());
    }

    @Test
    void aResultOfAStrangerOrAnotherStationIsRefused() {
        when(attempts.findAttemptById(9)).thenReturn(Optional.of(attempt(9, STRANGER, AttemptStatus.GRADED)));
        var foreignTest = mock(QuizTest.class);
        when(foreignTest.stationId()).thenReturn(STATION + 1);
        when(tests.findById(8)).thenReturn(Optional.of(foreignTest));
        var foreign = new QuizTestAttempt(
                11,
                8,
                TestSessions.MEMBER_ID,
                AttemptStatus.GRADED,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                4,
                5,
                false,
                0,
                false);
        when(attempts.findAttemptById(11)).thenReturn(Optional.of(foreign));

        assertEquals(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.result(reader.stationId(), reader.user(), 9))
                        .refusal());
        assertEquals(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.result(reader.stationId(), reader.user(), 11))
                        .refusal());
        assertEquals(
                GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.result(reader.stationId(), reader.user(), 12))
                        .refusal());
    }
}
