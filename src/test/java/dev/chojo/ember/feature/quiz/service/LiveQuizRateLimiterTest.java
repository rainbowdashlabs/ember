/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.conf.file.elements.Demo;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A class on one network joins at once, while a network or a phone going on beyond that is held back. */
class LiveQuizRateLimiterTest {
    private static final Clock FIXED = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);

    @Test
    void aNetworkOpensAsOftenAsAClassNeedsAndThenWaits() {
        var limiter = new LiveQuizRateLimiter(FIXED, false);
        var address = new byte[] {1, 2, 3};

        for (int i = 0; i < LiveQuizRateLimiter.OPEN_CAPACITY; i++) {
            assertTrue(limiter.tryOpen(address).isEmpty());
        }

        assertTrue(limiter.tryOpen(address).isPresent());
        assertTrue(limiter.tryOpen(new byte[] {4}).isEmpty());
    }

    @Test
    void aParticipantIsCountedOnItsOwn() {
        var limiter = new LiveQuizRateLimiter(FIXED, false);

        for (int i = 0; i < LiveQuizRateLimiter.PARTICIPANT_CAPACITY; i++) {
            assertTrue(limiter.tryParticipant("a").isEmpty());
        }

        assertTrue(limiter.tryParticipant("a").isPresent());
        assertTrue(limiter.tryParticipant("b").isEmpty());
    }

    @Test
    void aDevelopmentInstanceIsNotHeldBack() {
        var demo = mock(Demo.class);
        when(demo.dev()).thenReturn(true);
        var limiter = new LiveQuizRateLimiter(demo);

        for (int i = 0; i <= LiveQuizRateLimiter.OPEN_CAPACITY; i++) {
            assertTrue(limiter.tryOpen(new byte[] {1}).isEmpty());
        }
    }
}
