/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it} from 'vitest'
import type {ProfileField} from '@/api/generated/schema'
import ValueCell from './ValueCell.vue'

function cell(fieldType: string, problem?: string) {
    const field = {id: 1, name: 'Schuhgröße', fieldType, config: {}} as unknown as ProfileField
    return mountSuspended(ValueCell, {props: {field, memberName: 'Tim Berger', changed: false, modelValue: '38', problem}})
}

describe('ValueCell', () => {
    it.each(['TEXT', 'NUMBER', 'DATE'])('names a %s box after the field and the member', async type => {
        const wrapper = await cell(type)

        expect(wrapper.get('input').attributes('aria-label')).toBe('Schuhgröße von Tim Berger')
    })

    it('hands on what is typed', async () => {
        const wrapper = await cell('TEXT')

        await wrapper.get('input').setValue('39')

        expect(wrapper.emitted('update:modelValue')).toEqual([['39']])
    })

    it.each([['', ''], ['1', 'true'], ['false', 'false']])('shows a yes or no stored as "%s" as "%s"', async (stored, shown) => {
        const wrapper = await cell('BOOLEAN')
        await wrapper.setProps({modelValue: stored})

        expect((wrapper.get('select').element as HTMLSelectElement).value).toBe(shown)
    })

    it('shows why a value was turned away', async () => {
        expect((await cell('TEXT')).find('[data-testid="value-problem"]').exists()).toBe(false)
        expect((await cell('TEXT', 'Passt nicht')).get('[data-testid="value-problem"]').text()).toBe('Passt nicht')
    })
})
