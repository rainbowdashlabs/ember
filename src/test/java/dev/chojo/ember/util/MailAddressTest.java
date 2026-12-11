/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The strict check of an address Ember sends to on its own. */
class MailAddressTest {

    /** A single, complete address passes. */
    @ParameterizedTest
    @ValueSource(strings = {"kassenwart@example.org", "a.b+c@sub.example.de"})
    void aCompleteAddressIsValid(String address) {
        assertTrue(MailAddress.isValid(address));
    }

    /** Nothing, a blank, a name without domain, two addresses and a space fail. */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "kassenwart", "kassenwart@", "a@example.org, b@example.org", "mit leer@example.org"})
    void anythingElseIsNot(String address) {
        assertFalse(MailAddress.isValid(address));
    }

    /** An address longer than the mail standard allows fails. */
    @Test
    void anOverlongAddressIsNot() {
        assertFalse(MailAddress.isValid("a".repeat(MailAddress.LIMIT) + "@example.org"));
    }
}
