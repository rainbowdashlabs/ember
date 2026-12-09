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
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A live quiz starts from the gradable questions of a catalog, lists the station's current members on its join page
 * and lets each of them join on one phone.
 */
class LiveQuizServiceTest extends RepositoryTestBase {
    private static final ModuleAvailability modules = mock(ModuleAvailability.class);
    private static LiveQuizService live;
    private static Station station;
    private static Station otherStation;
    private static List<Account> accounts;
    private static StationMember maier;
    private static StationMember mueller;
    private static StationMember former;
    private static StationMember stranger;
    private static StationMember mayer;
    private static QuizCatalog catalog;
    private static int categoryId;
    private static int trueFalse;
    private static int multipleChoice;
    private static int inCategory;

    @BeforeAll
    static void setup() {
        live = new LiveQuizService(
                new LiveQuizSessions(),
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                stationMemberRepo,
                new PublicMemberNames(memberNameResolver),
                modules);
        station = stationRepo.create("LiveQuizStation");
        otherStation = stationRepo.create("LiveQuizOtherStation");
        accounts = List.of(
                accountRepo.create("live-quiz-maier@test.com", "Lena", "Maier"),
                accountRepo.create("live-quiz-mueller@test.com", "Anna", "Müller"),
                accountRepo.create("live-quiz-former@test.com", "Paul", "Alt"),
                accountRepo.create("live-quiz-stranger@test.com", "Tom", "Fremd"),
                accountRepo.create("live-quiz-mayer@test.com", "Lena", "Mayer"));
        maier = stationMemberRepo.create(station.id(), accounts.get(0).id());
        mueller = stationMemberRepo.create(station.id(), accounts.get(1).id());
        former = stationMemberRepo.create(station.id(), accounts.get(2).id());
        stationMemberRepo.setFormer(former.id(), true);
        stranger = stationMemberRepo.create(otherStation.id(), accounts.get(3).id());
        mayer = stationMemberRepo.create(station.id(), accounts.get(4).id());
        catalog = quizCatalogRepo.create(station.id(), "Knoten", "", false, CatalogMetadata.none(), null);
        categoryId =
                quizCatalogRepo.createCategory(station.id(), "Stiche", "", 0).id();
        multipleChoice = question(
                null,
                QuizQuestionType.MULTIPLE_CHOICE,
                "{\"options\":[{\"text\":\"a\",\"correct\":true},{\"text\":\"b\",\"correct\":false}]}",
                2);
        trueFalse = question(null, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":true}", 1);
        question(null, QuizQuestionType.FREE_ANSWER, "{}", 0);
        inCategory = question(categoryId, QuizQuestionType.TRUE_FALSE, "{\"correctAnswer\":false}", 3);
    }

    private static int question(Integer category, QuizQuestionType type, String config, int position) {
        return quizCatalogRepo
                .createQuestion(catalog.id(), category, type, type.name(), "", null, 1, false, config, position)
                .id();
    }

    @AfterAll
    static void cleanup() {
        for (var question : quizCatalogRepo.findQuestions(catalog.id())) quizCatalogRepo.deleteQuestion(question.id());
        quizCatalogRepo.delete(catalog.id());
        quizCatalogRepo.deleteCategory(categoryId);
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accounts.forEach(account -> accountRepo.delete(account.id()));
    }

    @BeforeEach
    void quizOn() {
        when(modules.disabledAt(station.id())).thenReturn(Set.of());
    }

    private static void refused(QuizRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void aSessionAsksTheGradableQuestionsInCatalogOrder() {
        var session = live.start(catalog, null, null, 20, true);

        assertEquals(List.of(trueFalse, multipleChoice, inCategory), session.questionIds());
        assertEquals("Knoten", session.title());
        assertEquals(20, session.secondsPerQuestion());
        assertTrue(session.speedCounts());
    }

    @Test
    void aCategoryOrASelectionNarrowsTheQuestions() {
        assertEquals(
                List.of(inCategory),
                live.start(catalog, categoryId, null, 30, false).questionIds());
        assertEquals(
                List.of(multipleChoice),
                live.start(catalog, null, List.of(multipleChoice, 999_999), 30, false)
                        .questionIds());
    }

    @Test
    void aSessionWithoutGradableQuestionsOrWithAnOddTimeIsNotStarted() {
        var freeOnly = quizCatalogRepo.findQuestions(catalog.id()).stream()
                .filter(question -> question.quizQuestionType() == QuizQuestionType.FREE_ANSWER)
                .map(question -> question.id())
                .toList();

        refused(QuizRefusal.QUIZ_LIVE_NO_QUESTIONS, () -> live.start(catalog, null, freeOnly, 30, false));
        refused(QuizRefusal.QUIZ_LIVE_SECONDS_OUT_OF_RANGE, () -> live.start(catalog, null, null, 4, false));
        refused(QuizRefusal.QUIZ_LIVE_SECONDS_OUT_OF_RANGE, () -> live.start(catalog, null, null, 301, false));
    }

    @Test
    void theJoinPageListsTheCurrentMembersByNameAndWhoHasJoined() {
        var session = live.start(catalog, null, null, 30, false);
        live.join(session, maier.id());

        var names = live.names(session);

        assertEquals(
                List.of("Anna M.", "Lena Maier", "Lena Mayer"),
                names.stream().map(LiveQuizService.JoinName::name).toList());
        assertTrue(names.stream().anyMatch(name -> name.memberId() == maier.id() && name.joined()));
        assertTrue(names.stream().noneMatch(name -> name.memberId() == former.id()));
    }

    @Test
    void aMemberJoinsOnOnePhoneAndIsKnownByItsToken() {
        var session = live.start(catalog, null, null, 30, false);

        var token = live.join(session, mueller.id());

        assertEquals(mueller.id(), live.participant(session, token).memberId());
        assertEquals("Anna M.", live.participant(session, token).name());
        refused(QuizRefusal.QUIZ_LIVE_NAME_TAKEN, () -> live.join(session, mueller.id()));
        refused(QuizRefusal.QUIZ_LIVE_PARTICIPANT_NOT_HERE, () -> live.participant(session, "not-a-token"));
    }

    @Test
    void twoWhoWouldReadTheSameJoinUnderTheirFullNames() {
        var session = live.start(catalog, null, null, 30, false);

        var maierToken = live.join(session, maier.id());
        var mayerToken = live.join(session, mayer.id());

        assertEquals("Lena Maier", live.participant(session, maierToken).name());
        assertEquals("Lena Mayer", live.participant(session, mayerToken).name());
    }

    @Test
    void neitherAFormerMemberNorOneOfAnotherStationJoins() {
        var session = live.start(catalog, null, null, 30, false);

        refused(QuizRefusal.QUIZ_LIVE_NAME_NOT_HERE, () -> live.join(session, former.id()));
        refused(QuizRefusal.QUIZ_LIVE_NAME_NOT_HERE, () -> live.join(session, stranger.id()));
    }

    @Test
    void anotherStationDoesNotReachTheSessionAndAnEndedOneLeadsNowhere() {
        var session = live.start(catalog, null, null, 30, false);

        assertEquals(session, live.hosted(station.id(), session.id()));
        refused(QuizRefusal.QUIZ_LIVE_NOT_HERE, () -> live.hosted(otherStation.id(), session.id()));
        refused(QuizRefusal.QUIZ_LIVE_NOT_HERE, () -> live.end(otherStation.id(), session.id()));
        refused(QuizRefusal.QUIZ_LIVE_NOT_HERE, () -> live.hosted(station.id(), UUID.randomUUID()));

        live.end(station.id(), session.id());

        refused(QuizRefusal.QUIZ_LIVE_NOT_HERE, () -> live.joinable(session.code()));
    }

    @Test
    void aCodeLeadsNowhereWhileTheQuizIsSwitchedOff() {
        var session = live.start(catalog, null, null, 30, false);
        assertEquals(session, live.joinable(session.code()));

        when(modules.disabledAt(station.id())).thenReturn(Set.of(StationModule.QUIZ));

        refused(QuizRefusal.QUIZ_LIVE_NOT_HERE, () -> live.joinable(session.code()));
        assertNotEquals(
                session.code(), live.start(catalog, null, null, 30, false).code());
    }
}
