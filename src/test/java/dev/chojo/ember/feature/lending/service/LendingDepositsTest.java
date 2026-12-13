/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The deposits of a station's loans: the deposit of lines is each line's deposit per piece times its count, capped by
 * the most one loan to a member or a guest asks; a station borrows without one. The member cap is none until set and
 * kept beside the longest period.
 */
class LendingDepositsTest extends RepositoryTestBase {
    private static Station station;
    private static LendingDeposits deposits;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("DepositCapStation");
        deposits = TestLending.deposits();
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

    @Test
    void linesAskTheirDepositsTogetherCappedPerBorrower() {
        var lines = List.of(
                new LoanLine(null, null, null, 4, null, 1000),
                new LoanLine(null, null, null, 2, null, 2500),
                new LoanLine(null, null, null, 9, null, null));
        assertEquals(9000, LendingDeposits.sum(lines));

        deposits.setMemberCap(station.id(), null);
        assertEquals(9000, deposits.depositOf(station.id(), BorrowerKind.MEMBER, lines));
        deposits.setMemberCap(station.id(), 6000);
        assertEquals(6000, deposits.depositOf(station.id(), BorrowerKind.MEMBER, lines));

        assertEquals(9000, deposits.depositOf(station.id(), BorrowerKind.GUEST, lines));
        new RentalSettingsRepository()
                .save(new RentalSettings(
                        station.id(), false, "", null, 2, 14, 12, 10, List.of(), List.of(), null, 7000));
        assertEquals(7000, deposits.depositOf(station.id(), BorrowerKind.GUEST, lines));
        assertEquals(7000, deposits.guestCap(station.id()));

        assertNull(deposits.depositOf(station.id(), BorrowerKind.STATION, lines));
        assertNull(deposits.depositOf(
                station.id(), BorrowerKind.GUEST, List.of(new LoanLine(null, null, null, 3, null, null))));
        deposits.setMemberCap(station.id(), null);
    }
}
