/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {LoanDeposit} from '@/api/generated/schema'
import DepositMark from './DepositMark.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function mark(overrides: Partial<LoanDeposit>) {
    const deposit: LoanDeposit = {requestId: 3, cents: 5000, receivedAt: null, returnedCents: null, keptCents: null, note: null, ...overrides}
    return mount(DepositMark, {props: {deposit}, global: {plugins: [i18n]}})
}

describe('DepositMark', () => {
    it('marks a loan only while its deposit is held', () => {
        expect(mark({}).find('[data-testid="lending-deposit-mark"]').exists()).toBe(false)
        expect(mark({receivedAt: '2030-07-12T08:00:00Z'}).find('[data-testid="lending-deposit-mark"]').exists()).toBe(true)
        expect(mark({receivedAt: '2030-07-12T08:00:00Z', returnedCents: 5000, keptCents: 0})
            .find('[data-testid="lending-deposit-mark"]').exists()).toBe(false)
    })
})
