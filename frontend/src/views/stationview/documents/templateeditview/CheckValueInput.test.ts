/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {PlaceholderCategory} from '@/api/generated/schema'
import {placeholderOf} from './placeholderpicker/fixtures'
import CheckValueInput from './CheckValueInput.vue'

const GENDER = placeholderOf('profile.16', PlaceholderCategory.MEMBER, ['Mitglied', 'Profil', 'Geschlecht'],
    {values: ['weiblich', 'männlich', 'divers']})

async function mountInput(text: string, modelValue: string | null = null) {
    return mountSuspended(CheckValueInput, {props: {modelValue, text, placeholders: [GENDER]}})
}

/** The value a check compares with: picked from the answers of a choice, typed for anything else. */
describe('CheckValueInput', () => {
    it('offers the answers of a choice and an empty choice that keeps the rule as it is', async () => {
        const input = await mountInput('{{profile.16}}')
        const options = input.findAll('[data-testid="check-value-select"] option').map(option => option.text())

        expect(input.text()).toContain('gleich')
        expect(options).toEqual(['nicht gesetzt', 'weiblich', 'männlich', 'divers'])
        expect(input.find('[data-testid="check-value-text"]').exists()).toBe(false)
    })

    it('sets the answer picked and none for the empty choice', async () => {
        const input = await mountInput('{{profile.16}}', 'divers')
        const select = input.find('[data-testid="check-value-select"]')

        await select.setValue('männlich')
        await select.setValue('')

        expect(input.emitted('update:modelValue')).toEqual([['männlich'], [null]])
    })

    it('keeps offering a value the answers no longer hold', async () => {
        const input = await mountInput('{{profile.16}}', 'unbekannt')
        const options = input.findAll('[data-testid="check-value-select"] option').map(option => option.text())

        expect(options).toContain('unbekannt')
    })

    it('takes a typed value for any other text, and none where it is emptied', async () => {
        const input = await mountInput('{{member.firstName}}')
        const text = input.find('[data-testid="check-value-text"]')

        expect(input.find('[data-testid="check-value-select"]').exists()).toBe(false)
        await text.setValue('Ja')
        await text.setValue('')

        expect(input.emitted('update:modelValue')).toEqual([['Ja'], [null]])
    })
})
