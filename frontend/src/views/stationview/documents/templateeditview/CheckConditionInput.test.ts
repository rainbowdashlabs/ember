/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import CheckConditionInput from './CheckConditionInput.vue'

/** The condition that ticks a check: typed as a formula, and none where it is emptied. */
describe('CheckConditionInput', () => {
    it('takes a typed condition and none where only blanks are left', async () => {
        const input = await mountSuspended(CheckConditionInput, {props: {modelValue: null}})
        const text = input.find('[data-testid="check-condition"]')

        expect(input.text()).toContain('Bedingung')
        await text.setValue('profile.16 == "divers"')
        await text.setValue('   ')

        expect(input.emitted('update:modelValue')).toEqual([['profile.16 == "divers"'], [null]])
    })
})
