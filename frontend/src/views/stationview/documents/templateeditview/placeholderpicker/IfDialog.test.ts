/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import IfDialog from './IfDialog.vue'
import PlaceholderTextInput from './PlaceholderTextInput.vue'
import TemplateFormulaInput from './TemplateFormulaInput.vue'

async function mountDialog(source: string | null) {
    return mountSuspended(IfDialog, {
        props: {modelValue: true, placeholders: [], legal: false, source},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
}

/** A text a condition picks: its condition as a formula, its texts as texts with placeholders. */
describe('IfDialog', () => {
    it('opens an if with its condition, and its texts as texts where they are texts', async () => {
        const dialog = await mountDialog('profile.16 == "weiblich", concat("Frau ", member.lastName), age(member.birthDate) + 1')

        expect(dialog.findAllComponents(TemplateFormulaInput).map(input => input.props('modelValue')))
            .toEqual(['profile.16 == "weiblich"', 'age(member.birthDate) + 1'])
        expect(dialog.findAllComponents(PlaceholderTextInput).map(input => input.props('modelValue')))
            .toEqual(['Frau {{member.lastName}}'])
    })

    it('opens a part that is a function as a formula, where it can be edited', async () => {
        const dialog = await mountDialog('a, age(member.birthDate), if(b, "x")')

        expect(dialog.findAllComponents(TemplateFormulaInput).map(input => input.props('modelValue')))
            .toEqual(['a', 'age(member.birthDate)', 'if(b, "x")'])
    })

    it('saves the if written from its parts, without an otherwise where that is empty', async () => {
        const dialog = await mountDialog(null)

        dialog.getComponent(TemplateFormulaInput).vm.$emit('update:modelValue', 'member.age >= 18')
        dialog.findAllComponents(PlaceholderTextInput)[0]!.vm.$emit('update:modelValue', 'Hallo {{member.firstName}}')
        await dialog.vm.$nextTick()
        await dialog.get('[data-testid="if-save"]').trigger('click')

        expect(dialog.emitted('save')).toEqual([['if(member.age >= 18, concat("Hallo ", member.firstName))']])
    })

    it('saves nothing while the condition is empty or cannot be read', async () => {
        const dialog = await mountDialog(null)
        expect(dialog.get('[data-testid="if-save"]').attributes('disabled')).toBeDefined()

        dialog.getComponent(TemplateFormulaInput).vm.$emit('update:modelValue', 'member.age >= ')
        await dialog.vm.$nextTick()
        expect(dialog.get('[data-testid="if-save"]').attributes('disabled')).toBeDefined()
    })
})
