/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, CategoryDirection, InvoiceStatus, type InvoiceView, type ReadableAccount} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createInvoiceView} from '@/test/mocks/factories'
import InvoiceDetailView from './InvoiceDetailView.vue'

const api = vi.hoisted(() => ({
    getInvoice: vi.fn(),
    listReadableAccounts: vi.fn(),
    listCategories: vi.fn(),
    listCounterparties: vi.fn(async () => []),
    updateInvoice: vi.fn(),
    approveInvoice: vi.fn(),
    setInvoiceCancelled: vi.fn(),
    removeInvoice: vi.fn(async () => {}),
    getInvoiceFile: vi.fn(),
    getFinanceSettings: vi.fn(async () => ({yearStartMonth: 1})),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))
vi.mock('@/composables/useAuthImage', async () => {
    const {ref} = await import('vue')
    return {useAuthImage: () => ({src: ref(null), loading: ref(false), failed: ref(false)})}
})
vi.mock('vue-router', async original => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: {id: '7'}}),
    useRouter: () => ({push: vi.fn()}),
}))

const ACCOUNT = createFinanceAccount({id: 5, name: 'Girokonto'})
const GEAR = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(invoice: InvoiceView, access: AccountAccess): Promise<VueWrapper> {
    api.getInvoice.mockResolvedValue(invoice)
    api.listReadableAccounts.mockResolvedValue([{account: ACCOUNT, access}] satisfies ReadableAccount[])
    view = await mountSuspended(InvoiceDetailView)
    await flushPromises()
    return view
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listCategories.mockResolvedValue([GEAR])
    api.updateInvoice.mockImplementation(async (_id: number, request: object) => createInvoiceView({id: 7, ...request}))
    api.approveInvoice.mockResolvedValue(createInvoiceView({id: 7, status: InvoiceStatus.OPEN}))
})

describe('the invoice page', () => {
    it('lets an invoice out of the inbox only once it names an account, an amount and a category', async () => {
        const wrapper = await page(createInvoiceView({id: 7}), AccountAccess.BOOKKEEPER)
        const approve = () => wrapper.get('[data-testid="finance-invoice-approve"]')

        expect(approve().attributes('disabled')).toBeDefined()
        expect(wrapper.find('[data-testid="finance-invoice-incomplete"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-invoice-account"]').setValue('5')
        await wrapper.get('[data-testid="finance-invoice-category"]').setValue('2')
        await wrapper.get('[data-testid="finance-invoice-amount"]').setValue('119')
        expect(approve().attributes('disabled')).toBeUndefined()

        await approve().trigger('click')
        await flushPromises()
        expect(api.updateInvoice).toHaveBeenCalledWith(7, expect.objectContaining({accountId: 5, categoryId: 2, amountCents: 11900}))
        expect(api.approveInvoice).toHaveBeenCalledWith(7)
    })

    it('suggests the VAT from the gross amount and the rate, and saves what is typed over it', async () => {
        const wrapper = await page(createInvoiceView({id: 7}), AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-invoice-amount"]').setValue('119')
        await wrapper.get('[data-testid="finance-invoice-vat-rate"]').setValue('19')

        expect((wrapper.get('[data-testid="finance-invoice-vat"]').element as HTMLInputElement).value).toBe('19,00')
        await wrapper.get('[data-testid="finance-invoice-vat"]').setValue('18,99')
        await wrapper.get('[data-testid="finance-invoice-save"]').trigger('click')
        await flushPromises()

        expect(api.updateInvoice).toHaveBeenCalledWith(7, expect.objectContaining({amountCents: 11900, vatRatePermille: 190, vatCents: 1899}))
    })

    it('shows an invoice to a reader of its account without anything to change', async () => {
        const wrapper = await page(createInvoiceView({id: 7, status: InvoiceStatus.OPEN, accountId: 5, amountCents: 5000, counterpartyName: 'Müller'}), AccountAccess.VIEWER)

        expect(wrapper.find('[data-testid="finance-invoice-facts"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-invoice-fact-account"]').text()).toBe('Girokonto')
        expect(wrapper.find('[data-testid="finance-invoice-save"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-invoice-amount"]').exists()).toBe(false)
    })

    it('offers no archived account but the one the invoice already has', async () => {
        api.getInvoice.mockResolvedValue(createInvoiceView({id: 7}))
        api.listReadableAccounts.mockResolvedValue([
            {account: ACCOUNT, access: AccountAccess.BOOKKEEPER},
            {account: createFinanceAccount({id: 6, name: 'Altes Konto', archived: true}), access: AccountAccess.BOOKKEEPER},
        ] satisfies ReadableAccount[])
        view = await mountSuspended(InvoiceDetailView)
        await flushPromises()

        const offered = view.get('[data-testid="finance-invoice-account"]').findAll('option').map(option => option.text())
        expect(offered).toEqual(['Noch kein Konto', 'Girokonto'])
    })

    it('reads the invoice again when it moved on before a save', async () => {
        const wrapper = await page(createInvoiceView({id: 7}), AccountAccess.BOOKKEEPER)
        api.updateInvoice.mockRejectedValueOnce({response: {status: 409, data: {code: 'FI-067'}}})
        api.getInvoice.mockResolvedValueOnce(createInvoiceView({id: 7, status: InvoiceStatus.PAID, accountId: 5}))
        await wrapper.get('[data-testid="finance-invoice-save"]').trigger('click')
        await flushPromises()

        expect(api.getInvoice).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[data-testid="finance-invoice-facts"]').exists()).toBe(true)
        expect(wrapper.text()).toContain('Bezahlt')
    })
})
