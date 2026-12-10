/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.conf.file.elements.Demo;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicRentalRateLimiterTest {

    private static final String ADDRESS = "198.51.100.7";
    private static final String OTHER_ADDRESS = "203.0.113.9";
    private static final int STATION = 4;

    private static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-10T12:00:00Z");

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

        void advance(Duration duration) {
            now = now.plus(duration);
        }
    }

    private static void admitsExactly(int capacity, Supplier<Optional<Long>> call) {
        for (int i = 0; i < capacity; i++) {
            assertFalse(call.get().isPresent(), "call " + i);
        }
        var retry = call.get();
        assertTrue(retry.isPresent(), "the call after the capacity is refused");
        assertTrue(retry.get() > 0);
    }

    @Test
    void oneAddressSendsRequestsUpToItsCapacity() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);

        admitsExactly(PublicRentalRateLimiter.REQUESTS_PER_ADDRESS, () -> limiter.tryRequest(ADDRESS, STATION));
    }

    @Test
    void anotherAddressStartsWithAFullBucket() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);
        admitsExactly(PublicRentalRateLimiter.REQUESTS_PER_ADDRESS, () -> limiter.tryRequest(ADDRESS, STATION));

        assertFalse(limiter.tryRequest(OTHER_ADDRESS, STATION).isPresent());
    }

    /**
     * A catalog worked from many addresses at once is invisible to the bucket per address; the bucket
     * per station is what keeps it from draining the instance's mail budget.
     */
    @Test
    void oneStationTakesRequestsUpToItsCapacityAcrossAddresses() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);
        int[] sender = {0};

        admitsExactly(
                PublicRentalRateLimiter.REQUESTS_PER_STATION,
                () -> limiter.tryRequest("198.51.100." + sender[0]++, STATION));
        assertFalse(limiter.tryRequest(ADDRESS, STATION + 1).isPresent(), "another station is not held back");
    }

    @Test
    void aRefusedAddressIsAdmittedAgainOnceTheBucketRefills() {
        var clock = new MutableClock();
        var limiter = new PublicRentalRateLimiter(clock, false);
        admitsExactly(PublicRentalRateLimiter.REQUESTS_PER_ADDRESS, () -> limiter.tryRequest(ADDRESS, STATION));

        clock.advance(Duration.ofHours(1).dividedBy(PublicRentalRateLimiter.REQUESTS_PER_ADDRESS));

        assertFalse(limiter.tryRequest(ADDRESS, STATION).isPresent());
        assertTrue(limiter.tryRequest(ADDRESS, STATION).isPresent());
    }

    @Test
    void confirmationsAreCountedPerAddress() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);

        admitsExactly(PublicRentalRateLimiter.CONFIRMATIONS_PER_ADDRESS, () -> limiter.tryConfirm(ADDRESS));
        assertFalse(limiter.tryConfirm(OTHER_ADDRESS).isPresent());
    }

    @Test
    void availabilityReadsAreCountedPerAddress() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);

        admitsExactly(PublicRentalRateLimiter.AVAILABILITY_READS_PER_ADDRESS, () -> limiter.tryAvailability(ADDRESS));
        assertFalse(limiter.tryAvailability(OTHER_ADDRESS).isPresent());
    }

    @Test
    void manageCallsAreCountedPerAddress() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);

        admitsExactly(PublicRentalRateLimiter.MANAGE_CALLS_PER_ADDRESS, () -> limiter.tryManage(ADDRESS));
        assertFalse(limiter.tryManage(OTHER_ADDRESS).isPresent());
    }

    /**
     * Reading the calendar again and again never costs a guest the request they then want to send, and
     * neither does reloading a manage page.
     */
    @Test
    void readsNeverSpendTheRequestAllowance() {
        var limiter = new PublicRentalRateLimiter(new MutableClock(), false);
        for (int i = 0; i < PublicRentalRateLimiter.AVAILABILITY_READS_PER_ADDRESS; i++) {
            limiter.tryAvailability(ADDRESS);
        }
        for (int i = 0; i < PublicRentalRateLimiter.MANAGE_CALLS_PER_ADDRESS; i++) {
            limiter.tryManage(ADDRESS);
        }

        assertFalse(limiter.tryRequest(ADDRESS, STATION).isPresent());
        assertFalse(limiter.tryConfirm(ADDRESS).isPresent());
    }

    @Test
    void aDevelopmentInstanceIsNotHeldToTheLimits() {
        Demo demo = mock(Demo.class);
        when(demo.dev()).thenReturn(true);
        var limiter = new PublicRentalRateLimiter(demo);

        for (int i = 0; i <= PublicRentalRateLimiter.AVAILABILITY_READS_PER_ADDRESS; i++) {
            assertFalse(limiter.tryRequest(ADDRESS, STATION).isPresent(), "request " + i);
            assertFalse(limiter.tryAvailability(ADDRESS).isPresent(), "read " + i);
        }
    }

    @Test
    void aProductionInstanceIsHeldToTheLimits() {
        Demo demo = mock(Demo.class);
        when(demo.dev()).thenReturn(false);
        var limiter = new PublicRentalRateLimiter(demo);

        admitsExactly(PublicRentalRateLimiter.REQUESTS_PER_ADDRESS, () -> limiter.tryRequest(ADDRESS, STATION));
    }
}
