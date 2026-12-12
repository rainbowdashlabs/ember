/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import FormulaInput from './FormulaInput.vue'

/**
 * The completion behind the scoring formula, which is the only place the field names are written out by hand,
 * and the mark that shows a mistake while it is typed.
 */
async function mountInput(value = '') {
    const wrapper = await mountSuspended(FormulaInput, {
        props: {
            modelValue: value,
            'onUpdate:modelValue': (next: string) => wrapper.setProps({modelValue: next}),
            fields: [
                {name: 'Alter', type: 'NUMBER'},
                {name: 'Erfahrung', type: 'CHOICE', values: ['Anfänger', 'fortgeschritten']},
            ],
        },
    })
    return wrapper
}

async function type(wrapper: Awaited<ReturnType<typeof mountInput>>, text: string) {
    const input = wrapper.get('input')
    const element = input.element as HTMLInputElement
    element.value = text
    element.setSelectionRange(text.length, text.length)
    await input.trigger('input')
}

function offered(wrapper: Awaited<ReturnType<typeof mountInput>>) {
    return wrapper.findAll('[data-testid="formula-suggestions"] button').map(button => button.text())
}

describe('FormulaInput', () => {
    it('offers every field and the waiting times as soon as the bracket is opened', async () => {
        const wrapper = await mountInput()

        await type(wrapper, '[')

        expect(offered(wrapper).join(' ')).toContain('[Alter]')
        expect(offered(wrapper).join(' ')).toContain('[Erfahrung]')
        expect(offered(wrapper).join(' ')).toContain('[wartezeit_monate]')
    })

    it('narrows to what is being typed', async () => {
        const wrapper = await mountInput()

        await type(wrapper, 'age([Alt')

        expect(offered(wrapper).join(' ')).toContain('[Alter]')
        expect(offered(wrapper).join(' ')).not.toContain('[Erfahrung]')
    })

    it('offers the functions for a word outside a bracket, and no field', async () => {
        const wrapper = await mountInput()

        await type(wrapper, 'ag')

        expect(offered(wrapper).join(' ')).toContain('age(Datum)')
        expect(offered(wrapper).join(' ')).not.toContain('[Alter]')
    })

    it('closes the bracket when a field is taken', async () => {
        const wrapper = await mountInput()
        await type(wrapper, '[Alt')

        await wrapper.get('[data-testid="formula-suggestions"] button').trigger('mousedown')

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['[Alter]'])
    })

    it('offers the answers of a field after a comparison and puts one in quoted', async () => {
        const wrapper = await mountInput()
        await type(wrapper, '[Erfahrung] == "fort')

        expect(wrapper.findAll('[data-testid="formula-suggestions"] .font-mono').map(entry => entry.text())).toEqual(['fortgeschritten'])
        await wrapper.get('[data-testid="formula-suggestions"] button').trigger('mousedown')

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual(['[Erfahrung] == "fortgeschritten"'])
    })

    it('marks a formula that cannot be read, and nothing for one that can', async () => {
        const wrapper = await mountInput('[Alter] * (2')
        expect(wrapper.get('[data-testid="formula-problem"]').text()).toContain('Klammer')

        await wrapper.setProps({modelValue: '[Alter] * 2'})
        expect(wrapper.find('[data-testid="formula-problem"]').exists()).toBe(false)
    })
})
