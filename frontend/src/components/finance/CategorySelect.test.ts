/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it} from 'vitest'
import type {VueWrapper} from '@vue/test-utils'
import {mountFinancePage} from '@/test/finance'
import CategorySelect from './CategorySelect.vue'

const CHOICES = [{id: 3, label: 'Ausrüstung'}, {id: 4, label: 'Ausrüstung / Stiefel'}]

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function select(props: Record<string, unknown>): Promise<VueWrapper> {
    view = await mountFinancePage(CategorySelect, {props: {modelValue: null, choices: CHOICES, testId: 'category', ...props}})
    return view
}

/** The category picker offers the choices with their labels and hands back the picked category as a number. */
describe('CategorySelect', () => {
    it('offers the choices after an empty entry that cannot be picked', async () => {
        const wrapper = await select({})
        const options = wrapper.findAll('option')

        expect(options.map(option => option.text()).slice(1)).toEqual(['Ausrüstung', 'Ausrüstung / Stiefel'])
        expect(options[0]?.attributes('disabled')).toBeDefined()
    })

    it('lets the empty entry be picked where no category is allowed', async () => {
        const wrapper = await select({allowNone: true})

        expect(wrapper.findAll('option')[0]?.attributes('disabled')).toBeUndefined()
    })

    it('hands back the picked category as a number', async () => {
        const wrapper = await select({})

        await wrapper.get('[data-testid="category"]').setValue('4')

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([4])
    })

    it('can be locked', async () => {
        const wrapper = await select({disabled: true})

        expect(wrapper.get('[data-testid="category"]').attributes('disabled')).toBeDefined()
    })
})
