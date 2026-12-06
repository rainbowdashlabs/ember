/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The signatures files start with. */
class ByteSignatureTest {

    /** The byte order mark of UTF-8 is recognised and nothing shorter passes for it. */
    @Test
    void theByteOrderMarkIsRecognised() {
        assertTrue(ByteSignature.hasUtf8Bom(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a'}));
        assertFalse(ByteSignature.hasUtf8Bom(new byte[] {(byte) 0xEF, (byte) 0xBB}));
        assertFalse(ByteSignature.hasUtf8Bom("abc".getBytes(StandardCharsets.UTF_8)));
    }
}
