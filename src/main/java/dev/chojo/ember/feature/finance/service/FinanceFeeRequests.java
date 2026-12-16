/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;

/**
 * Notifies the payers of a fee asked from a day on that it is asked now, once that day has come on their station's
 * clock: what each owes and where to pay it, the same notice that goes out right away for a fee asked at once. Each
 * plan is notified once. Stations whose finances are switched off are skipped and stay unnotified, so switching them on
 * again sends the notice then.
 */
@Singleton
public class FinanceFeeRequests implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceFeeRequests.class);
    private static final Duration START_DELAY = Duration.ofMinutes(6);
    private static final Duration INTERVAL = Duration.ofHours(1);

    private final FinanceDuesRepository repository;
    private final FinanceDuesService dues;
    private final StationRepository stations;
    private final ModuleAvailability modules;

    @Inject
    public FinanceFeeRequests(
            FinanceDuesRepository repository,
            FinanceDuesService dues,
            StationRepository stations,
            ModuleAvailability modules) {
        this.repository = repository;
        this.dues = dues;
        this.stations = stations;
        this.modules = modules;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "finance-fee-requests", Schedule.fixedDelay(START_DELAY, INTERVAL), () -> sweep(Instant.now())));
    }

    /**
     * Notifies the payers of every fee whose day has come at its station.
     *
     * @param now the moment
     * @return how many plans were notified
     */
    public int sweep(Instant now) {
        var candidates = repository.findRequestedUnnotified(
                LocalDate.ofInstant(now, ZoneOffset.UTC).plusDays(1));
        var zones = new HashMap<Integer, ZoneId>();
        var financeOn = new HashMap<Integer, Boolean>();
        int notified = 0;
        for (var plan : candidates) {
            try {
                if (!financeOn.computeIfAbsent(
                        plan.stationId(), stationId -> modules.isOn(stationId, StationModule.FINANCE))) {
                    continue;
                }
                var today = LocalDate.ofInstant(now, zones.computeIfAbsent(plan.stationId(), this::zoneOf));
                var from = plan.requestedFrom();
                if (from == null || from.isAfter(today)) continue;
                if (dues.announceRequested(plan)) notified++;
            } catch (RuntimeException e) {
                log.warn("The notice that the fee of plan {} is asked did not go out this time", plan.id(), e);
            }
        }
        return notified;
    }

    private ZoneId zoneOf(int stationId) {
        return StationFormat.timezoneOf(stations.findById(stationId).orElse(null));
    }
}
