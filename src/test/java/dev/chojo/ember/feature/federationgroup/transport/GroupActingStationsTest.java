/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.MovableClock;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A station counts as acting for its group only while its own call runs, and no longer than the expiry should the
 * call never come back.
 */
class GroupActingStationsTest {
    private static final UUID GROUP = UUID.randomUUID();
    private static final UUID STATION = UUID.randomUUID();

    @Test
    void aStationActsOnlyWhileItsCallRuns() {
        var acting = new GroupActingStations();

        boolean during = acting.during(GROUP, STATION, () -> acting.acting(GROUP, STATION));

        assertTrue(during);
        assertFalse(acting.acting(GROUP, STATION));
        assertFalse(acting.acting(UUID.randomUUID(), STATION));
    }

    @Test
    void aCallThatFailsStopsCounting() {
        var acting = new GroupActingStations();

        assertThrows(
                IllegalStateException.class,
                () -> acting.during(GROUP, STATION, () -> {
                    throw new IllegalStateException("the host did not answer");
                }));

        assertFalse(acting.acting(GROUP, STATION));
    }

    @Test
    void aCallThatNeverComesBackCountsNoLongerThanTheExpiry() {
        var clock = new MovableClock(Instant.parse("2026-12-09T12:00:00Z"));
        var acting = new GroupActingStations(clock);

        boolean afterExpiry = acting.during(GROUP, STATION, () -> {
            clock.advance(GroupActingStations.EXPIRY.plusSeconds(1));
            return acting.acting(GROUP, STATION);
        });

        assertFalse(afterExpiry);
        assertFalse(acting.acting(GROUP, STATION));
    }
}
