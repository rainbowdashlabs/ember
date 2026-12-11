/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {DuesStatus, type FinanceOwnDues} from '@/api/generated/schema'
import {createFinanceDuesEntry} from '@/test/mocks/factories'
import PaymentRequirementCards from './PaymentRequirementCards.vue'

const api = vi.hoisted(() => ({
    reportDuesPaid: vi.fn(async () => ({})),
    ownDuesPaymentCodePath: (id: number) => `/finance/dues/entries/${id}/payment-code`,
}))
vi.mock('@/api/finance', () => api)

function own(id: number, overrides: Partial<FinanceOwnDues> = {}): FinanceOwnDues {
    return {entry: createFinanceDuesEntry({id, status: DuesStatus.OPEN, planName: `Beitrag ${id}`, memberName: 'Lukas Frank'}),
        iban: 'DE89370400440532013000', bic: null, payee: 'Förderverein', purpose: `Zweck ${id}`, invoice: null, mayRaise: false,
        minimumCents: 0, ward: false, ...overrides}
}

/** The open payments on the tasks page: where to pay each, and reporting one as paid. */
describe('PaymentRequirementCards', () => {
    it('shows each payment with where to pay it, names a ward, and reports one as paid', async () => {
        const reported = vi.fn()
        const cards = await mountSuspended(PaymentRequirementCards, {
            props: {payments: [own(1), own(2, {ward: true})], onReported: reported},
        })

        expect(cards.find('[data-testid="requirement-payment-transfer-1"]').exists()).toBe(true)
        expect(cards.get('[data-testid="requirement-payment-1"]').text()).not.toContain('Lukas Frank')
        expect(cards.get('[data-testid="requirement-payment-2"]').text()).toContain('Lukas Frank')

        await cards.get('[data-testid="requirement-payment-done-2"]').trigger('click')
        await flushPromises()

        expect(api.reportDuesPaid).toHaveBeenCalledWith(2, true)
        expect(reported).toHaveBeenCalledOnce()
    })

    it('offers no payment code and no transfer lines where the account keeps no IBAN', async () => {
        const cards = await mountSuspended(PaymentRequirementCards, {
            props: {payments: [own(3, {iban: null})], onReported: vi.fn()},
        })

        expect(cards.find('[data-testid="requirement-payment-code-3"]').exists()).toBe(false)
        expect(cards.find('[data-testid="requirement-payment-transfer-3"]').exists()).toBe(false)
        expect(cards.find('[data-testid="requirement-payment-done-3"]').exists()).toBe(true)
    })
})
