/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.util.LeakyBucket;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Limits how often a live quiz is reached without a login. A whole group usually shares one network, so opening a
 * code and picking a name are counted per network address and allow a class at once, while guessing codes stays
 * far too slow to find a running session. Everything a phone does after joining is counted per participant.
 */
@Singleton
public class LiveQuizRateLimiter {
    public static final int OPEN_CAPACITY = 120;
    public static final Duration OPEN_REFILL = Duration.ofSeconds(2);
    public static final int PARTICIPANT_CAPACITY = 120;
    public static final Duration PARTICIPANT_REFILL = Duration.ofMillis(500);
    private static final int DEV_CAPACITY = 1_000_000;
    private static final Duration PRUNE_AFTER = Duration.ofHours(2);

    private final LeakyBucket opens;
    private final LeakyBucket participants;

    @Inject
    public LiveQuizRateLimiter(Demo demoConfig) {
        this(Clock.systemUTC(), demoConfig.dev());
    }

    public LiveQuizRateLimiter(Clock clock, boolean unlimited) {
        this.opens = new LeakyBucket(unlimited ? DEV_CAPACITY : OPEN_CAPACITY, OPEN_REFILL, PRUNE_AFTER, clock);
        this.participants = new LeakyBucket(
                unlimited ? DEV_CAPACITY : PARTICIPANT_CAPACITY, PARTICIPANT_REFILL, PRUNE_AFTER, clock);
    }

    /**
     * Counts opening a code or picking a name from one network address.
     *
     * @return empty when it is allowed, or the seconds until the next refill
     */
    public Optional<Long> tryOpen(byte[] addressHash) {
        return opens.tryAcquire(HexFormat.of().formatHex(addressHash));
    }

    /**
     * Counts a request of a joined phone, once its participant is known.
     *
     * @param participantKey the session and the member the phone takes part as
     * @return empty when it is allowed, or the seconds until the next refill
     */
    public Optional<Long> tryParticipant(String participantKey) {
        return participants.tryAcquire(participantKey);
    }
}
