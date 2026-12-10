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
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A live quiz starts from the gradable questions of a catalog, lists the station's current members on its join page
 * and lets each of them join on one phone.
 */
class LiveQuizServiceTest extends RepositoryTestBase {
    private static final ModuleAvailability modules = mock(ModuleAvailability.class);
    private static final TaskScheduler scheduler = mock(TaskScheduler.class);
    private static final QuizTrainingService training = mock(QuizTrainingService.class);
    private static final MutableClock clock = new MutableClock();
    private static final LiveQuizViews views = new LiveQuizViews(new QuizQuestionSanitizer(), clock);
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
        var sessions = new LiveQuizSessions(clock);
        live = new LiveQuizService(
                sessions,
                new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo),
                stationMemberRepo,
                new PublicMemberNames(memberNameResolver),
                modules,
                new LiveQuizSignals(sessions, views),
                new QuizAnswerGrader(),
                scheduler,
                training,
                clock);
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

    private LiveQuizSession twoQuestionsForTwo(boolean speedCounts) {
        var session = live.start(catalog, null, List.of(trueFalse, multipleChoice), 20, speedCounts);
        live.join(session, maier.id());
        live.join(session, mueller.id());
        return session;
    }

    private static LiveQuizSession.LiveQuizParticipant as(StationMember member) {
        return new LiveQuizSession.LiveQuizParticipant(member.id(), "");
    }

    @Test
    void theHostGoesOnQuestionByQuestionAndFinishesAfterTheLast() {
        var session = twoQuestionsForTwo(false);
        assertEquals(LiveQuizSession.LiveQuizPhase.LOBBY, session.snapshot().phase());

        live.goOn(station.id(), session.id());
        assertEquals(LiveQuizSession.LiveQuizPhase.QUESTION, session.snapshot().phase());
        assertEquals(trueFalse, session.snapshot().question().id());
        live.goOn(station.id(), session.id());
        assertEquals(0, session.snapshot().index());

        live.reveal(station.id(), session.id());
        assertEquals(LiveQuizSession.LiveQuizPhase.REVEAL, session.snapshot().phase());
        live.goOn(station.id(), session.id());
        assertEquals(multipleChoice, session.snapshot().question().id());
        live.reveal(station.id(), session.id());
        live.goOn(station.id(), session.id());

        assertEquals(LiveQuizSession.LiveQuizPhase.FINISHED, session.snapshot().phase());
    }

    @Test
    void anAnswerScoresByWhatIsRightAndHowFastAndEverybodyAnsweringRevealsIt() {
        var session = twoQuestionsForTwo(true);
        live.goOn(station.id(), session.id());
        assertEquals(20_000L, views.host(session).remainingMillis());
        clock.advance(Duration.ofSeconds(10));
        assertEquals(10_000L, views.phone(session, maier.id()).remainingMillis());

        live.answer(session, as(maier), trueFalse, "{\"value\":true}");
        assertEquals(LiveQuizSession.LiveQuizPhase.QUESTION, session.snapshot().phase());
        live.answer(session, as(mueller), trueFalse, "{\"value\":false}");

        var now = session.snapshot();
        assertEquals(LiveQuizSession.LiveQuizPhase.REVEAL, now.phase());
        assertEquals(maier.id(), now.ranking().getFirst().memberId());
        assertEquals(1250, now.ranking().getFirst().total());
        assertEquals(1250, now.ranking().getFirst().gained());
        assertEquals(0, now.ranking().get(1).total());
        assertEquals(2, now.ranking().get(1).place());
        assertEquals(List.of(1, 1), views.host(session).reveal().choices());
        var phone = views.phone(session, mueller.id());
        assertEquals(0.0, phone.result().share());
        assertEquals(2, phone.result().place());
    }

    @Test
    void theAnswersOfARevealedQuestionGoIntoTheTrainingMemoryOnce() {
        clearInvocations(training);
        var session = twoQuestionsForTwo(false);
        live.goOn(station.id(), session.id());
        live.answer(session, as(maier), trueFalse, "{\"value\":true}");
        verify(training, never()).takeLiveAnswer(maier.id(), trueFalse, 1.0);

        live.reveal(station.id(), session.id());
        live.reveal(station.id(), session.id());

        verify(training, times(1)).takeLiveAnswer(maier.id(), trueFalse, 1.0);
        verify(training, never()).takeLiveAnswer(eq(mueller.id()), eq(trueFalse), anyDouble());
    }

    @Test
    void theAnswersOfARevealedQuestionAreKeptWhenTheNextOneOpensBeforeTheyAreTaken() {
        var session = twoQuestionsForTwo(false);
        session.ask(0, quizQuestionRepoQuestion(trueFalse), clock.instant());
        session.answer(maier.id(), trueFalse, "{}", 1, clock.instant());
        session.reveal(null);
        session.ask(1, quizQuestionRepoQuestion(multipleChoice), clock.instant());

        var revealed = session.takeRevealedAnswers();

        assertEquals(trueFalse, revealed.questionId());
        assertEquals(1.0, revealed.answers().get(maier.id()).share());
        assertNull(session.takeRevealedAnswers());
    }

    private static dev.chojo.ember.feature.quiz.entity.QuizQuestion quizQuestionRepoQuestion(int id) {
        return quizCatalogRepo.findQuestions(catalog.id()).stream()
                .filter(question -> question.id() == id)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void aTrainingMemoryThatCannotBeWrittenCostsTheQuizNothing() {
        reset(training);
        var session = twoQuestionsForTwo(false);
        doThrow(new IllegalStateException("database gone"))
                .when(training)
                .takeLiveAnswer(eq(maier.id()), anyInt(), anyDouble());
        live.goOn(station.id(), session.id());
        live.answer(session, as(maier), trueFalse, "{\"value\":true}");

        live.answer(session, as(mueller), trueFalse, "{\"value\":true}");

        assertEquals(LiveQuizSession.LiveQuizPhase.REVEAL, session.snapshot().phase());
        verify(training).takeLiveAnswer(mueller.id(), trueFalse, 1.0);
        reset(training);
    }

    @Test
    void anAnswerIsTakenOnlyOnceAndOnlyForTheOpenQuestion() {
        var session = twoQuestionsForTwo(false);
        refused(QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN, () -> live.answer(session, as(maier), trueFalse, "{}"));
        live.goOn(station.id(), session.id());

        live.answer(session, as(maier), trueFalse, "{\"value\":true}");

        refused(QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN, () -> live.answer(session, as(maier), trueFalse, "{}"));
        refused(QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN, () -> live.answer(session, as(mueller), multipleChoice, "{}"));
        assertTrue(views.phone(session, maier.id()).answered());
        assertEquals(1, views.host(session).answered());
    }

    @Test
    void theTimerClosesOnlyTheRoundItWasSetFor() {
        var session = twoQuestionsForTwo(false);
        var timers = ArgumentCaptor.forClass(Runnable.class);
        live.goOn(station.id(), session.id());
        live.reveal(station.id(), session.id());
        live.goOn(station.id(), session.id());
        verify(scheduler, atLeast(2)).later(eq("live-quiz-close"), eq(Duration.ofSeconds(20)), timers.capture());
        var all = timers.getAllValues();

        all.get(all.size() - 2).run();
        assertEquals(LiveQuizSession.LiveQuizPhase.QUESTION, session.snapshot().phase());
        all.getLast().run();

        assertEquals(LiveQuizSession.LiveQuizPhase.REVEAL, session.snapshot().phase());
        assertEquals(1, session.snapshot().index());
    }

    @Test
    void aPhoneSeesTheOpenQuestionWithoutItsSolution() {
        var session = twoQuestionsForTwo(false);
        live.goOn(station.id(), session.id());
        live.reveal(station.id(), session.id());
        live.goOn(station.id(), session.id());

        var phone = views.phone(session, maier.id());

        assertEquals(multipleChoice, phone.question().id());
        assertTrue(phone.order().indices().containsAll(List.of(0, 1)));
        assertNull(phone.result());
        assertTrue(views.host(session).question().config() instanceof QuestionConfig.MultipleChoice);
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-09T18:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }
}
