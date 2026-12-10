/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionView;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;

/**
 * What a live quiz shows at one moment, for the projector and for each phone.
 *
 * <p>The projector holds the question in full, because its host may read the catalog anyway; it decides itself what
 * to show while a question is open. A phone only ever receives the question without its solution, and of the
 * results only its own share, points and place. Both receive the order the answers are shown in, drawn from the
 * session's seed, so the tiles on the projector and on the phones match.
 */
@Singleton
public class LiveQuizViews {
    private final QuizQuestionSanitizer sanitizer;
    private final Clock clock;

    @Inject
    public LiveQuizViews(QuizQuestionSanitizer sanitizer) {
        this(sanitizer, Clock.systemUTC());
    }

    public LiveQuizViews(QuizQuestionSanitizer sanitizer, Clock clock) {
        this.sanitizer = sanitizer;
        this.clock = clock;
    }

    /**
     * How long the open question stays open from now, so a page counts down from what it received rather than from
     * its own clock, which may run ahead or behind; null unless a question is open.
     */
    private @Nullable Long remainingOf(LiveQuizSession.LiveQuizSnapshot now) {
        var deadline = now.deadline();
        if (deadline == null) return null;
        return Math.max(0, Duration.between(clock.instant(), deadline).toMillis());
    }

    /** The session as the projector shows it. */
    public LiveQuizHostState host(LiveQuizSession session) {
        var now = session.snapshot();
        var question = now.question();
        var revealed = now.phase() == LiveQuizSession.LiveQuizPhase.REVEAL
                || now.phase() == LiveQuizSession.LiveQuizPhase.FINISHED;
        return new LiveQuizHostState(
                now.version(),
                now.phase(),
                now.index(),
                now.count(),
                session.secondsPerQuestion(),
                question,
                orderOf(session, now),
                now.deadline(),
                remainingOf(now),
                now.answers().size(),
                now.participants(),
                revealed && question != null ? reveal(question, now) : null,
                revealed ? now.ranking() : List.of());
    }

    /** The session as one participant's phone shows it. */
    public LiveQuizPhoneState phone(LiveQuizSession session, int memberId) {
        var now = session.snapshot();
        var question = now.question();
        var own = now.answers().get(memberId);
        var revealed = now.phase() == LiveQuizSession.LiveQuizPhase.REVEAL
                || now.phase() == LiveQuizSession.LiveQuizPhase.FINISHED;
        return new LiveQuizPhoneState(
                now.version(),
                now.phase(),
                now.index(),
                now.count(),
                session.secondsPerQuestion(),
                question == null ? null : sanitizer.sanitize(question),
                orderOf(session, now),
                now.deadline(),
                remainingOf(now),
                own != null,
                revealed ? resultOf(memberId, own, now) : null);
    }

    private QuizAttemptOrder.@Nullable QuestionOrder orderOf(
            LiveQuizSession session, LiveQuizSession.LiveQuizSnapshot now) {
        var question = now.question();
        return question == null ? null : QuizAttemptOrder.orderOf(session.seed(), now.index() + 1, question);
    }

    private LiveQuizResult resultOf(
            int memberId, LiveQuizSession.@Nullable LiveQuizAnswer own, LiveQuizSession.LiveQuizSnapshot now) {
        var standing = now.ranking().stream()
                .filter(entry -> entry.memberId() == memberId)
                .findFirst();
        return new LiveQuizResult(
                own == null ? null : own.share(),
                own == null ? 0 : own.points(),
                standing.map(LiveQuizSession.LiveQuizStanding::total).orElse(0),
                standing.map(LiveQuizSession.LiveQuizStanding::place)
                        .orElse(now.ranking().size()),
                now.ranking().size());
    }

    private LiveQuizReveal reveal(QuizQuestion question, LiveQuizSession.LiveQuizSnapshot now) {
        var answers = now.answers().values();
        int right = 0;
        int partly = 0;
        for (var answer : answers) {
            if (answer.share() >= 1) right++;
            else if (answer.share() > 0) partly++;
        }
        return new LiveQuizReveal(
                choices(question, answers),
                right,
                partly,
                answers.size() - right - partly,
                now.participants().size() - answers.size());
    }

    /**
     * How many picked each answer of a multiple choice question, by its place in the question, or true and false
     * for a true or false question. Other types have no answers to count and give an empty list.
     */
    static List<Integer> choices(QuizQuestion question, Collection<LiveQuizSession.LiveQuizAnswer> answers) {
        var type = question.quizQuestionType();
        if (type == QuizQuestionType.TRUE_FALSE) {
            int yes = 0;
            int no = 0;
            for (var answer : answers) {
                var value = read(answer).get("value");
                if (value == null) continue;
                if (value.asBoolean()) yes++;
                else no++;
            }
            return List.of(yes, no);
        }
        if (type != QuizQuestionType.MULTIPLE_CHOICE) return List.of();
        var options = question.configNode().get("options");
        int size = options == null ? 0 : options.size();
        var counts = new ArrayList<Integer>();
        for (int i = 0; i < size; i++) counts.add(0);
        for (var answer : answers) {
            var selected = read(answer).get("selected");
            if (selected == null || !selected.isArray()) continue;
            var picked = new HashSet<Integer>();
            for (var pick : selected) picked.add(pick.asInt());
            for (int place : picked) {
                if (place >= 0 && place < size) counts.set(place, counts.get(place) + 1);
            }
        }
        return counts;
    }

    private static JsonNode read(LiveQuizSession.LiveQuizAnswer answer) {
        try {
            return Json.MAPPER.readTree(answer.answerJson());
        } catch (RuntimeException e) {
            return Json.MAPPER.createObjectNode();
        }
    }

    /**
     * The session as the projector shows it.
     *
     * @param version            rises with every change of the session, so a page keeps the newest state it saw
     * @param phase              where it stands
     * @param index              the position of the current question, -1 in the lobby
     * @param count              how many questions it asks
     * @param secondsPerQuestion how long each question stays open
     * @param question           the current question in full, null in the lobby
     * @param order              the order its answers are shown in, null in the lobby
     * @param deadline           when the open question closes, null unless one is open
     * @param remainingMillis    how long the open question stays open from the moment this state was built
     * @param answered           how many answered the current question
     * @param participants       everybody who joined, in the order they did
     * @param reveal             how the current question was answered, once it is revealed
     * @param ranking            everybody by points, once a question is revealed
     */
    public record LiveQuizHostState(
            long version,
            LiveQuizSession.LiveQuizPhase phase,
            int index,
            int count,
            int secondsPerQuestion,
            @Nullable QuizQuestion question,
            QuizAttemptOrder.@Nullable QuestionOrder order,
            @Nullable Instant deadline,
            @Nullable Long remainingMillis,
            int answered,
            List<LiveQuizSession.LiveQuizParticipant> participants,
            @Nullable LiveQuizReveal reveal,
            List<LiveQuizSession.LiveQuizStanding> ranking) {}

    /**
     * How a revealed question was answered.
     *
     * @param choices how many picked each answer of a multiple choice question in its own order, or true and false
     *                for a true or false question; empty for other types
     * @param right   how many were right
     * @param partly  how many were partly right
     * @param wrong   how many were wrong
     * @param silent  how many did not answer
     */
    public record LiveQuizReveal(List<Integer> choices, int right, int partly, int wrong, int silent) {}

    /**
     * The session as one phone shows it.
     *
     * @param version  rises with every change of the session, so a page keeps the newest state it saw
     * @param phase    where it stands
     * @param index    the position of the current question, -1 in the lobby
     * @param count    how many questions it asks
     * @param secondsPerQuestion how long each question stays open
     * @param question the current question without its solution, null in the lobby
     * @param order    the order its answers are shown in, null in the lobby
     * @param deadline when the open question closes, null unless one is open
     * @param remainingMillis how long the open question stays open from the moment this state was built
     * @param answered whether this phone answered the current question
     * @param result   this participant's result, once the question is revealed
     */
    public record LiveQuizPhoneState(
            long version,
            LiveQuizSession.LiveQuizPhase phase,
            int index,
            int count,
            int secondsPerQuestion,
            @Nullable QuizQuestionView question,
            QuizAttemptOrder.@Nullable QuestionOrder order,
            @Nullable Instant deadline,
            @Nullable Long remainingMillis,
            boolean answered,
            @Nullable LiveQuizResult result) {}

    /**
     * One participant's result.
     *
     * @param share  the part of their answer that was right, null where they did not answer
     * @param gained the points the revealed question gave them
     * @param total  their points so far
     * @param place  their place in the ranking
     * @param of     how many take part
     */
    public record LiveQuizResult(@Nullable Double share, int gained, int total, int place, int of) {}
}
