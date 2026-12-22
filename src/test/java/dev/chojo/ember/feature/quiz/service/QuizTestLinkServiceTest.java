/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.SectionEntry;
import dev.chojo.ember.feature.quiz.entity.SourceEntry;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A test link lists the people the test is meant for, binds the attempt of a picked name to one phone and counts
 * how often the running attempt's page went to the background.
 */
class QuizTestLinkServiceTest extends RepositoryTestBase {
    private static QuizTestLinkService links;
    private static QuizTestAccessService access;
    private static final ModuleAvailability modules = mock(ModuleAvailability.class);
    private static QuizAttemptService attempts;
    private static QuizTestService tests;
    private static Station station;
    private static List<Account> accounts;
    private static StationMember maier;
    private static StationMember mueller;
    private static StationMember weber;
    private static StationMember former;
    private static StationMember stranger;
    private static Station otherStation;
    private static int catalogId;

    @BeforeAll
    static void setup() {
        attempts = new QuizAttemptService(
                quizTestRepo,
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                new QuizAnswerGrader());
        tests = new QuizTestService(
                quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), restrictionService);
        access = new QuizTestAccessService(quizTestRepo, restrictionService, memberNameResolver);
        links = new QuizTestLinkService(
                quizTestRepo, attempts, access, stationMemberRepo, new PublicMemberNames(memberNameResolver), modules);
        station = stationRepo.create("QuizLinkStation");
        accounts = List.of(
                accountRepo.create("quiz-link-maier@test.com", "Lena", "Maier"),
                accountRepo.create("quiz-link-mueller@test.com", "Lena", "Müller"),
                accountRepo.create("quiz-link-weber@test.com", "Tom", "Weber"),
                accountRepo.create("quiz-link-former@test.com", "Lena", "Alt"),
                accountRepo.create("quiz-link-other@test.com", "Lena", "Fremd"));
        maier = stationMemberRepo.create(station.id(), accounts.get(0).id());
        mueller = stationMemberRepo.create(station.id(), accounts.get(1).id());
        weber = stationMemberRepo.create(station.id(), accounts.get(2).id());
        former = stationMemberRepo.create(station.id(), accounts.get(3).id());
        stationMemberRepo.setFormer(former.id(), true);
        otherStation = stationRepo.create("QuizLinkOtherStation");
        stranger = stationMemberRepo.create(otherStation.id(), accounts.get(4).id());
        catalogId = quizCatalogRepo
                .create(station.id(), "Link Catalog", "", false, CatalogMetadata.none(), null)
                .id();
        quizCatalogRepo.createQuestion(
                catalogId,
                null,
                QuizQuestionType.TRUE_FALSE,
                "Wahr?",
                "",
                null,
                1,
                false,
                "{\"correctAnswer\":true}",
                0);
    }

    @AfterAll
    static void cleanup() {
        for (var test : tests.findTests(station.id())) tests.deleteTest(test.id());
        for (var question : quizCatalogRepo.findQuestions(catalogId)) quizCatalogRepo.deleteQuestion(question.id());
        quizCatalogRepo.delete(catalogId);
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accounts.forEach(account -> accountRepo.delete(account.id()));
    }

    private static QuizTest activeTestForTheLenas(String title) {
        var test = tests.createTest(station.id(), title, "", null, false, false, maier.id());
        tests.replaceSections(
                test.id(), List.of(new SectionEntry("S", "", List.of(new SourceEntry(catalogId, null, 0)))));
        tests.activateTest(test.id());
        restrictionService.setRestrictions(
                RestrictionType.QUIZ_TEST,
                test.id(),
                new RestrictionSelection(
                        null, null, null, List.of(maier.id(), mueller.id(), former.id()), RestrictionMode.OR));
        return quizTestRepo.findById(test.id()).orElseThrow();
    }

    private static void refused(QuizRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void namesTheLenasInFullAndLeavesOutWhoTheTestIsNotFor() {
        var test = activeTestForTheLenas("Names");
        var link = links.renewLink(test.id());

        var listed = links.names(links.openTest(link));

        assertEquals(
                List.of("Lena Maier", "Lena Müller"),
                listed.stream().map(QuizTestLinkService.LinkName::name).toList());
        refused(QuizRefusal.QUIZ_LINK_NAME_NOT_HERE, () -> links.claim(link, weber.id(), false));
    }

    @Test
    void aPickedNameRunsOnOnePhoneUntilItIsFreed() {
        var test = activeTestForTheLenas("Claim");
        var link = links.renewLink(test.id());

        var first = links.claim(link, maier.id(), false);

        assertEquals(
                first.attempt().id(),
                links.attemptOf(first.attemptToken()).attempt().id());
        assertTrue(links.names(test).stream().anyMatch(name -> name.memberId() == maier.id() && name.taken()));
        refused(QuizRefusal.QUIZ_LINK_NAME_TAKEN, () -> links.claim(link, maier.id(), false));

        assertTrue(links.release(test.id(), maier.id()));
        var second = links.claim(link, maier.id(), false);

        assertEquals(first.attempt().id(), second.attempt().id());
        assertNotEquals(first.attemptToken(), second.attemptToken());
        refused(QuizRefusal.QUIZ_LINK_ATTEMPT_NOT_HERE, () -> links.attemptOf(first.attemptToken()));
    }

    /** Another device that confirms the name takes the running attempt over, and the first one holds nothing. */
    @Test
    void anotherDeviceTakesTheAttemptOverWhenItConfirms() {
        var test = activeTestForTheLenas("Take over");
        var link = links.renewLink(test.id());
        var first = links.claim(link, maier.id(), false);
        attempts.saveAnswer(
                first.attempt().id(),
                attempts.findAttemptQuestions(first.attempt().id()).getFirst().questionId(),
                "{\"value\":true}");

        var second = links.claim(link, maier.id(), true);

        assertEquals(first.attempt().id(), second.attempt().id());
        assertEquals(
                first.attempt().id(),
                links.attemptOf(second.attemptToken()).attempt().id());
        refused(QuizRefusal.QUIZ_LINK_ATTEMPT_NOT_HERE, () -> links.attemptOf(first.attemptToken()));
        assertEquals(1, attempts.findAnswers(second.attempt().id()).size());
    }

    @Test
    void aRenewedLinkEndsTheOldOneAndAClosedTestIsNotOpen() {
        var test = activeTestForTheLenas("Renew");
        var old = links.renewLink(test.id());
        var renewed = links.renewLink(test.id());

        refused(QuizRefusal.QUIZ_LINK_NOT_HERE, () -> links.openTest(old));
        assertEquals(test.id(), links.openTest(renewed).id());

        tests.closeTest(test.id());
        refused(QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN, () -> links.openTest(renewed));
        links.removeLink(test.id());
        refused(QuizRefusal.QUIZ_LINK_NOT_HERE, () -> links.openTest(renewed));
    }

    @Test
    void backgroundSwitchesCountWhileTheAttemptRunsAndAHandedInNameIsGone() {
        var test = activeTestForTheLenas("Background");
        var link = links.renewLink(test.id());
        var claim = links.claim(link, mueller.id(), false);

        links.countBackground(claim.attempt().id());
        links.countBackground(claim.attempt().id());
        attempts.submitAttempt(claim.attempt().id());
        links.countBackground(claim.attempt().id());

        assertEquals(
                2,
                quizTestRepo.findAttemptById(claim.attempt().id()).orElseThrow().backgroundCount());
        assertTrue(links.names(test).stream().noneMatch(name -> name.memberId() == mueller.id()));
        refused(QuizRefusal.QUIZ_LINK_ALREADY_HANDED_IN, () -> links.claim(link, mueller.id(), false));
    }

    @Test
    void onlyCurrentMembersTheTestIsMeantForCanBePicked() {
        var test = activeTestForTheLenas("Who");
        var link = links.renewLink(test.id());

        refused(QuizRefusal.QUIZ_LINK_NAME_NOT_HERE, () -> links.claim(link, former.id(), false));
        refused(QuizRefusal.QUIZ_LINK_NAME_NOT_HERE, () -> links.claim(link, stranger.id(), false));
        assertTrue(links.names(test).stream().noneMatch(name -> name.memberId() == former.id()));

        access.grantMemberAccess(test.id(), former.id(), null);
        assertTrue(links.names(test).stream().noneMatch(name -> name.memberId() == former.id()));
        refused(QuizRefusal.QUIZ_LINK_NAME_NOT_HERE, () -> links.claim(link, former.id(), false));
        access.grantMemberAccess(test.id(), weber.id(), null);
        assertTrue(links.names(test).stream().anyMatch(name -> name.name().equals("Tom W.")));
        assertEquals(weber.id(), links.claim(link, weber.id(), false).attempt().memberId());
    }

    /** After the test's end the link lists and admits only the make-up writers, those with an open direct grant. */
    @Test
    void afterTheEndOnlyMakeUpWritersUseTheLink() {
        var test = activeTestForTheLenas("Ended");
        quizTestRepo.update(
                test.id(),
                "Ended",
                "",
                null,
                false,
                false,
                Instant.now().minusSeconds(86400),
                Instant.now().minusSeconds(3600));
        var link = links.renewLink(test.id());
        var ended = links.openTest(link);

        assertTrue(links.names(ended).isEmpty());
        refused(QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN, () -> links.claim(link, maier.id(), false));

        access.grantMemberAccess(test.id(), maier.id(), null);

        assertEquals(
                List.of("Lena M."),
                links.names(ended).stream()
                        .map(QuizTestLinkService.LinkName::name)
                        .toList());
        var claim = links.claim(link, maier.id(), false);
        assertEquals(
                claim.attempt().id(),
                links.attemptOf(claim.attemptToken()).attempt().id());
        refused(QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN, () -> links.claim(link, mueller.id(), false));
    }

    @Test
    void aTestBeforeItsStartIsNotOpen() {
        var test = tests.createTest(
                station.id(), "Later", "", null, false, false, Instant.now().plusSeconds(3600), null, maier.id());
        tests.replaceSections(
                test.id(), List.of(new SectionEntry("S", "", List.of(new SourceEntry(catalogId, null, 0)))));
        tests.activateTest(test.id());
        var link = links.renewLink(test.id());

        refused(QuizRefusal.QUIZ_LINK_TEST_NOT_OPEN, () -> links.openTest(link));
    }

    @Test
    void aRunningAttemptGoesOnAfterTheLinkIsRenewedButAnUnknownTokenHoldsNone() {
        var test = activeTestForTheLenas("Renewed while writing");
        var claim = links.claim(links.renewLink(test.id()), maier.id(), false);

        links.renewLink(test.id());
        links.removeLink(test.id());

        assertEquals(
                claim.attempt().id(),
                links.attemptOf(claim.attemptToken()).attempt().id());
        refused(QuizRefusal.QUIZ_LINK_ATTEMPT_NOT_HERE, () -> links.attemptOf("unknown"));
    }

    @Test
    void aLinkLeadsNowhereWhileTheQuizIsSwitchedOff() {
        var test = activeTestForTheLenas("Switched off");
        var link = links.renewLink(test.id());
        var claim = links.claim(link, mueller.id(), false);

        when(modules.disabledAt(station.id())).thenReturn(Set.of(StationModule.QUIZ));
        try {
            refused(QuizRefusal.QUIZ_LINK_NOT_HERE, () -> links.openTest(link));
            refused(QuizRefusal.QUIZ_LINK_ATTEMPT_NOT_HERE, () -> links.attemptOf(claim.attemptToken()));
        } finally {
            when(modules.disabledAt(station.id())).thenReturn(Set.of());
        }
    }
}
