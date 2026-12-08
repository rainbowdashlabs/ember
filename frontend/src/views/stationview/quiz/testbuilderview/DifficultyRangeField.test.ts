/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import DifficultyRangeField from './DifficultyRangeField.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

/** Raising the lower bound above the upper one pulls the upper one along, so the range never turns round. */
describe('DifficultyRangeField', () => {
    it('keeps the bounds in order and opens one again', async () => {
        const field = mount(DifficultyRangeField, {props: {min: null, max: 4}})

        await field.get('[data-testid="source-min-difficulty"] select, select[data-testid="source-min-difficulty"]').setValue('6')
        expect(field.emitted('update:min')?.at(-1)).toEqual([6])
        expect(field.emitted('update:max')?.at(-1)).toEqual([6])

        await field.get('[data-testid="source-max-difficulty"] select, select[data-testid="source-max-difficulty"]').setValue('')
        expect(field.emitted('update:max')?.at(-1)).toEqual([null])
    })
})
