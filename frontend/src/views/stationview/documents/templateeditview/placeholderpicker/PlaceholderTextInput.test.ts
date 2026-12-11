/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import PlaceholderTextInput from './PlaceholderTextInput.vue'

async function mountText(conditional = true) {
    return mountSuspended(PlaceholderTextInput, {
        props: {modelValue: 'A {{if(a, "b")}}', placeholders: [], legal: false, conditional},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
}

/** A text of a template, with "Wenn …" beside its picker and its if chips opened on a click. */
describe('PlaceholderTextInput', () => {
    it('opens the if of a clicked chip in its dialog, and nothing for another chip', async () => {
        const text = await mountText()
        const chips = text.getComponent(PlaceholderChipInput)

        chips.vm.$emit('chip', 'member.firstName', 3)
        await flushPromises()
        expect(text.find('[data-testid="if-dialog"]').exists()).toBe(false)

        chips.vm.$emit('chip', 'if(a, "b")', 3)
        await vi.waitFor(() => expect(text.find('[data-testid="if-dialog"]').exists()).toBe(true))
    })

    it('offers "Wenn …" only where a text picked by a condition can go', async () => {
        expect((await mountText()).find('[data-testid="if-insert"]').exists()).toBe(true)
        expect((await mountText(false)).find('[data-testid="if-insert"]').exists()).toBe(false)
    })
})
