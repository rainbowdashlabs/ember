/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WikiReadLogTest {
    private static final WikiDocument DOCUMENT =
            new WikiDocument(WikiDocumentRef.own(1), "Doc", "/", KbFileType.MARKDOWN, null, 1, "0123456789");

    @Test
    void theReadTextJoinsThePartsInTheirOrderAndOverlapsOnce() {
        var log = new WikiReadLog();
        log.record(DOCUMENT, 6, 9);
        log.record(DOCUMENT, 0, 3);
        log.record(DOCUMENT, 2, 5);

        assertEquals(
                "01234\n678", log.find(WikiDocumentRef.own(1)).orElseThrow().readText());
        assertEquals(1, log.all().size());
    }

    @Test
    void aDocumentNeverReadIsNotFound() {
        assertTrue(new WikiReadLog().find(WikiDocumentRef.own(2)).isEmpty());
    }
}
