/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** References are drawn well-formed, found in a purpose however written, and a typo does not pass as another. */
class PaymentReferenceTest {

    /** A drawn reference starts with its kind, has seven characters and passes its own check. */
    @Test
    void aDrawnReferenceIsWellFormed() {
        var random = new Random(7);
        for (int i = 0; i < 200; i++) {
            String reference = PaymentReference.draw(PaymentReference.DUES, random);
            assertEquals(7, reference.length());
            assertEquals('B', reference.charAt(0));
            assertTrue(PaymentReference.valid(reference), reference);
        }
    }

    /** One character changed or two neighbours swapped no longer pass the check. */
    @Test
    void aTypoFailsTheCheck() {
        String reference = PaymentReference.draw(PaymentReference.DUES, new Random(3));
        for (int i = 1; i < reference.length(); i++) {
            for (char other : "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray()) {
                if (other == reference.charAt(i)) continue;
                String typo = reference.substring(0, i) + other + reference.substring(i + 1);
                assertFalse(PaymentReference.valid(typo), typo);
            }
        }
        for (int i = 1; i + 1 < reference.length(); i++) {
            if (reference.charAt(i) == reference.charAt(i + 1)) continue;
            String swapped = reference.substring(0, i)
                    + reference.charAt(i + 1)
                    + reference.charAt(i)
                    + reference.substring(i + 2);
            assertFalse(PaymentReference.valid(swapped), swapped);
        }
    }

    /** A purpose is searched whatever the case, the spaces and dashes; text around it does not get in the way. */
    @Test
    void aReferenceIsFoundInAPurposeHoweverWritten() {
        String reference = PaymentReference.draw(PaymentReference.DUES, new Random(11));
        String spaced = reference.substring(0, 3) + " " + reference.substring(3, 5) + "-" + reference.substring(5);

        assertEquals(List.of(reference), PaymentReference.foundIn(reference + " Jahresbeitrag 2026 Mia Becker"));
        assertEquals(List.of(reference), PaymentReference.foundIn("Beitrag " + spaced.toLowerCase() + " Mia"));
        assertEquals(List.of(), PaymentReference.foundIn("Jahresbeitrag 2026 Mia Becker"));
        assertEquals(List.of(), PaymentReference.foundIn(null));
    }
}
