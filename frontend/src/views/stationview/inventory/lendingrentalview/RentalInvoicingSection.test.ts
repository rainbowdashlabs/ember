/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {InvoicingView} from '@/api/generated/schema'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import RentalInvoicingSection from './RentalInvoicingSection.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getLendingInvoicing: vi.fn(),
    saveLendingInvoicing: vi.fn(),
    clearLendingInvoicing: vi.fn(),
}))
vi.mock('@/api/lendingRental', () => api)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const funds = [
    {accountId: 4, accountName: 'Giro', fundId: 7, fundName: 'Giro'},
    {accountId: 4, accountName: 'Giro', fundId: 8, fundName: 'Jugend'},
]
const categories = [{id: 9, name: 'Vermietung'}]

function viewWith(setting: InvoicingView['setting'], offered = funds): InvoicingView {
    return {setting, funds: offered, categories}
}

async function section() {
    const wrapper = mount(RentalInvoicingSection, {
        global: {plugins: [i18n], stubs: {'font-awesome-icon': true, Modal: true}},
    })
    await flushPromises()
    return wrapper
}

/** The invoicing of loans is set from the funds the reader keeps the books of, and stopped by anyone who manages lending. */
describe('RentalInvoicingSection', () => {
    beforeEach(() => {
        api.getLendingInvoicing.mockReset().mockResolvedValue(viewWith(null))
        api.saveLendingInvoicing.mockReset().mockResolvedValue(viewWith(null))
        api.clearLendingInvoicing.mockReset().mockResolvedValue(viewWith(null))
    })

    it('saves the chosen fund with its account and the category', async () => {
        const wrapper = await section()
        expect(wrapper.find('[data-testid="rental-invoicing-none"]').exists()).toBe(true)

        await wrapper.get('[data-testid="rental-invoicing-fund"]').setValue('8')
        await wrapper.get('[data-testid="rental-invoicing-category"]').setValue('9')
        await wrapper.get('[data-testid="rental-invoicing-save"]').trigger('click')
        await flushPromises()

        expect(api.saveLendingInvoicing).toHaveBeenCalledWith({accountId: 4, fundId: 8, categoryId: 9})
    })

    it('shows a setting the reader cannot read without its names and lets them stop it after asking', async () => {
        api.getLendingInvoicing.mockResolvedValue(viewWith({
            accountId: 4, accountName: null, fundId: 8, fundName: null, categoryId: 9, categoryName: null,
            holderName: 'Jugendfeuerwehr', vatLiable: false, keptByYou: false,
        }, []))
        const wrapper = await section()

        expect(wrapper.get('[data-testid="rental-invoicing-current"]').text()).toContain('lendingRental.invoicingSetUpNoVat')
        expect(wrapper.find('[data-testid="rental-invoicing-save"]').exists()).toBe(false)
        await wrapper.get('[data-testid="rental-invoicing-stop"]').trigger('click')
        await flushPromises()
        expect(api.clearLendingInvoicing).not.toHaveBeenCalled()
        const confirm = wrapper.findComponent(ConfirmDeleteModal)
        expect(confirm.props('modelValue')).toBe(true)
        confirm.vm.$emit('confirm')
        await flushPromises()

        expect(api.clearLendingInvoicing).toHaveBeenCalled()
        expect(wrapper.find('[data-testid="rental-invoicing-none"]').exists()).toBe(true)
    })
})
