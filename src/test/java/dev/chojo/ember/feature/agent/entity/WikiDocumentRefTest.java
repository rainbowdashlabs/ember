/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WikiDocumentRefTest {
    private static final UUID PARTNER = UUID.fromString("0000000a-0000-0000-0000-00000000000b");

    @Test
    void bothFormsAreWrittenAndReadBack() {
        assertEquals("wiki:12", WikiDocumentRef.own(12).text());
        assertEquals(Optional.of(WikiDocumentRef.own(12)), WikiDocumentRef.parse(" wiki:12 "));
        var shared = WikiDocumentRef.shared(PARTNER, 5);
        assertEquals(Optional.of(shared), WikiDocumentRef.parse(shared.text()));
        assertTrue(shared.isShared());
        assertFalse(WikiDocumentRef.own(1).isShared());
    }

    @Test
    void anythingElseIsNoReference() {
        assertTrue(WikiDocumentRef.parse(null).isEmpty());
        assertTrue(WikiDocumentRef.parse("12").isEmpty());
        assertTrue(WikiDocumentRef.parse("wiki:").isEmpty());
        assertTrue(WikiDocumentRef.parse("wiki:12345678901").isEmpty());
        assertTrue(WikiDocumentRef.parse("partner:not-a-uuid-at-all-but-36-chars-x:1")
                .isEmpty());
    }
}
