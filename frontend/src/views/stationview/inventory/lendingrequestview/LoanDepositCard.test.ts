/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {LendingStatus, type LoanDeposit} from '@/api/generated/schema'
import LoanDepositCard from './LoanDepositCard.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({setDepositReceived: vi.fn(), settleDeposit: vi.fn()}))
vi.mock('@/api/lending', () => api)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function deposit(overrides: Partial<LoanDeposit> = {}): LoanDeposit {
    return {requestId: 7, cents: 5000, receivedAt: null, returnedCents: null, keptCents: null, note: null, ...overrides}
}

function card(status: LendingStatus, given: LoanDeposit) {
    return mount(LoanDepositCard, {props: {requestId: 7, status, deposit: given}, global: {plugins: [i18n]}})
}

describe('LoanDepositCard', () => {
    beforeEach(() => {
        api.setDepositReceived.mockReset()
        api.settleDeposit.mockReset()
    })

    it('takes an open deposit in while the loan is agreed, and offers no settling before', async () => {
        api.setDepositReceived.mockResolvedValue(deposit({receivedAt: '2030-07-12T08:00:00Z'}))
        const wrapper = card(LendingStatus.APPROVED, deposit())

        expect(wrapper.find('[data-testid="loan-deposit-open"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="loan-deposit-settle"]').exists()).toBe(false)
        await wrapper.get('[data-testid="loan-deposit-receive"]').trigger('click')
        await flushPromises()

        expect(api.setDepositReceived).toHaveBeenCalledWith(7, true)
        expect(wrapper.find('[data-testid="loan-deposit-held"]').exists()).toBe(true)
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('keeps a part with a reason at the return and points out when the invoice does not carry it', async () => {
        api.settleDeposit.mockResolvedValue({
            deposit: deposit({receivedAt: '2030-07-12T08:00:00Z', returnedCents: 3500, keptCents: 1500, note: 'Riss'}),
            keptNotCharged: true,
        })
        const wrapper = card(LendingStatus.RETURNED, deposit({receivedAt: '2030-07-12T08:00:00Z'}))

        await wrapper.get('[data-testid="loan-deposit-settle"]').trigger('click')
        expect(wrapper.get('[data-testid="loan-deposit-keep"]').attributes('disabled')).toBeDefined()
        await wrapper.get('[data-testid="loan-deposit-kept"]').setValue('15')
        await wrapper.get('[data-testid="loan-deposit-reason"]').setValue('Riss')
        await wrapper.get('[data-testid="loan-deposit-keep"]').trigger('click')
        await flushPromises()

        expect(api.settleDeposit).toHaveBeenCalledWith(7, 1500, 'Riss')
        expect(wrapper.find('[data-testid="loan-deposit-settled"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="loan-deposit-not-charged"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="loan-deposit-receive"]').exists()).toBe(false)
    })

    it('gives a held deposit back whole', async () => {
        api.settleDeposit.mockResolvedValue({
            deposit: deposit({receivedAt: '2030-07-12T08:00:00Z', returnedCents: 5000, keptCents: 0}),
            keptNotCharged: false,
        })
        const wrapper = card(LendingStatus.LENT, deposit({receivedAt: '2030-07-12T08:00:00Z'}))

        await wrapper.get('[data-testid="loan-deposit-settle"]').trigger('click')
        await wrapper.get('[data-testid="loan-deposit-return-all"]').trigger('click')
        await flushPromises()

        expect(api.settleDeposit).toHaveBeenCalledWith(7, 0, '')
        expect(wrapper.find('[data-testid="loan-deposit-not-charged"]').exists()).toBe(false)
    })
})
