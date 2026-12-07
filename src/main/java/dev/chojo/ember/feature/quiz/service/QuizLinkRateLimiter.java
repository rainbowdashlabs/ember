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
 * Limits how often a test link is used without a login. A whole group often shares one network, so picking a
 * name is counted per test and network address and allows a class at once; everything a phone does with its
 * attempt afterwards is counted per attempt and allows answering at writing speed.
 */
@Singleton
public class QuizLinkRateLimiter {
    public static final int PICK_CAPACITY = 60;
    public static final Duration PICK_REFILL = Duration.ofSeconds(10);
    public static final int ATTEMPT_CAPACITY = 240;
    public static final Duration ATTEMPT_REFILL = Duration.ofMillis(500);
    private static final int DEV_CAPACITY = 1_000_000;
    private static final Duration PRUNE_AFTER = Duration.ofHours(2);

    private final LeakyBucket picks;
    private final LeakyBucket attempts;

    @Inject
    public QuizLinkRateLimiter(Demo demoConfig) {
        this(Clock.systemUTC(), demoConfig.dev());
    }

    public QuizLinkRateLimiter(Clock clock, boolean unlimited) {
        this.picks = new LeakyBucket(unlimited ? DEV_CAPACITY : PICK_CAPACITY, PICK_REFILL, PRUNE_AFTER, clock);
        this.attempts =
                new LeakyBucket(unlimited ? DEV_CAPACITY : ATTEMPT_CAPACITY, ATTEMPT_REFILL, PRUNE_AFTER, clock);
    }

    /**
     * @return empty when picking a name is allowed, or the seconds until the next refill
     */
    public Optional<Long> tryPick(int testId, byte[] addressHash) {
        return picks.tryAcquire(testId + ":" + HexFormat.of().formatHex(addressHash));
    }

    /**
     * @return empty when the phone may go on with its attempt, or the seconds until the next refill
     */
    public Optional<Long> tryAttempt(int attemptId) {
        return attempts.tryAcquire(String.valueOf(attemptId));
    }
}
