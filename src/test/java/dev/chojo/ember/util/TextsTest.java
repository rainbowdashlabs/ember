/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Text as requests hand it in. */
class TextsTest {

    /** A missing or padded text is stripped; a blank one becomes null where null is asked for. */
    @Test
    void textIsStripped() {
        assertEquals("", Texts.strip(null));
        assertEquals("Kasse", Texts.strip("  Kasse "));
        assertNull(Texts.strippedOrNull("   "));
        assertEquals("Kasse", Texts.strippedOrNull(" Kasse"));
    }
}
