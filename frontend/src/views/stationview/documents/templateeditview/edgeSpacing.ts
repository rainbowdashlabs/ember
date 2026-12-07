/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LetterEdgeResponse, LetterPage} from '@/api/generated/schema'

/** The space a shared header or footer brings, as far as the variant sets it. */
type Spacing = Pick<LetterEdgeResponse, 'outerMm' | 'gapMm'>

/** The values of a page a shared header or footer may set in place of the letter's own. */
export type SpacedMeasure = 'marginTopMm' | 'headerGapMm' | 'footerGapMm' | 'marginBottomMm'

/**
 * The values of a page the shared variants a letter prints set in place of its own, as the server prints
 * them: the outer space of a header is the top margin, of a footer the bottom margin, and each variant's gap
 * is the space between it and the text. A value the variant leaves empty is not in the result.
 *
 * @param header the header variant the letter prints, or null for its own or none
 * @param footer the footer variant the letter prints, or null for its own or none
 */
export function spacingOf(header: Spacing | null | undefined, footer: Spacing | null | undefined): Partial<Record<SpacedMeasure, number>> {
    const fixed: Partial<Record<SpacedMeasure, number>> = {}
    if (header?.outerMm != null) fixed.marginTopMm = header.outerMm
    if (header?.gapMm != null) fixed.headerGapMm = header.gapMm
    if (footer?.gapMm != null) fixed.footerGapMm = footer.gapMm
    if (footer?.outerMm != null) fixed.marginBottomMm = footer.outerMm
    return fixed
}

/**
 * The page as the letter prints it: its own, with what its shared variants set in place of its own values.
 *
 * @param page   the letter's own page
 * @param header the header variant the letter prints, or null
 * @param footer the footer variant the letter prints, or null
 */
export function printedPage(page: LetterPage, header: Spacing | null | undefined, footer: Spacing | null | undefined): LetterPage {
    return {...page, ...spacingOf(header, footer)}
}
