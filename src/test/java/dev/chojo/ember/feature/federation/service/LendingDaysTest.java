/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A day in an address is read one way: blank is none, anything else has to be a day. */
class LendingDaysTest {

    @Test
    void aDayIsReadAndABlankOneIsNone() {
        assertEquals(LocalDate.of(2030, 6, 12), LendingDays.parse(" 2030-06-12 "));
        assertNull(LendingDays.parse(null));
        assertNull(LendingDays.parse("  "));
    }

    @Test
    void somethingElseIsRefusedAndARequiredDayMustBeThere() {
        assertEquals(
                FederationRefusal.LENDING_DAY_NOT_A_DAY,
                assertThrows(RefusalResponse.class, () -> LendingDays.parse("12.06.2030"))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_DAY_NOT_A_DAY,
                assertThrows(RefusalResponse.class, () -> LendingDays.require(""))
                        .refusal());
        assertEquals(LocalDate.of(2030, 6, 12), LendingDays.require("2030-06-12"));
    }
}
