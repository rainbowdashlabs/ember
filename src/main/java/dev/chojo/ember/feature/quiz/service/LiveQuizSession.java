/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * One live quiz while it runs: the questions a trainer chose, the code phones join with and who joined. It lives in
 * the memory of the instance that started it and is gone once it ends or nobody touched it for long enough.
 *
 * <p>A participant is known by the hash of the token their phone keeps, never by the token itself. Every member
 * joins once; a second phone picking the same name is refused.
 *
 * <p>The quiz runs through its {@link LiveQuizPhase phases}: the lobby, then per question the question while it is open and
 * its reveal, and at the end the finish. Each question asked opens a round; the timer that closes it names the round,
 * so a timer that fires after the host revealed by hand, or after the next question opened, changes nothing.
 *
 * <p>Points: the share of an answer that is right times {@value #FULL_POINTS}, and where speed counts a bonus of up
 * to half of that, falling evenly from the moment the question opened to the moment it closes. A question's points
 * reach the totals when it is revealed.
 */
public final class LiveQuizSession {
    static final int FULL_POINTS = 1000;
    private static final double SPEED_SHARE = 0.5;

    private final UUID id;
    private final String code;
    private final int stationId;
    private final int catalogId;
    private final String title;
    private final List<Integer> questionIds;
    private final int secondsPerQuestion;
    private final boolean speedCounts;
    private final Map<String, LiveQuizParticipant> participantsByToken = new LinkedHashMap<>();
    private final Map<Integer, String> tokenByMember = new HashMap<>();
    private final Map<Integer, LiveQuizAnswer> answers = new HashMap<>();
    private final Map<Integer, Integer> totals = new HashMap<>();
    private Instant touchedAt;
    private LiveQuizPhase phase = LiveQuizPhase.LOBBY;
    private int index = -1;
    private int round;
    private long version;
    private @Nullable RevealedAnswers unrecorded;
    private @Nullable Instant openedAt;
    private @Nullable QuizQuestion question;

    private final long seed;

    LiveQuizSession(UUID id, String code, Setup setup, long seed, Instant now) {
        this.id = id;
        this.seed = seed;
        this.code = code;
        this.stationId = setup.stationId();
        this.catalogId = setup.catalogId();
        this.title = setup.title();
        this.questionIds = List.copyOf(setup.questionIds());
        this.secondsPerQuestion = setup.secondsPerQuestion();
        this.speedCounts = setup.speedCounts();
        this.touchedAt = now;
    }

    public UUID id() {
        return id;
    }

    /** The seed the answers of every question are shuffled with, the same for the projector and every phone. */
    public long seed() {
        return seed;
    }

    public String code() {
        return code;
    }

    public int stationId() {
        return stationId;
    }

    public int catalogId() {
        return catalogId;
    }

    public String title() {
        return title;
    }

    public List<Integer> questionIds() {
        return questionIds;
    }

    public int secondsPerQuestion() {
        return secondsPerQuestion;
    }

    public boolean speedCounts() {
        return speedCounts;
    }

    /** Records that the session was used, which keeps it from being dropped as idle. */
    synchronized void touch(Instant now) {
        touchedAt = now;
    }

    /** Whether nobody used the session since the moment given. */
    synchronized boolean idleSince(Instant moment) {
        return touchedAt.isBefore(moment);
    }

    /**
     * Lets a member in under the hash of the token their phone keeps.
     *
     * @return false when another phone joined with that member already
     */
    public synchronized boolean join(int memberId, String name, String tokenHash) {
        if (tokenByMember.containsKey(memberId)) return false;
        tokenByMember.put(memberId, tokenHash);
        participantsByToken.put(tokenHash, new LiveQuizParticipant(memberId, name));
        version++;
        return true;
    }

    /** The participant whose phone holds the token with this hash. */
    synchronized Optional<LiveQuizParticipant> participant(String tokenHash) {
        return Optional.ofNullable(participantsByToken.get(tokenHash));
    }

    /** Whether a phone joined with this member already. */
    synchronized boolean hasJoined(int memberId) {
        return tokenByMember.containsKey(memberId);
    }

    /** Everybody who joined, in the order they did. */
    public synchronized List<LiveQuizParticipant> participants() {
        return new ArrayList<>(participantsByToken.values());
    }

    /** Whether the host can go on: from the lobby to the first question, or from a reveal to the next one. */
    synchronized boolean canGoOn() {
        return phase == LiveQuizPhase.LOBBY || phase == LiveQuizPhase.REVEAL;
    }

    /** The position of the question after the current one, which is the count of questions once all are asked. */
    synchronized int nextIndex() {
        return index + 1;
    }

    /**
     * Opens the question at the position given, for everybody at once.
     *
     * @return the round the question opens, which the timer closing it names
     */
    synchronized int ask(int position, QuizQuestion asked, Instant now) {
        phase = LiveQuizPhase.QUESTION;
        index = position;
        question = asked;
        openedAt = now;
        answers.clear();
        version++;
        return ++round;
    }

    /**
     * Takes a participant's answer to the open question, scored by the grader's share of it. The answer of the last
     * participant to answer closes the question at once, under the same lock, so it only ever closes its own round.
     *
     * @return false where no question is open, it is another question, or the member answered it already
     */
    synchronized boolean answer(int memberId, int questionId, String answerJson, double share, Instant now) {
        if (phase != LiveQuizPhase.QUESTION || question == null || question.id() != questionId) return false;
        if (answers.containsKey(memberId)) return false;
        var clamped = Math.max(0, Math.min(1, share));
        answers.put(memberId, new LiveQuizAnswer(answerJson, clamped, pointsFor(clamped, now)));
        version++;
        if (answers.size() >= participantsByToken.size()) reveal(round);
        return true;
    }

    private int pointsFor(double share, Instant now) {
        var points = share * FULL_POINTS;
        if (speedCounts) {
            var elapsed = Duration.between(openedAt, now).toMillis();
            var left = Math.max(0, 1 - (double) elapsed / (secondsPerQuestion * 1000L));
            points += share * FULL_POINTS * SPEED_SHARE * left;
        }
        return (int) Math.round(points);
    }

    /**
     * Closes the open question and adds its points to the totals.
     *
     * @param closing the round to close, or null for whichever is open
     * @return false where no question is open or another round is open than the one named
     */
    synchronized boolean reveal(@Nullable Integer closing) {
        if (phase != LiveQuizPhase.QUESTION || (closing != null && closing != round)) return false;
        phase = LiveQuizPhase.REVEAL;
        answers.forEach((memberId, answer) -> totals.merge(memberId, answer.points(), Integer::sum));
        if (question != null) unrecorded = new RevealedAnswers(question.id(), Map.copyOf(answers));
        version++;
        return true;
    }

    /**
     * The answers of the question last revealed, once. They are kept as they stood at the reveal, so the next
     * question opening before they are taken does not lose them; the first call hands them over, every later one
     * nothing until the next reveal.
     *
     * @return the question and its answers by member, or null while no revealed question waits to be recorded
     */
    synchronized @Nullable RevealedAnswers takeRevealedAnswers() {
        var taken = unrecorded;
        unrecorded = null;
        return taken;
    }

    /** Ends the quiz after its last question, which shows the final ranking. */
    synchronized void finish() {
        phase = LiveQuizPhase.FINISHED;
        version++;
    }

    /** Everything the views show of the session at this moment, read under one lock. */
    public synchronized LiveQuizSnapshot snapshot() {
        var deadline = openedAt == null ? null : openedAt.plusSeconds(secondsPerQuestion);
        return new LiveQuizSnapshot(
                version,
                phase,
                index,
                questionIds.size(),
                question,
                phase == LiveQuizPhase.QUESTION ? deadline : null,
                participants(),
                Map.copyOf(answers),
                ranking());
    }

    private List<LiveQuizStanding> ranking() {
        var ordered = participantsByToken.values().stream()
                .map(participant -> new LiveQuizStanding(
                        participant.memberId(),
                        participant.name(),
                        totals.getOrDefault(participant.memberId(), 0),
                        phase == LiveQuizPhase.REVEAL || phase == LiveQuizPhase.FINISHED
                                ? Optional.ofNullable(answers.get(participant.memberId()))
                                        .map(LiveQuizAnswer::points)
                                        .orElse(0)
                                : 0,
                        0))
                .sorted(Comparator.comparingInt(LiveQuizStanding::total)
                        .reversed()
                        .thenComparing(LiveQuizStanding::name))
                .toList();
        var ranked = new ArrayList<LiveQuizStanding>();
        for (int i = 0; i < ordered.size(); i++) {
            var standing = ordered.get(i);
            var place = i > 0 && ordered.get(i - 1).total() == standing.total()
                    ? ranked.get(i - 1).place()
                    : i + 1;
            ranked.add(new LiveQuizStanding(
                    standing.memberId(), standing.name(), standing.total(), standing.gained(), place));
        }
        return ranked;
    }

    /**
     * What a live quiz is started with.
     *
     * @param stationId          the station hosting it
     * @param catalogId          the catalog its questions come from
     * @param title              the catalog's name, shown on the projector and the phones
     * @param questionIds        the questions in the order they are asked
     * @param secondsPerQuestion how long each question stays open
     * @param speedCounts        whether answering fast earns more
     */
    public record Setup(
            int stationId,
            int catalogId,
            String title,
            List<Integer> questionIds,
            int secondsPerQuestion,
            boolean speedCounts) {}

    /**
     * A member taking part.
     *
     * @param memberId the member
     * @param name     their name as the join page shows it
     */
    public record LiveQuizParticipant(int memberId, String name) {}

    /** Where a live quiz stands. */
    public enum LiveQuizPhase {
        /** Waiting for people to join. */
        LOBBY,
        /** A question is open for answers. */
        QUESTION,
        /** The answer of the last question is shown with the points it gave. */
        REVEAL,
        /** Every question was asked; the final ranking is shown. */
        FINISHED
    }

    /**
     * One participant's answer to the open question.
     *
     * @param answerJson what they answered, as the grader reads it
     * @param share      the part of it that is right, from 0 to 1
     * @param points     the points it gives, speed included
     */
    public record LiveQuizAnswer(String answerJson, double share, int points) {}

    /**
     * A participant's place in the ranking.
     *
     * @param memberId the member
     * @param name     their shown name
     * @param total    their points so far
     * @param gained   the points the last revealed question gave them, which the final ranking keeps; zero while
     *                 a question is open or before the first reveal
     * @param place    their place, shared with whoever has as many points
     */
    public record LiveQuizStanding(int memberId, String name, int total, int gained, int place) {}

    /**
     * The session at one moment.
     *
     * @param version      rises with every change, so an older snapshot is distinguished from a newer one
     * @param phase        where it stands
     * @param index        the position of the current question, -1 in the lobby
     * @param count        how many questions it asks
     * @param question     the current question in full, null in the lobby
     * @param deadline     when the open question closes, null unless one is open
     * @param participants everybody who joined, in the order they did
     * @param answers      the answers to the current question by member
     * @param ranking      everybody by points, highest first
     */
    public record LiveQuizSnapshot(
            long version,
            LiveQuizPhase phase,
            int index,
            int count,
            @Nullable QuizQuestion question,
            @Nullable Instant deadline,
            List<LiveQuizParticipant> participants,
            Map<Integer, LiveQuizAnswer> answers,
            List<LiveQuizStanding> ranking) {}

    /**
     * The answers a revealed question was given.
     *
     * @param questionId the question
     * @param answers    its answers by member
     */
    public record RevealedAnswers(int questionId, Map<Integer, LiveQuizAnswer> answers) {}
}
