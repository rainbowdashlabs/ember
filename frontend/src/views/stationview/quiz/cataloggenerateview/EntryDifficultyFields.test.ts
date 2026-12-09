/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import EntryDifficultyFields from './EntryDifficultyFields.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

/** An entry narrows the catalog's range and sends nothing of its own while it keeps the whole range. */
describe('EntryDifficultyFields', () => {
    it('narrows the catalog range and sends no range for the whole of it', async () => {
        const view = mount(EntryDifficultyFields, {
            props: {
                catalogRange: {min: 3, max: 6},
                modelValue: {min: null, max: null},
                'onUpdate:modelValue': (value: unknown) => view.setProps({modelValue: value as {min: number; max: number}}),
            },
        })

        expect(view.findAll('[data-testid="entry-difficulty-from"] option').map(option => option.text())).toEqual(['3', '4', '5', '6'])
        await view.get('[data-testid="entry-difficulty-to"]').setValue('4')
        expect(view.props('modelValue')).toEqual({min: 3, max: 4})
        await view.get('[data-testid="entry-difficulty-to"]').setValue('6')
        expect(view.props('modelValue')).toEqual({min: null, max: null})
    })

    it('offers nothing for a catalog of one level or none', () => {
        const view = mount(EntryDifficultyFields, {props: {catalogRange: {min: 4, max: 4}, modelValue: {min: null, max: null}}})
        expect(view.find('[data-testid="entry-difficulty"]').exists()).toBe(false)
    })
})
