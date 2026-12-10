/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountFinancePage} from '@/test/finance'
import {CategoryDirection, type FinanceInvoiceHolder} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createFinanceFund} from '@/test/mocks/factories'
import IssueInvoiceDialog from './IssueInvoiceDialog.vue'
import {NO_REACH} from '@/components/finance/reach'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async (accountId: number) => [createFinanceFund({id: 5, accountId, holderId: 1})]),
    listInvoiceHolders: vi.fn(async (): Promise<FinanceInvoiceHolder[]> => []),
    issueFinanceInvoice: vi.fn(async () => ({})),
}))
vi.mock('@/api/finance', () => api)
vi.mock('@/api/financeFederation', () => ({listReachedPartnerAccounts: vi.fn(async () => [])}))
vi.mock('@/api/documentTemplates', () => ({financeTemplatesInUse: vi.fn(async () => [])}))
vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => false, isModuleEnabled: () => true}),
}))

const GIRO = createFinanceAccount({id: 1, name: 'Girokonto', holderId: 1})
const LIABLE: FinanceInvoiceHolder = {id: 1, name: 'Förderverein', vatLiable: true, vatNote: false}
const NOT_LIABLE: FinanceInvoiceHolder = {id: 1, name: 'Jugendfeuerwehr', vatLiable: false, vatNote: true}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function dialog(holder: FinanceInvoiceHolder): Promise<VueWrapper> {
    api.listInvoiceHolders.mockResolvedValue([holder])
    view = await mountFinancePage(IssueInvoiceDialog, {
        props: {
            modelValue: true,
            reach: NO_REACH,
            accounts: [GIRO],
            categories: [createFinanceCategory({id: 4, name: 'Hallenmiete', direction: CategoryDirection.INCOME})],
            members: [],
            counterparties: [],
            today: '2026-12-07',
            onIssued: vi.fn(),
        },
    })
    await flushPromises()
    return view
}

async function fill(wrapper: VueWrapper, row: number, text: string, quantity: string, price: string) {
    await wrapper.findAll('[data-testid="invoice-position-text"]')[row]!.setValue(text)
    await wrapper.findAll('[data-testid="invoice-position-quantity"]')[row]!.setValue(quantity)
    await wrapper.findAll('[data-testid="invoice-position-price"]')[row]!.setValue(price)
}

beforeEach(() => vi.clearAllMocks())

/** The positions of an invoice being written, with the total the server will issue it at. */
describe('the issue dialog of an invoice', () => {
    it('takes several positions with a rate each for a holder liable to VAT and shows the total live', async () => {
        const wrapper = await dialog(LIABLE)
        await fill(wrapper, 0, 'Saalmiete', '2,5', '40')
        await wrapper.findAll('[data-testid="invoice-position-rate"]')[0]!.setValue('19')
        await wrapper.get('[data-testid="invoice-position-add"]').trigger('click')
        await fill(wrapper, 1, 'Getränke', '1', '10,70')
        await wrapper.findAll('[data-testid="invoice-position-rate"]')[1]!.setValue('7')

        expect(wrapper.get('[data-testid="invoice-totals-net"]').text()).toContain('110,70')
        expect(wrapper.get('[data-testid="invoice-totals-vat-19"]').text()).toContain('19,00')
        expect(wrapper.get('[data-testid="invoice-totals-vat-7"]').text()).toContain('0,75')
        expect(wrapper.get('[data-testid="invoice-totals-gross"]').text()).toContain('130,45')
    })

    it('adds and removes rows, keeping the last one', async () => {
        const wrapper = await dialog(LIABLE)
        expect(wrapper.get('[data-testid="invoice-position-remove"]').attributes('disabled')).toBeDefined()
        await wrapper.get('[data-testid="invoice-position-add"]').trigger('click')
        await wrapper.get('[data-testid="invoice-position-add"]').trigger('click')
        expect(wrapper.findAll('[data-testid="invoice-position-row"]')).toHaveLength(3)

        await wrapper.findAll('[data-testid="invoice-position-remove"]')[1]!.trigger('click')

        expect(wrapper.findAll('[data-testid="invoice-position-row"]')).toHaveLength(2)
    })

    it('offers no rate to a holder not liable to VAT, shows the total alone and issues at 0 %', async () => {
        const wrapper = await dialog(NOT_LIABLE)
        await fill(wrapper, 0, 'Beitrag', '1', '60')

        expect(wrapper.find('[data-testid="invoice-position-rate"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="invoice-totals-net"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="invoice-totals-gross"]').text()).toContain('60,00')
        expect(wrapper.get('[data-testid="invoice-not-liable"]').text()).toContain('Jugendfeuerwehr')
        await wrapper.get('[data-testid="finance-booking-payee-kind"]').setValue('TEXT')
        await wrapper.get('[data-testid="finance-booking-payee-name"]').setValue('Schützenverein')
        await wrapper.get('[data-testid="finance-document-category"]').setValue('4')
        await wrapper.get('[data-testid="finance-document-issue"]').trigger('click')
        await flushPromises()

        expect(api.issueFinanceInvoice).toHaveBeenCalledWith(expect.objectContaining({
            positions: [{text: 'Beitrag', quantity: 1, unit: null, unitPriceCents: 6000, vatRate: 0}],
        }))
    })

    it('holds the invoice back while a holder not liable to VAT has no VAT note', async () => {
        const wrapper = await dialog({...NOT_LIABLE, vatNote: false})
        await fill(wrapper, 0, 'Beitrag', '1', '60')
        await wrapper.get('[data-testid="finance-booking-payee-kind"]').setValue('TEXT')
        await wrapper.get('[data-testid="finance-booking-payee-name"]').setValue('Schützenverein')
        await wrapper.get('[data-testid="finance-document-category"]').setValue('4')

        expect(wrapper.find('[data-testid="invoice-vat-note-missing"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-document-issue"]').attributes('disabled')).toBeDefined()
    })
})
