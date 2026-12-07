/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import PageFonts from './PageFonts.vue'
import {DEFAULT_PAGE} from './templateDraft'

/** A header or footer printing a shared variant brings that variant's font, so it has no picker. */
describe('PageFonts', () => {
    it('offers no font for a part that prints a shared variant', async () => {
        const view = await mountSuspended(PageFonts, {
            props: {modelValue: {...DEFAULT_PAGE}, fonts: [], defaultFamily: 'Berlin Type', linked: {headerFont: true}},
        })

        expect(view.html()).toContain('letter-bodyFont')
        expect(view.html()).not.toContain('letter-headerFont')
        expect(view.html()).toContain('letter-footerFont')
    })
})
