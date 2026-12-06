/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {FinanceExpectedPayment} from '@/api/generated/schema'
import ExpectedPayments from './ExpectedPayments.vue'

const api = vi.hoisted(() => ({
    listExpectedPayments: vi.fn(),
    undoExpectedPayment: vi.fn(async () => undefined),
}))

vi.mock('@/api/finance', () => api)

function expected(overrides: Partial<FinanceExpectedPayment> = {}): FinanceExpectedPayment {
    return {
        id: 5, partnerId: 2, partnerStationUid: 'st-2', partnerName: 'Jugendfeuerwehr', accountId: 4, fundId: 9, categoryId: 3,
        remotePlanId: 11, remoteEntryId: 21, planName: 'Zeltlager', reference: 'B7K3F9Q', amountCents: 4000, purpose: 'B7K3F9Q Zeltlager',
        open: true, paidCents: 4000, bookingIds: [31], ...overrides,
    }
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

/** The dues partner stations collect on an account, as the account page lists them. */
describe('ExpectedPayments', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listExpectedPayments.mockResolvedValue([expected()])
    })

    it('shows the reference with how far it is paid, and lets a keeper take a booking back', async () => {
        const changed = vi.fn()
        view = await mountSuspended(ExpectedPayments, {
            props: {accountId: 4, keepsBooks: true, onChanged: changed},
            global: {stubs: {ConfirmDeleteModal: {props: ['modelValue'], emits: ['confirm'], template: '<button v-if="modelValue" data-testid="confirm" @click="$emit(\'confirm\')"/>'}}},
        })
        await flushPromises()

        expect(view.get('[data-testid="finance-expected-5"]').text()).toContain('B7K3F9Q')
        await view.get('[data-testid="finance-expected-undo-5-31"]').trigger('click')
        await view.get('[data-testid="confirm"]').trigger('click')
        await flushPromises()

        expect(api.undoExpectedPayment).toHaveBeenCalledWith(4, 5, 31)
        expect(changed).toHaveBeenCalled()
    })

    it('offers no undo to a reader and shows nothing where nothing is expected', async () => {
        view = await mountSuspended(ExpectedPayments, {props: {accountId: 4, keepsBooks: false}})
        await flushPromises()
        expect(view.find('[data-testid="finance-expected-undo-5-31"]').exists()).toBe(false)
        view.unmount()

        api.listExpectedPayments.mockResolvedValue([])
        view = await mountSuspended(ExpectedPayments, {props: {accountId: 4, keepsBooks: false}})
        await flushPromises()
        expect(view.find('[data-testid="finance-account-expected"]').exists()).toBe(false)
    })
})
