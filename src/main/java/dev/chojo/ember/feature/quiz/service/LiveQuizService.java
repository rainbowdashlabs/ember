/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.RandomTokens;
import dev.chojo.ember.util.Sha256;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Live quizzes for training evenings: a trainer starts one from a catalog and shows it on a projector, members join
 * on their phones with its code and pick their name among the station's members.
 *
 * <p>The host goes on question by question; each question closes when its time is up, when the host reveals it or
 * once everybody answered, and every change reaches the projector and the phones through {@link LiveQuizSignals}.
 *
 * <p>Joining needs no login. The code is what admits a phone, and picking a name hands it a token of its own; only
 * the token's hash is kept. Questions the grader cannot score on its own are left out when a session starts.
 */
@Singleton
public class LiveQuizService {
    static final int MIN_SECONDS = 5;
    static final int MAX_SECONDS = 300;
    private static final int TOKEN_BYTES = 32;
    private static final int MAX_ANSWER_LENGTH = 20_000;
    private static final Logger log = LoggerFactory.getLogger(LiveQuizService.class);

    private final LiveQuizSessions sessions;
    private final QuizQuestionService questions;
    private final StationMemberRepository memberRepository;
    private final PublicMemberNames publicNames;
    private final ModuleAvailability modules;
    private final LiveQuizSignals signals;
    private final QuizAnswerGrader grader;
    private final TaskScheduler scheduler;
    private final QuizTrainingService training;
    private final Clock clock;

    @Inject
    public LiveQuizService(
            LiveQuizSessions sessions,
            QuizQuestionService questions,
            StationMemberRepository memberRepository,
            PublicMemberNames publicNames,
            ModuleAvailability modules,
            LiveQuizSignals signals,
            QuizAnswerGrader grader,
            TaskScheduler scheduler,
            QuizTrainingService training) {
        this(
                sessions,
                questions,
                memberRepository,
                publicNames,
                modules,
                signals,
                grader,
                scheduler,
                training,
                Clock.systemUTC());
    }

    public LiveQuizService(
            LiveQuizSessions sessions,
            QuizQuestionService questions,
            StationMemberRepository memberRepository,
            PublicMemberNames publicNames,
            ModuleAvailability modules,
            LiveQuizSignals signals,
            QuizAnswerGrader grader,
            TaskScheduler scheduler,
            QuizTrainingService training,
            Clock clock) {
        this.sessions = sessions;
        this.questions = questions;
        this.memberRepository = memberRepository;
        this.publicNames = publicNames;
        this.modules = modules;
        this.signals = signals;
        this.grader = grader;
        this.scheduler = scheduler;
        this.training = training;
        this.clock = clock;
    }

    /**
     * Starts a live quiz from a catalog of the station.
     *
     * @param catalog            the catalog, already checked to belong to the station
     * @param categoryId         only the questions of this category, or null for all
     * @param questionIds        only these questions, or null for all; ids outside the catalog are ignored
     * @param secondsPerQuestion how long each question stays open
     * @param speedCounts        whether answering fast earns more
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the time is out of range or no question is left
     */
    public LiveQuizSession start(
            QuizCatalog catalog,
            @Nullable Integer categoryId,
            @Nullable Collection<Integer> questionIds,
            int secondsPerQuestion,
            boolean speedCounts) {
        if (secondsPerQuestion < MIN_SECONDS || secondsPerQuestion > MAX_SECONDS) {
            throw QuizRefusal.QUIZ_LIVE_SECONDS_OUT_OF_RANGE.raise();
        }
        var chosen = questionIds == null ? null : Set.copyOf(questionIds);
        var asked = questions.findQuestions(catalog.id()).stream()
                .filter(question -> categoryId == null || categoryId.equals(question.categoryId()))
                .filter(question -> chosen == null || chosen.contains(question.id()))
                .filter(question -> question.quizQuestionType().gradedOnItsOwn())
                .sorted(Comparator.comparingInt(QuizQuestion::position))
                .map(QuizQuestion::id)
                .toList();
        if (asked.isEmpty()) throw QuizRefusal.QUIZ_LIVE_NO_QUESTIONS.raise();
        var session = sessions.open(new LiveQuizSession.Setup(
                catalog.stationId(), catalog.id(), catalog.name(), asked, secondsPerQuestion, speedCounts));
        log.info("Started live quiz {} from catalog {} with {} questions", session.id(), catalog.id(), asked.size());
        return session;
    }

    /**
     * The running session of a station, as its host reaches it.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when it does not run or belongs to another station
     */
    public LiveQuizSession hosted(int stationId, UUID sessionId) {
        return sessions.byId(sessionId)
                .filter(session -> session.stationId() == stationId)
                .orElseThrow(QuizRefusal.QUIZ_LIVE_NOT_HERE::raise);
    }

    /** Ends a session of the station; phones holding its code are turned away from then on. */
    public void end(int stationId, UUID sessionId) {
        sessions.close(hosted(stationId, sessionId));
        signals.ended(sessionId);
    }

    /**
     * Goes on from the lobby or a reveal: opens the next question for everybody and sets the timer that closes it,
     * or ends with the final ranking after the last one. In any other phase it changes nothing. A question deleted
     * from the catalog since the start is passed over.
     */
    public void goOn(int stationId, UUID sessionId) {
        var session = hosted(stationId, sessionId);
        synchronized (session) {
            if (!session.canGoOn()) return;
            var position = session.nextIndex();
            while (position < session.questionIds().size()) {
                var question = questions.findQuestion(session.questionIds().get(position));
                if (question.isPresent()) {
                    int round = session.ask(position, question.get(), clock.instant());
                    scheduler.later(
                            "live-quiz-close",
                            Duration.ofSeconds(session.secondsPerQuestion()),
                            () -> close(session, round));
                    break;
                }
                position++;
            }
            if (position >= session.questionIds().size()) session.finish();
        }
        signals.publish(session);
    }

    /** Closes the open question before its time is up, as the host asks to. */
    public void reveal(int stationId, UUID sessionId) {
        var session = hosted(stationId, sessionId);
        if (session.reveal(null)) revealed(session);
    }

    /** Closes the round the timer was set for, unless it was closed already or another round is open. */
    void close(LiveQuizSession session, int round) {
        if (session.reveal(round)) revealed(session);
    }

    /**
     * Takes a participant's answer to the open question. The grader scores it at once; once everybody answered, the
     * question closes without waiting for the timer.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the question is not open or was answered already
     */
    public void answer(
            LiveQuizSession session, LiveQuizSession.LiveQuizParticipant participant, int questionId, String answer) {
        var question = session.snapshot().question();
        if (question == null || question.id() != questionId || answer.length() > MAX_ANSWER_LENGTH) {
            throw QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN.raise();
        }
        var share = shareOf(question, answer);
        if (!session.answer(participant.memberId(), questionId, answer, share, clock.instant())) {
            throw QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN.raise();
        }
        revealed(session);
    }

    /**
     * Sends the change to the projector and the phones, and takes the answers of a question it just revealed into
     * the members' training memory, each once. The answers are taken before the change goes out, and a failure for
     * one member is logged and costs neither the quiz nor the other members anything.
     */
    private void revealed(LiveQuizSession session) {
        var revealed = session.takeRevealedAnswers();
        signals.publish(session);
        if (revealed == null) return;
        revealed.answers().forEach((memberId, answer) -> record(session, memberId, revealed.questionId(), answer));
    }

    private void record(LiveQuizSession session, int memberId, int questionId, LiveQuizSession.LiveQuizAnswer answer) {
        try {
            training.takeLiveAnswer(memberId, questionId, answer.share());
        } catch (RuntimeException e) {
            log.warn(
                    "Could not take the answer of member {} to question {} of live quiz {} into the training memory",
                    memberId,
                    questionId,
                    session.id(),
                    e);
        }
    }

    /** The part of an answer that is right, from 0 to 1; an answer the grader cannot score counts nothing. */
    private double shareOf(QuizQuestion question, String answer) {
        double points = grader.autoGrade(question, answer);
        if (points <= 0 || question.points() <= 0) return 0;
        return points / question.points();
    }

    /**
     * The running session phones join with this code, while its station has the quiz switched on.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when no session runs under the code
     */
    public LiveQuizSession joinable(String code) {
        return sessions.byCode(code)
                .filter(session -> !StationModule.QUIZ.isOffIn(modules.disabledAt(session.stationId())))
                .orElseThrow(QuizRefusal.QUIZ_LIVE_NOT_HERE::raise);
    }

    /** The station's current members as the join page lists them, in name order, with whether each has joined. */
    public List<JoinName> names(LiveQuizSession session) {
        return shownNames(session).entrySet().stream()
                .map(entry -> new JoinName(entry.getKey(), entry.getValue(), session.hasJoined(entry.getKey())))
                .toList();
    }

    /**
     * The station's current members by the names the join page shows, which distinguish two members whose short
     * names would read the same.
     */
    private Map<Integer, String> shownNames(LiveQuizSession session) {
        var members = memberRepository.findByStation(session.stationId()).stream()
                .map(StationMember::id)
                .toList();
        return publicNames.of(members);
    }

    /**
     * Lets a phone join under a member's name and hands it the token it takes part with.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the member is no current member of the station or
     *                                                     joined on another phone already
     */
    public String join(LiveQuizSession session, int memberId) {
        if (memberRepository.findCurrentAt(session.stationId(), memberId).isEmpty()) {
            throw QuizRefusal.QUIZ_LIVE_NAME_NOT_HERE.raise();
        }
        var name = shownNames(session).get(memberId);
        var token = RandomTokens.urlSafe(TOKEN_BYTES);
        if (!session.join(memberId, name, Sha256.hex(token))) throw QuizRefusal.QUIZ_LIVE_NAME_TAKEN.raise();
        log.info("Member {} joined live quiz {}", memberId, session.id());
        signals.publish(session);
        return token;
    }

    /**
     * The participant a phone's token belongs to.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the token belongs to nobody in this session
     */
    public LiveQuizSession.LiveQuizParticipant participant(LiveQuizSession session, String token) {
        return session.participant(Sha256.hex(token)).orElseThrow(QuizRefusal.QUIZ_LIVE_PARTICIPANT_NOT_HERE::raise);
    }

    /**
     * A member the join page lists.
     *
     * @param memberId the member
     * @param name     the name as the page shows it
     * @param joined   whether a phone joined with this name already
     */
    public record JoinName(int memberId, String name, boolean joined) {}
}
