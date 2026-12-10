/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.util.LeakyBucket;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

/**
 * Guards the public rental routes, which anybody reaches without an account and some of which make
 * this instance send mail to an address the caller chose.
 *
 * <p>Each kind of call has a bucket of its own, because each is abused in its own way and used in its
 * own rhythm:
 *
 * <ul>
 *   <li>Sending a request mails a link to the address in it. One caller sending over and over is
 *       caught per network address; a station's catalog worked by many callers at once is caught per
 *       station, which keeps one public catalog from draining the instance's mail budget.
 *   <li>Confirming a request from the manage page notifies the station and mails the guest, so it is
 *       held to a few per network address.
 *   <li>Reading the availability creates nothing, but every change of a quantity in the request list
 *       asks again, so it is counted generously and apart from everything else.
 *   <li>Every other call on the manage page goes by a token nobody can guess. It is counted per
 *       network address, so a script walking tokens from one address ends long before it finds one,
 *       while a guest who reloads the page never notices.
 * </ul>
 *
 * <p>The network address only keys a bucket in memory and is never stored. A development instance
 * keeps the machinery with a capacity nothing reaches: the end-to-end suite sends its requests from one
 * address on every run, and a limit meant for the open internet would make it fail as though the
 * rental were broken.
 */
@Singleton
public class PublicRentalRateLimiter {

    /** Requests admitted from one network address per hour. A club asking for a few things fits. */
    public static final int REQUESTS_PER_ADDRESS = 5;

    /** Requests admitted for one station per hour, whoever sends them. */
    public static final int REQUESTS_PER_STATION = 30;

    /** Confirmations admitted from one network address per hour. */
    public static final int CONFIRMATIONS_PER_ADDRESS = 10;

    /** Availability reads admitted from one network address per hour. */
    public static final int AVAILABILITY_READS_PER_ADDRESS = 300;

    /** Calls on manage pages admitted from one network address per hour. */
    public static final int MANAGE_CALLS_PER_ADDRESS = 120;

    private static final Duration HOUR = Duration.ofHours(1);
    private static final int DEV_CAPACITY = 1_000_000;
    private static final Duration PRUNE_AFTER = Duration.ofHours(2);

    private final LeakyBucket requestsPerAddress;
    private final LeakyBucket requestsPerStation;
    private final LeakyBucket confirmationsPerAddress;
    private final LeakyBucket availabilityPerAddress;
    private final LeakyBucket managePerAddress;

    @Inject
    public PublicRentalRateLimiter(Demo demoConfig) {
        this(Clock.systemUTC(), demoConfig.dev());
    }

    /**
     * A limiter on the given clock.
     *
     * @param clock     where the buckets read the time
     * @param unlimited whether every bucket gets a capacity nothing reaches, as on a development instance
     */
    public PublicRentalRateLimiter(Clock clock, boolean unlimited) {
        this.requestsPerAddress = hourly(REQUESTS_PER_ADDRESS, unlimited, clock);
        this.requestsPerStation = hourly(REQUESTS_PER_STATION, unlimited, clock);
        this.confirmationsPerAddress = hourly(CONFIRMATIONS_PER_ADDRESS, unlimited, clock);
        this.availabilityPerAddress = hourly(AVAILABILITY_READS_PER_ADDRESS, unlimited, clock);
        this.managePerAddress = hourly(MANAGE_CALLS_PER_ADDRESS, unlimited, clock);
    }

    /**
     * A bucket that holds an hour's worth of calls and refills evenly over the hour.
     *
     * @param perHour   the calls admitted per hour, also the burst
     * @param unlimited whether the capacity is one nothing reaches
     * @param clock     where the bucket reads the time
     */
    private static LeakyBucket hourly(int perHour, boolean unlimited, Clock clock) {
        return new LeakyBucket(unlimited ? DEV_CAPACITY : perHour, HOUR.dividedBy(perHour), PRUNE_AFTER, clock);
    }

    /**
     * Guards sending a request for a station's gear.
     *
     * @param clientIp  the resolved network address of the caller
     * @param stationId the station the request goes to
     * @return empty when the request is allowed, or the seconds until the next refill when the caller
     * should be refused with {@code 429}
     */
    public Optional<Long> tryRequest(String clientIp, int stationId) {
        var addressRetry = requestsPerAddress.tryAcquire("address:" + clientIp);
        if (addressRetry.isPresent()) return addressRetry;
        return requestsPerStation.tryAcquire("station:" + stationId);
    }

    /**
     * Guards confirming a request from its manage page.
     *
     * @param clientIp the resolved network address of the caller
     * @return empty when the confirmation is allowed, or the seconds until the next refill
     */
    public Optional<Long> tryConfirm(String clientIp) {
        return confirmationsPerAddress.tryAcquire("address:" + clientIp);
    }

    /**
     * Guards reading the availability of a list of gear.
     *
     * @param clientIp the resolved network address of the caller
     * @return empty when the read is allowed, or the seconds until the next refill
     */
    public Optional<Long> tryAvailability(String clientIp) {
        return availabilityPerAddress.tryAcquire("address:" + clientIp);
    }

    /**
     * Guards any other call on a manage page, a known token or not.
     *
     * @param clientIp the resolved network address of the caller
     * @return empty when the call is allowed, or the seconds until the next refill
     */
    public Optional<Long> tryManage(String clientIp) {
        return managePerAddress.tryAcquire("address:" + clientIp);
    }
}
