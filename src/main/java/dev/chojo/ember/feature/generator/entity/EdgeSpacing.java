/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

/**
 * The space a shared header or footer brings with it, replacing a letter's own where it is set. The outer space
 * lies between the part and the paper's edge: the top margin for a header, the bottom margin for a footer. The
 * gap lies between the part and the text. A value left empty keeps the letter's own.
 *
 * @param outerMm the space between the part and the paper's edge in millimetres, or null for the letter's own
 * @param gapMm   the space between the part and the text in millimetres, or null for the letter's own
 */
public record EdgeSpacing(
        @Nullable Integer outerMm, @Nullable Integer gapMm) {

    /** A variant that keeps the letter's own spacing. */
    public static final EdgeSpacing NONE = new EdgeSpacing(null, null);

    /** @return whether every value set lies within what a letter may have */
    public boolean withinBounds() {
        return (outerMm == null || (outerMm >= LetterPage.MIN_MARGIN_MM && outerMm <= LetterPage.MAX_MARGIN_MM))
                && (gapMm == null || (gapMm >= LetterPage.MIN_GAP_MM && gapMm <= LetterPage.MAX_GAP_MM));
    }

    /**
     * @param page the letter's own page
     * @param part where the variant prints
     * @return the page as the letter prints it with the variant there
     */
    public LetterPage applyTo(LetterPage page, LetterEdgePart part) {
        boolean header = part == LetterEdgePart.HEADER;
        return new LetterPage(
                header && outerMm != null ? outerMm : page.marginTopMm(),
                !header && outerMm != null ? outerMm : page.marginBottomMm(),
                page.marginLeftMm(),
                page.marginRightMm(),
                page.fontSizePt(),
                page.bodyFont(),
                page.headerFont(),
                page.footerFont(),
                header && gapMm != null ? gapMm : page.headerGapMm(),
                !header && gapMm != null ? gapMm : page.footerGapMm());
    }
}
