/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import BlockCoverPicker from './BlockCoverPicker.vue'
import {wholeCover, type BlockCover} from './blockCover'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})
const pieces = [
    {id: 1, name: 'Catan', internalId: 'SP-1', artId: null},
    {id: 2, name: 'Uno', internalId: null, artId: null},
]

function picker(cover: BlockCover, kindFixed = false) {
    return mount(BlockCoverPicker, {
        props: {modelValue: cover, kinds: [{id: 7, name: 'Brettspiele'}], pieces, kindFixed},
        global: {plugins: [i18n]},
    })
}

/** A block covers all, a number or chosen pieces of a product, and only all or a number of a kind. */
describe('BlockCoverPicker', () => {
    it('offers chosen pieces on a product and not on a kind', () => {
        expect(picker(wholeCover()).find('[data-testid="block-cover-PIECES"]').exists()).toBe(true)
        expect(picker(wholeCover(7), true).find('[data-testid="block-cover-PIECES"]').exists()).toBe(false)
        expect(picker(wholeCover(7), true).find('[data-testid="block-cover-kind"]').exists()).toBe(false)
    })

    it('narrows the pieces by the search and adds a ticked one', async () => {
        const wrapper = picker({mode: 'PIECES', artId: null, quantity: 1, itemIds: [2]})
        await wrapper.find('input[type="text"]').setValue('cat')
        expect(wrapper.findAll('[data-testid="block-cover-pieces"] li')).toHaveLength(1)

        await wrapper.find('[data-testid="block-cover-pieces"] input[type="checkbox"]').setValue(true)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([{mode: 'PIECES', artId: null, quantity: 1, itemIds: [2, 1]}])
    })

    it('switches to a number', async () => {
        const wrapper = picker(wholeCover())
        await wrapper.find('[data-testid="block-cover-COUNT"]').setValue(true)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([{mode: 'COUNT', artId: null, quantity: 1, itemIds: []}])
    })
})
