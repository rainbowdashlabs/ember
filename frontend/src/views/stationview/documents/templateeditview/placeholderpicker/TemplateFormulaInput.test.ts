/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {PlaceholderCategory} from '@/api/generated/schema'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import {placeholderOf} from './fixtures'
import TemplateFormulaInput from './TemplateFormulaInput.vue'

const GENDER = placeholderOf('profile.16', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil', 'Geschlecht'],
    {values: ['weiblich', 'männlich', 'divers']})

async function mountFormula(modelValue: string) {
    const wrapper = await mountSuspended(TemplateFormulaInput, {
        props: {
            modelValue,
            'onUpdate:modelValue': (next: string) => wrapper.setProps({modelValue: next}),
            placeholders: [GENDER],
            legal: false,
            testId: 'formula-input',
        },
    })
    return wrapper
}

function offered(wrapper: Awaited<ReturnType<typeof mountFormula>>) {
    return wrapper.findAll('[data-testid="formula-suggestions"] .font-mono').map(entry => entry.text())
}

/** A condition of a template: its keys as chips, completed while it is typed, its mistakes marked. */
describe('TemplateFormulaInput', () => {
    it('shows the keys as chips and writes back bare keys', async () => {
        const wrapper = await mountFormula('profile.16 != "weiblich"')
        const chips = wrapper.getComponent(PlaceholderChipInput)

        expect(chips.props('modelValue')).toBe('{{profile.16}} != "weiblich"')
        chips.vm.$emit('update:modelValue', '{{profile.16}} == "divers"')
        await wrapper.vm.$nextTick()

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['profile.16 == "divers"'])
    })

    it('offers placeholders by their label for a word, and their answers after a comparison', async () => {
        const wrapper = await mountFormula('')
        const chips = wrapper.getComponent(PlaceholderChipInput)

        chips.vm.$emit('caret', 'Gesch')
        await wrapper.vm.$nextTick()
        expect(offered(wrapper)).toEqual(['Geschlecht'])

        chips.vm.$emit('caret', '{{profile.16}} == "d')
        await wrapper.vm.$nextTick()
        expect(offered(wrapper)).toEqual(['divers'])
        const editable = wrapper.get('[data-testid="formula-input"]')
        expect(editable.attributes('role')).toBe('combobox')
        expect(editable.attributes('aria-expanded')).toBe('true')
        expect(editable.attributes('aria-activedescendant')).toMatch(/-suggestions-0$/)
    })

    it('marks a condition that cannot be read', async () => {
        const wrapper = await mountFormula('profile.16 ==')
        expect(wrapper.find('[data-testid="formula-problem"]').exists()).toBe(true)
    })
})
