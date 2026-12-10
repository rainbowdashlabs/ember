/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service.pdf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When a check is ticked: on any yes without a value, on exactly that value with one. */
class CheckValuesTest {

    @Test
    void withoutAValueAnyYesTicks() {
        assertTrue(CheckValues.ticks("Ja", null));
        assertTrue(CheckValues.ticks("Erdnüsse", "  "));
        assertFalse(CheckValues.ticks("Nein", null));
        assertFalse(CheckValues.ticks("  ", null));
    }

    @Test
    void withAValueOnlyThatValueTicksWhateverTheCaseAndBlanks() {
        assertTrue(CheckValues.ticks(" Weiblich ", "weiblich"));
        assertTrue(CheckValues.ticks("divers", " DIVERS "));
        assertFalse(CheckValues.ticks("männlich", "weiblich"));
        assertFalse(CheckValues.ticks("Ja", "weiblich"));
        assertFalse(CheckValues.ticks("", "weiblich"));
    }

    @Test
    void aValueOfNoTicksWhereTheTextIsNo() {
        assertTrue(CheckValues.ticks("Nein", "nein"));
        assertFalse(CheckValues.ticks("Ja", "nein"));
    }
}
