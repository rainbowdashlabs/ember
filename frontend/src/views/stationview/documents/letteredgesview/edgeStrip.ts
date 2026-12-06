/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {LetterEdgePart, type LetterPage} from '@/api/generated/schema'
import {DEFAULT_PAGE} from '../templateeditview/templateDraft'

/**
 * The strip of paper a header or a footer is shown on by itself: the margins a new template starts with,
 * without the one on the side where the body would follow.
 *
 * @param part where the variant prints
 * @returns the page of the strip
 */
export function stripOf(part: LetterEdgePart): LetterPage {
    return part === LetterEdgePart.HEADER
        ? {...DEFAULT_PAGE, marginBottomMm: 0}
        : {...DEFAULT_PAGE, marginTopMm: 0}
}
