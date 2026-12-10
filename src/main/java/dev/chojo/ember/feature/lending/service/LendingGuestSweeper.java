/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.conf.file.elements.Lending;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;

/**
 * Forgets guests once they are done: a request a guest never confirmed goes after two days, and a guest with the
 * answers they gave goes a while after their last loan ended. The loans stay, with the name copied onto them, and
 * lose the guest's link. A rental agreement filed with a loan stays with it as the station's record of the contract,
 * with what it printed of the guest, and so does the guest's signature on it with its evidence: the confirmed mail
 * address, the name signed under, the drawn picture and the hashed network address.
 */
@Singleton
public class LendingGuestSweeper implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(LendingGuestSweeper.class);
    private static final Duration SCAN_INTERVAL = Duration.ofHours(6);
    private static final Duration START_DELAY = Duration.ofMinutes(10);
    /** How long a guest's request waits for its confirmation. */
    public static final int UNCONFIRMED_HOURS = 48;

    private final LendingGuestRepository guests;
    private final Lending config;

    @Inject
    public LendingGuestSweeper(LendingGuestRepository guests, Lending config) {
        this.guests = guests;
        this.config = config;
    }

    /**
     * Body of the run, reachable by tests so they need not wait for the cadence. A failure is logged and
     * swallowed: whatever was due stays due and goes on the next run.
     */
    void sweep() {
        try {
            int pending = guests.deleteUnconfirmed(UNCONFIRMED_HOURS);
            int forgotten = guests.deleteExpired(config.guestRetentionDays());
            if (pending > 0 || forgotten > 0) {
                log.info("Removed {} unconfirmed guest request(s) and {} guest(s) past retention", pending, forgotten);
            }
        } catch (Exception e) {
            log.warn("Removing expired guests failed", e);
        }
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(
                new ScheduledTask("lending-guest-sweep", Schedule.fixedDelay(START_DELAY, SCAN_INTERVAL), this::sweep));
    }
}
