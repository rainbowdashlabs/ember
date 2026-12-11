/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, describe, expect, it, vi} from 'vitest'
import LoanDaysFields from './LoanDaysFields.vue'

enableAutoUnmount(afterEach)

const terms = vi.hoisted(() => ({getLendingSettings: vi.fn()}))
vi.mock('@/api/lendingTerms', () => terms)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

async function fields(dateFrom: string) {
    const wrapper = mount(LoanDaysFields, {props: {dateFrom, dateTo: '', occasion: ''}, global: {plugins: [i18n]}})
    await flushPromises()
    return wrapper
}

/** A loan a manager enters runs no longer than a loan of the station lasts. */
describe('LoanDaysFields', () => {
    it('caps the last day at the station\'s longest period and shows it', async () => {
        terms.getLendingSettings.mockResolvedValue({longestDays: 5})
        const bounded = await fields('2030-06-12')
        expect(bounded.get('[data-testid="loan-draft-to"]').attributes('max')).toBe('2030-06-16')
        expect(bounded.find('[data-testid="loan-draft-longest"]').exists()).toBe(true)

        expect((await fields('')).get('[data-testid="loan-draft-to"]').attributes('max')).toBeUndefined()
    })

    it('leaves the last day free where the period cannot be read', async () => {
        terms.getLendingSettings.mockRejectedValue(new Error('down'))
        const free = await fields('2030-06-12')
        expect(free.get('[data-testid="loan-draft-to"]').attributes('max')).toBeUndefined()
        expect(free.find('[data-testid="loan-draft-longest"]').exists()).toBe(false)
    })
})
