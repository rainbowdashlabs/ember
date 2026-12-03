/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Staged pictures are the uploading station's alone, wait a day at most, and go once let go of.
 */
class QuizImportStagingTest {
    private static final byte[] PICTURE = {1, 2, 3};

    @TempDir
    Path root;

    @Test
    void aStagingIsReadOnlyByItsStationAndUnderTheNamesItHolds() {
        var staging = new QuizImportStaging(root, Clock.systemUTC());
        var id = staging.stage(1, Map.of("pictures/a.png", PICTURE));

        assertArrayEquals(PICTURE, staging.read(id, 1, "pictures/a.png").orElseThrow());
        assertTrue(staging.read(id, 2, "pictures/a.png").isEmpty());
        assertTrue(staging.read(id, 1, "../../etc/passwd").isEmpty());
        assertTrue(staging.isKeptFor(id, 1));
        assertFalse(staging.isKeptFor(id, 2));

        staging.drop(id);

        assertTrue(staging.read(id, 1, "pictures/a.png").isEmpty());
    }

    @Test
    void aStagingNotConfirmedWithinADayIsRemoved() {
        var start = Instant.parse("2026-01-01T00:00:00Z");
        var clock = new MovableClock(start);
        var staging = new QuizImportStaging(root, clock);
        var id = staging.stage(1, Map.of("pictures/a.png", PICTURE));

        clock.now = start.plus(QuizImportStaging.KEEP_FOR).plusSeconds(1);
        staging.removeExpired();

        assertFalse(staging.isKeptFor(id, 1));
        assertEquals(1, staging.scheduledTasks().size());
    }

    private static final class MovableClock extends Clock {
        private Instant now;

        private MovableClock(Instant now) {
            this.now = now;
        }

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
    }
}
