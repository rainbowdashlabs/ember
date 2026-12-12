/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import CheckRuleInput from './CheckRuleInput.vue'
import TemplateFormulaInput from './placeholderpicker/TemplateFormulaInput.vue'
import PlaceholderTextInput from './placeholderpicker/PlaceholderTextInput.vue'

async function mountRule(condition: string | null) {
    return mountSuspended(CheckRuleInput, {
        props: {text: '{{profile.16}}', condition, placeholders: [], legal: false},
    })
}

/** What ticks a check: its text, or a condition, chosen under "Angekreuzt, wenn". */
describe('CheckRuleInput', () => {
    it('shows the text for a check without a condition, and the condition for one with', async () => {
        expect((await mountRule(null)).findComponent(PlaceholderTextInput).exists()).toBe(true)
        const conditioned = await mountRule('profile.16 == "divers"')
        expect(conditioned.findComponent(TemplateFormulaInput).props('modelValue')).toBe('profile.16 == "divers"')
    })

    it('takes the condition away where the text is chosen, and keeps a blank condition as none', async () => {
        const rule = await mountRule('profile.16 == "divers"')

        rule.getComponent(TemplateFormulaInput).vm.$emit('update:modelValue', '   ')
        await rule.get('[data-testid="check-rule"]').setValue('text')

        expect(rule.emitted('update:condition')).toEqual([[null]])
        expect(rule.findComponent(PlaceholderTextInput).exists()).toBe(true)
    })
})
