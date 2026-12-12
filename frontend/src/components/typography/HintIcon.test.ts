/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it} from 'vitest'
import {mount, type VueWrapper} from '@vue/test-utils'
import HintIcon from './HintIcon.vue'

let wrapper: VueWrapper | null = null

afterEach(() => {
    wrapper?.unmount()
    wrapper = null
})

/**
 * The hint shows its explanation once, drawn on the page rather than inside whatever holds the icon, so a dialog
 * cannot cut it off; the browser's own title stays out.
 *
 * @vitest-environment happy-dom
 */
describe('HintIcon', () => {
    it('draws the explanation on the page while the icon is pointed at, and carries no title', async () => {
        wrapper = mount(HintIcon, {props: {text: 'Gilt für alle.'}, attachTo: document.body})
        const icon = wrapper.get('[data-testid="hint-icon"]')
        expect(icon.attributes('title')).toBeUndefined()
        expect(document.body.querySelector('[data-testid="hint-icon-shown"]')).toBeNull()

        await icon.trigger('mouseenter')
        const shown = document.body.querySelector('[data-testid="hint-icon-shown"]')
        expect(shown?.textContent?.trim()).toBe('Gilt für alle.')
        expect(shown?.parentElement).toBe(document.body)

        await icon.trigger('mouseleave')
        expect(document.body.querySelector('[data-testid="hint-icon-shown"]')).toBeNull()
    })
})
