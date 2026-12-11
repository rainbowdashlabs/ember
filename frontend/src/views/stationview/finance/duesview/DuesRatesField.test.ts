/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, describe, expect, it} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {reactive} from 'vue'
import {duesRateDraft} from '@/components/finance/dues'
import DuesRatesField from './DuesRatesField.vue'

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

/** The rows of different amounts each keep their own field. */
describe('DuesRatesField', () => {
    it('leaves the next row showing its own empty amount when a row with text that is no amount is removed', async () => {
        const rates = reactive([duesRateDraft(1, {groupId: 1, amountCents: 2400}), duesRateDraft(2, {tagId: 7})])
        view = await mountFinancePage(DuesRatesField, {props: {modelValue: rates, groups: [], tags: []}})

        await view.get('[data-testid="finance-dues-rate-0"] [data-testid="finance-dues-rate-amount"]').setValue('abc')
        await view.get('[data-testid="finance-dues-rate-0"] button[aria-label="Betrag entfernen"]').trigger('click')
        await flushPromises()

        expect(rates).toHaveLength(1)
        expect(rates[0]?.tagId).toBe(7)
        const amount = view.get('[data-testid="finance-dues-rate-0"] [data-testid="finance-dues-rate-amount"]').element as HTMLInputElement
        expect(amount.value).toBe('')
    })
})
