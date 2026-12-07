/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {printedPage, spacingOf} from './edgeSpacing'
import {DEFAULT_PAGE} from './templateDraft'

/** The space a shared header or footer brings replaces the letter's own where the variant sets it. */
describe('edge spacing', () => {
    it('takes a header\'s outer space as the top margin and a footer\'s as the bottom margin', () => {
        expect(spacingOf({outerMm: 30, gapMm: null}, {outerMm: 9, gapMm: 4})).toEqual({
            marginTopMm: 30, footerGapMm: 4, marginBottomMm: 9,
        })
    })

    it('keeps the letter\'s own values where the variants set nothing or there is none', () => {
        expect(printedPage(DEFAULT_PAGE, null, {outerMm: null, gapMm: null})).toEqual(DEFAULT_PAGE)
    })

    it('prints with the variant\'s values in place of the letter\'s own', () => {
        const page = printedPage(DEFAULT_PAGE, {outerMm: null, gapMm: 20}, null)

        expect(page.headerGapMm).toBe(20)
        expect(page.marginTopMm).toBe(DEFAULT_PAGE.marginTopMm)
    })
})
