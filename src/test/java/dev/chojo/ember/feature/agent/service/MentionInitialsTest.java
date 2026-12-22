/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MentionInitialsTest {

    @Test
    void membersAreWrittenAsTheirInitials() {
        assertEquals("Frag A. B. oder Ö.", MentionInitials.apply("Frag @[s1/m1:Anna Beispiel] oder @[s1/m2:Özlem]"));
    }

    @Test
    void groupMentionsAndPlainTextStay() {
        String text = "Alle @[GROUP:Jugend:4] und @ohne Klammer";

        assertEquals(text, MentionInitials.apply(text));
    }

    @Test
    void aMentionWithoutNameKeepsAPlaceholder() {
        assertEquals("? hier", MentionInitials.apply("@[s/m: ] hier"));
    }

    @Test
    void replacementCharactersInNamesAreTakenLiterally() {
        assertEquals("$. \\.", MentionInitials.apply("@[s/m:$x \\y]"));
    }
}
