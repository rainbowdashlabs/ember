/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The most deposit one loan of a station to a member asks: none until set, kept beside the longest period. */
class LendingDepositsTest extends RepositoryTestBase {
    private static Station station;
    private static LendingDeposits deposits;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("DepositCapStation");
        deposits = new LendingDeposits(new LendingSettingsRepository());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    @Test
    void theMemberCapIsNoneUntilSetAndKeepsTheLongestPeriod() {
        var periods = new LendingPeriods(new LendingSettingsRepository());
        assertNull(deposits.memberCap(station.id()));

        periods.setStationDays(station.id(), 21);
        deposits.setMemberCap(station.id(), 7500);
        assertEquals(7500, deposits.memberCap(station.id()));
        assertEquals(21, periods.stationDays(station.id()));

        deposits.setMemberCap(station.id(), null);
        assertNull(deposits.memberCap(station.id()));
        assertEquals(
                FederationRefusal.LENDING_DEPOSIT_CAP_INVALID,
                assertThrows(RefusalResponse.class, () -> deposits.setMemberCap(station.id(), -1))
                        .refusal());
    }
}
