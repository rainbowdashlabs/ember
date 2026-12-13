/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The longest a loan may last: fourteen days while a station set nothing, what it set otherwise, and the shortest bound
 * the terms of a loan's lines set, a line without a bound of its own taking the station's.
 */
class LendingPeriodsTest extends RepositoryTestBase {
    private static final LocalDate FIRST = LocalDate.of(2030, 6, 10);

    private static LendingPeriods periods;
    private static Station station;

    @BeforeAll
    static void setup() {
        periods = new LendingPeriods(new LendingSettingsRepository());
        station = stationRepo.create("PeriodStation");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    /** A station that set nothing lends for fourteen days, then for what it sets, from one day to a year. */
    @Test
    void aStationLendsForWhatItSets() {
        var fresh = stationRepo.create("PeriodFresh");
        try {
            assertEquals(LendingPeriods.DEFAULT_DAYS, periods.stationDays(fresh.id()));
            assertEquals(30, periods.setStationDays(fresh.id(), 30));
            assertEquals(30, periods.stationDays(fresh.id()));
            for (Integer wrong : new Integer[] {0, 366, null}) {
                var refused = assertThrows(RefusalResponse.class, () -> periods.setStationDays(fresh.id(), wrong));
                assertEquals(FederationRefusal.LENDING_LONGEST_PERIOD_INVALID, refused.refusal());
            }
            assertEquals(30, periods.stationDays(fresh.id()));
        } finally {
            stationRepo.delete(fresh.id());
        }
    }

    /** The bound of several lines is the shortest among them, a line without terms or bound taking the station's. */
    @Test
    void theShortestBoundOfTheLinesHolds() {
        periods.setStationDays(station.id(), 20);

        assertEquals(20, periods.daysFor(station.id(), List.of()));
        assertEquals(20, periods.daysFor(station.id(), List.of(Optional.empty(), Optional.of(terms(null)))));
        assertEquals(40, periods.daysFor(station.id(), List.of(Optional.of(terms(40)))));
        assertEquals(7, periods.daysFor(station.id(), List.of(Optional.of(terms(40)), Optional.of(terms(7)))));
        assertEquals(20, periods.daysFor(station.id(), List.of(Optional.of(terms(40)), Optional.empty())));
    }

    /** Days up to the bound pass, one more is refused. */
    @Test
    void oneDayTooManyIsRefused() {
        LendingPeriods.require(3, FIRST, FIRST.plusDays(2));
        LendingPeriods.require(1, FIRST, FIRST);
        var refused = assertThrows(RefusalResponse.class, () -> LendingPeriods.require(3, FIRST, FIRST.plusDays(3)));
        assertEquals(FederationRefusal.LENDING_PERIOD_TOO_LONG, refused.refusal());
    }

    private static LendingTerms terms(@Nullable Integer longestDays) {
        return new LendingTerms(
                1, station.id(), LendingAudience.MEMBERS, 1, null, null, LinePrice.NONE, null, longestDays, 0, null);
    }
}
