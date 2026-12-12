/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The codes a federation group is joined by, read back as they were written. */
class GroupCodesTest {

    @Test
    void aGroupCodeNamesTheGroupAndItsHost() {
        var uid = UUID.randomUUID();

        var parts = GroupCodes.parse(" " + GroupCodes.groupCode(uid, "ember.example:8443") + " ")
                .orElseThrow();

        assertEquals(uid, parts.groupUid());
        assertEquals("ember.example:8443", parts.host());
        assertNull(parts.token());
    }

    @Test
    void anInviteCodeCarriesItsToken() {
        var uid = UUID.randomUUID();

        var parts = GroupCodes.parse(GroupCodes.inviteCode(uid, "ember.example", "abc-DEF_1"))
                .orElseThrow();

        assertEquals(uid, parts.groupUid());
        assertEquals("abc-DEF_1", parts.token());
    }

    @Test
    void anythingElseIsNoGroupCode() {
        assertTrue(GroupCodes.parse("ember-abc-def").isEmpty());
        assertTrue(GroupCodes.parse("ember-group-").isEmpty());
        assertTrue(GroupCodes.parse("ember-group-bm9uZQ-ZXhhbXBsZQ").isEmpty());
        assertTrue(GroupCodes.parse("ember-group-!!!-???").isEmpty());
    }
}
