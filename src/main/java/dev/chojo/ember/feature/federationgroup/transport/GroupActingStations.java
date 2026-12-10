/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The stations of this instance that are in the middle of a call of their own about a federation group: leaving,
 * joining with an invite, managing, marking members or announcing a move.
 *
 * <p>The host answers such a call with a roster, and it may also push the same change to this instance before
 * that answer arrives. Whichever roster comes first, the station that acted gets no notification of what it did
 * itself. A station counts as acting from before its call goes out until the answer is taken; an entry left
 * behind by a call that never returned counts for {@link #EXPIRY} at most.
 */
@Singleton
public class GroupActingStations {
    /** How long a station counts as acting at most, should its call never come back. */
    static final Duration EXPIRY = Duration.ofMinutes(2);

    private final Map<Key, Instant> acting = new ConcurrentHashMap<>();
    private final Clock clock;

    public GroupActingStations() {
        this(Clock.systemUTC());
    }

    /**
     * Builds the registry on the given clock, so a test can let an entry run out.
     *
     * @param clock the clock entries expire by
     */
    GroupActingStations(Clock clock) {
        this.clock = clock;
    }

    private record Key(UUID groupUid, UUID stationUid) {}

    /**
     * Runs a station's own call about a group, with the taking of its answer, while the station counts as acting.
     *
     * @param groupUid   the group
     * @param stationUid the station
     * @param call       the call and the taking of its answer
     * @param <T>        what the call answers
     * @return what the call answered
     */
    public <T> T during(UUID groupUid, UUID stationUid, Supplier<T> call) {
        var key = new Key(groupUid, stationUid);
        var until = clock.instant().plus(EXPIRY);
        acting.put(key, until);
        try {
            return call.get();
        } finally {
            acting.remove(key, until);
        }
    }

    /**
     * Whether a station is in the middle of a call of its own about a group.
     *
     * @param groupUid   the group
     * @param stationUid the station
     * @return true while its call runs, and no longer than {@link #EXPIRY}
     */
    public boolean acting(UUID groupUid, UUID stationUid) {
        var key = new Key(groupUid, stationUid);
        var until = acting.get(key);
        if (until == null) return false;
        if (until.isAfter(clock.instant())) return true;
        acting.remove(key, until);
        return false;
    }
}
