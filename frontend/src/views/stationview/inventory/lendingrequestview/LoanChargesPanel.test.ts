/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {ChargesView} from '@/api/generated/schema'
import InvoicePositionsField from '@/views/stationview/finance/invoicesview/InvoicePositionsField.vue'
import LoanChargesPanel from './LoanChargesPanel.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({getLoanCharges: vi.fn(), saveLoanCharges: vi.fn(), saveBillingAddress: vi.fn()}))
vi.mock('@/api/loanCharges', () => api)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function viewWith(overrides: Partial<ChargesView> = {}): ChargesView {
    return {
        charges: [{text: '2 × Zelt', quantity: 3, unit: 'Tage', unitPriceCents: 3000, vatRate: 0}],
        vat: [], netCents: 9000, vatCents: 0, grossCents: 9000, estimateCents: 8000, vatLiable: false, editable: true, guestLoan: true,
        billingAddress: 'Erika Gast\nWeg 1',
        ...overrides,
    }
}

async function panel() {
    const wrapper = mount(LoanChargesPanel, {
        props: {requestId: 9},
        global: {plugins: [i18n], stubs: {'font-awesome-icon': true, InvoicePositionsField: true}},
    })
    await flushPromises()
    return wrapper
}

/** The charges of a loan are kept as an invoice's positions, beside the price shown when asking and the billing address. */
describe('LoanChargesPanel', () => {
    beforeEach(() => {
        api.getLoanCharges.mockReset().mockResolvedValue(viewWith())
        api.saveLoanCharges.mockReset().mockResolvedValue(viewWith())
        api.saveBillingAddress.mockReset().mockResolvedValue(viewWith())
    })

    it('loads the charges as positions and saves them as the server takes positions', async () => {
        const wrapper = await panel()
        const field = wrapper.findComponent(InvoicePositionsField)
        expect(field.props('modelValue')).toEqual([
            {key: 1, text: '2 × Zelt', quantity: '3', unit: 'Tage', unitPriceCents: 3000, vatRate: 0},
        ])
        expect(wrapper.get('[data-testid="loan-charges-estimate"]').text()).toContain('loanCharges.estimate')

        await wrapper.get('[data-testid="loan-charges-save"]').trigger('click')
        await flushPromises()

        expect(api.saveLoanCharges).toHaveBeenCalledWith(9, [
            {text: '2 × Zelt', quantity: 3, unit: 'Tage', unitPriceCents: 3000, vatRate: 0},
        ])
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('starts the first charge on demand and drops a row left blank', async () => {
        api.getLoanCharges.mockResolvedValue(viewWith({charges: [], estimateCents: null}))
        const wrapper = await panel()
        expect(wrapper.find('[data-testid="loan-charges-none"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="loan-charges-estimate"]').exists()).toBe(false)

        await wrapper.get('[data-testid="loan-charges-start"]').trigger('click')
        await wrapper.get('[data-testid="loan-charges-save"]').trigger('click')
        await flushPromises()

        expect(api.saveLoanCharges).toHaveBeenCalledWith(9, [])
    })

    it('saves the billing address on its own', async () => {
        const wrapper = await panel()
        await wrapper.get('textarea[data-testid="loan-charges-address"]').setValue('Erika Gast\nGartenweg 3')
        await wrapper.get('[data-testid="loan-charges-address-save"]').trigger('click')
        await flushPromises()

        expect(api.saveBillingAddress).toHaveBeenCalledWith(9, 'Erika Gast\nGartenweg 3')
    })

    it('leaves the billing address out of a member\'s loan', async () => {
        api.getLoanCharges.mockResolvedValue(viewWith({guestLoan: false, billingAddress: null}))
        const wrapper = await panel()

        expect(wrapper.find('[data-testid="loan-charges-address"]').exists()).toBe(false)
    })

    it('shows fixed charges without editing once an invoice is issued', async () => {
        api.getLoanCharges.mockResolvedValue(viewWith({editable: false}))
        const wrapper = await panel()

        expect(wrapper.find('[data-testid="loan-charges-fixed"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="loan-charges-save"]').exists()).toBe(false)
    })
})
