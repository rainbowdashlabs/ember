/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import PlaceholderTextInput from './PlaceholderTextInput.vue'
import TemplateFormulaInput from './TemplateFormulaInput.vue'

async function mountText(conditional = true, modelValue = 'A {{if(a, "b")}}') {
    return mountSuspended(PlaceholderTextInput, {
        props: {modelValue, placeholders: [], legal: false, conditional},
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

    it('opens as a formula where the text is one function, and as text otherwise', async () => {
        expect((await mountText(true, '{{join(", ", a, b)}}')).findComponent(TemplateFormulaInput).exists()).toBe(true)
        expect((await mountText(true, 'Hallo {{a}}')).findComponent(TemplateFormulaInput).exists()).toBe(false)
        expect((await mountText(false)).find('[data-testid="text-mode"]').exists()).toBe(false)
    })

    it('turns the text into a formula on the switch and stores the formula as a text', async () => {
        const text = await mountText(true, 'Hallo {{a}}')

        text.getComponent(ToggleSwitch).vm.$emit('update:modelValue', 'formula')
        await flushPromises()
        const formula = text.getComponent(TemplateFormulaInput)
        expect(formula.props('modelValue')).toBe('concat("Hallo ", a)')

        formula.vm.$emit('update:modelValue', 'join(", ", a, b)')
        await flushPromises()
        expect(text.emitted('update:modelValue')?.at(-1)).toEqual(['{{join(", ", a, b)}}'])
    })

    it('switches to the formula for a clicked function chip', async () => {
        const text = await mountText(true, 'x {{join(", ", a, b)}}')

        text.getComponent(PlaceholderChipInput).vm.$emit('chip', 'join(", ", a, b)', 2)
        await flushPromises()

        expect(text.getComponent(TemplateFormulaInput).props('modelValue')).toBe('concat("x ", join(", ", a, b))')
    })

    it('stores a calculation inside concat and shows the stored text when switched back', async () => {
        const text = await mountSuspended(PlaceholderTextInput, {
            props: {
                modelValue: 'Hallo {{a}}', placeholders: [], legal: false,
                'onUpdate:modelValue': (value: string) => text.setProps({modelValue: value}),
            },
        })
        const toggle = text.getComponent(ToggleSwitch)

        toggle.vm.$emit('update:modelValue', 'formula')
        await flushPromises()
        text.getComponent(TemplateFormulaInput).vm.$emit('update:modelValue', 'age(a) + 1')
        await flushPromises()
        expect(text.props('modelValue')).toBe('{{concat(age(a) + 1)}}')

        toggle.vm.$emit('update:modelValue', 'text')
        await flushPromises()
        expect(text.findComponent(TemplateFormulaInput).exists()).toBe(false)
        expect(text.getComponent(PlaceholderChipInput).props('modelValue')).toBe('{{concat(age(a) + 1)}}')
    })

    it('leaves the switch on text for a clicked if chip', async () => {
        const text = await mountText()

        text.getComponent(PlaceholderChipInput).vm.$emit('chip', 'if(a, "b")', 2)
        await flushPromises()

        expect(text.getComponent(ToggleSwitch).props('modelValue')).toBe('text')
    })
})
