/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import java.time.Instant;
import java.util.ArrayList;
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
 */
public final class LiveQuizSession {
    private final UUID id;
    private final String code;
    private final int stationId;
    private final int catalogId;
    private final String title;
    private final List<Integer> questionIds;
    private final int secondsPerQuestion;
    private final boolean speedCounts;
    private final Map<String, Participant> participantsByToken = new LinkedHashMap<>();
    private final Map<Integer, String> tokenByMember = new HashMap<>();
    private Instant touchedAt;

    LiveQuizSession(UUID id, String code, Setup setup, Instant now) {
        this.id = id;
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
        participantsByToken.put(tokenHash, new Participant(memberId, name));
        return true;
    }

    /** The participant whose phone holds the token with this hash. */
    synchronized Optional<Participant> participant(String tokenHash) {
        return Optional.ofNullable(participantsByToken.get(tokenHash));
    }

    /** Whether a phone joined with this member already. */
    synchronized boolean hasJoined(int memberId) {
        return tokenByMember.containsKey(memberId);
    }

    /** Everybody who joined, in the order they did. */
    public synchronized List<Participant> participants() {
        return new ArrayList<>(participantsByToken.values());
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
    public record Participant(int memberId, String name) {}
}
