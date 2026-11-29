/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it, vi} from 'vitest'
import type {RemoteSet} from '@/api/generated/schema'
import SetRows from './SetRows.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function set(setId: number, name: string): RemoteSet {
    return {setId, name, description: '', pictureKey: null, free: 1, parts: [{artId: 3, itemId: null, quantity: 2, name: 'Bierbank'}]}
}

/** The sets of a product, the one a tile opened the page for marked and brought into view. */
describe('SetRows', () => {
    it('marks the chosen set and scrolls to it alone', async () => {
        const scrolled = vi.fn()
        HTMLElement.prototype.scrollIntoView = function (this: HTMLElement) { scrolled(this.dataset.testid) }

        const wrapper = mount(SetRows, {
            props: {sets: [set(4, 'Sitzecke'), set(5, 'Zeltpaket')], stationUid: 'b1', chosen: 5, productPictureKey: null},
            global: {plugins: [i18n]},
        })
        await flushPromises()

        expect(scrolled.mock.calls).toEqual([['lending-set-5']])
        expect(wrapper.get('[data-testid="lending-set-5"]').attributes('aria-current')).toBe('true')
        expect(wrapper.get('[data-testid="lending-set-4"]').attributes('aria-current')).toBeUndefined()
        expect(wrapper.get('[data-testid="lending-set-4"]').text()).toContain('2× Bierbank')
    })
})
