/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An IBAN is read as typed and kept only when its check digits fit. */
class IbanTest {

    /** Spaces and lower case are taken, and the IBAN is kept in its electronic form. */
    @Test
    void aTypedIbanIsKeptCompact() {
        var iban = Iban.parse("de89 3704 0044 0532 0130 00").orElseThrow();

        assertEquals("DE89370400440532013000", iban.value());
        assertEquals("DE89 3704 0044 0532 0130 00", iban.grouped());
    }

    /** A swapped digit breaks the checksum. */
    @Test
    void aMistypedIbanIsRefused() {
        assertTrue(Iban.parse("DE89370400440532013001").isEmpty());
    }

    /** Text that is not shaped like an IBAN is refused before any checksum. */
    @Test
    void textThatIsNoIbanIsRefused() {
        assertTrue(Iban.parse("12345").isEmpty());
        assertTrue(Iban.parse("").isEmpty());
    }

    /** An IBAN whose checksum holds but whose length its country does not take is refused. */
    @Test
    void aGermanIbanOfTheWrongLengthIsRefusedThoughItsChecksumHolds() {
        assertTrue(Iban.parse("DE543704004405320130001").isEmpty());
        assertTrue(Iban.parse("DE89 3704 0044 0532 0130 00").isPresent());
    }
}
