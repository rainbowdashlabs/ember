/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {LetterEdgePart, type LetterPage} from '@/api/generated/schema'
import {DEFAULT_PAGE} from '../templateeditview/templateDraft'

/**
 * The strip of paper a header or a footer is shown on by itself: the margins a new template starts with,
 * without the one on the side where the body would follow, and with the variant's own space to the paper's
 * edge where it sets one.
 *
 * @param part    where the variant prints
 * @param outerMm the variant's space to the paper's edge, or null for the margin a new template starts with
 * @returns the page of the strip
 */
export function stripOf(part: LetterEdgePart, outerMm: number | null = null): LetterPage {
    return part === LetterEdgePart.HEADER
        ? {...DEFAULT_PAGE, marginTopMm: outerMm ?? DEFAULT_PAGE.marginTopMm, marginBottomMm: 0}
        : {...DEFAULT_PAGE, marginTopMm: 0, marginBottomMm: outerMm ?? DEFAULT_PAGE.marginBottomMm}
}
