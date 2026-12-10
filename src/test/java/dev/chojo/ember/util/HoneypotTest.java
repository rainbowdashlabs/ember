/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HoneypotTest {

    @Test
    void aFieldLeftOutOrEmptyIsAPerson() {
        assertFalse(Honeypot.caught(null));
        assertFalse(Honeypot.caught(""));
    }

    @Test
    void whitespaceAloneIsAPerson() {
        assertFalse(Honeypot.caught("  \t\n"));
    }

    @Test
    void anythingWrittenInTheFieldIsAScript() {
        assertTrue(Honeypot.caught("https://example.org"));
        assertTrue(Honeypot.caught(" x "));
    }
}
