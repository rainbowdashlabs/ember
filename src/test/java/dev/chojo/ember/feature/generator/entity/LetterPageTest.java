/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The page a letter is set on, as it is stored and checked. */
class LetterPageTest {

    /** A page stored before the gaps could be set reads with the default gaps, not with none. */
    @Test
    void aPageStoredWithoutGapsReadsWithTheDefaultGaps() {
        var page = LetterPage.parse(
                "{\"marginTopMm\":15,\"marginBottomMm\":12,\"marginLeftMm\":20,\"marginRightMm\":20,\"fontSizePt\":10}");

        assertEquals(LetterPage.DEFAULT_GAP_MM, page.headerGapMm());
        assertEquals(LetterPage.DEFAULT_GAP_MM, page.footerGapMm());
        assertEquals(15, page.marginTopMm());
    }

    /** An editor loaded before the gaps could be set sends a page without them, which reads with the defaults. */
    @Test
    void aSentPageWithoutGapsReadsWithTheDefaultGaps() throws Exception {
        var page = Json.MAPPER.readValue(
                "{\"marginTopMm\":15,\"marginBottomMm\":12,\"marginLeftMm\":20,\"marginRightMm\":20,"
                        + "\"fontSizePt\":10,\"bodyFont\":null,\"headerFont\":null,\"footerFont\":null}",
                LetterPage.class);

        assertEquals(LetterPage.DEFAULT_GAP_MM, page.headerGapMm());
        assertEquals(LetterPage.DEFAULT_GAP_MM, page.footerGapMm());
    }

    @Test
    void anEmptyColumnReadsAsTheDefaultPage() {
        assertEquals(LetterPage.defaults(), LetterPage.parse("{}"));
    }

    @Test
    void storedGapsAreKeptAsTheyAre() {
        var page = new LetterPage(15, 12, 20, 20, 10, null, null, null, 0, 30);

        assertEquals(page, LetterPage.parse(page.toJson()));
    }

    @Test
    void aGapOutsideItsBoundsIsNotWithinBounds() {
        assertTrue(new LetterPage(15, 12, 20, 20, 10, null, null, null, 0, 40).withinBounds());
        assertFalse(new LetterPage(15, 12, 20, 20, 10, null, null, null, -1, 8).withinBounds());
        assertFalse(new LetterPage(15, 12, 20, 20, 10, null, null, null, 8, 41).withinBounds());
    }

    @Test
    void edgesKeepThePagesGaps() {
        var page = new LetterPage(15, 12, 20, 20, 10, null, null, null, 4, 6);

        var linked = page.withEdgeFont(LetterEdgePart.HEADER, "Hausschrift");

        assertEquals(4, linked.headerGapMm());
        assertEquals(6, linked.footerGapMm());
    }
}
