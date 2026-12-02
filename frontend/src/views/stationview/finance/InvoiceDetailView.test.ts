/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, CategoryDirection, InvoiceStatus, ReadingSource, type Counterparty, type InvoiceView, type ReadableAccount} from '@/api/generated/schema'
import {createCounterparty, createFinanceAccount, createFinanceCategory, createInvoiceView} from '@/test/mocks/factories'
import InvoiceDetailView from './InvoiceDetailView.vue'
import CounterpartyDialog from './addressbookview/CounterpartyDialog.vue'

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
    createCounterparty: vi.fn(),
    updateCounterparty: vi.fn(),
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
    it('shows what was read from the e-invoice, and which values somebody changed since', async () => {
        const reading = {
            source: ReadingSource.E_INVOICE, invoiceNumber: 'RE-2026-0815', invoiceDate: '2026-11-15', dueDate: null,
            amountCents: 11900, vatCents: 1900, vatRatePermille: 190, partyName: 'Müller GmbH',
            iban: 'DE89370400440532013000', bic: null,
        }
        const wrapper = await page(
            createInvoiceView({id: 7, invoiceNumber: 'RE-2026-0815', amountCents: 9900, counterpartyName: 'Müller GmbH'}, {reading}),
            AccountAccess.VIEWER)

        const panel = wrapper.get('[data-testid="finance-invoice-reading"]')
        expect(panel.text()).toContain('Aus der E-Rechnung gelesen')
        expect(wrapper.get('[data-testid="finance-invoice-read-iban"]').text()).toContain('DE89 3704 0044 0532 0130 00')
        expect(wrapper.get('[data-testid="finance-invoice-read-invoiceNumber"]').text()).not.toContain('seitdem geändert')
        expect(wrapper.get('[data-testid="finance-invoice-read-amountCents"]').text()).toContain('seitdem geändert')
    })

    it('offers a bookkeeper to take an unknown IBAN into the address book, and makes the new entry the payee', async () => {
        const reading = {
            source: ReadingSource.PAYMENT_CODE, invoiceNumber: null, invoiceDate: null, dueDate: null, amountCents: 11900,
            vatCents: null, vatRatePermille: null, partyName: 'Müller GmbH', iban: 'DE89370400440532013000', bic: 'COBADEFFXXX',
        }
        const wrapper = await page(createInvoiceView({id: 7, counterpartyName: 'Müller GmbH'}, {reading}), AccountAccess.BOOKKEEPER)

        await wrapper.get('[data-testid="finance-invoice-add-entry"]').trigger('click')
        const dialog = wrapper.findComponent(CounterpartyDialog)
        expect(dialog.props('modelValue')).toBe(true)
        expect(dialog.props('prefill')).toEqual({name: 'Müller GmbH', iban: 'DE89 3704 0044 0532 0130 00', bic: 'COBADEFFXXX'})

        await (dialog.props('onSaved') as (entry: Counterparty) => Promise<void>)(createCounterparty({id: 31, iban: reading.iban}))
        await flushPromises()

        expect(api.updateInvoice).toHaveBeenCalledWith(7, expect.objectContaining({counterpartyId: 31, counterpartyName: null}))
        expect(wrapper.find('[data-testid="finance-invoice-add-entry"]').exists()).toBe(false)
    })

    it('shows that an e-invoice sent as XML is saved rather than shown', async () => {
        const wrapper = await page(createInvoiceView({id: 7}, {mimeType: 'application/xml', fileName: 'xrechnung.xml'}), AccountAccess.VIEWER)

        expect(wrapper.get('[data-testid="finance-invoice-no-preview"]').text()).toContain('E-Rechnung als XML')
        expect(wrapper.find('[data-testid="finance-invoice-download"]').exists()).toBe(true)
    })

    it('shows no reading for a file nothing could be read from', async () => {
        const wrapper = await page(createInvoiceView({id: 7}), AccountAccess.VIEWER)

        expect(wrapper.find('[data-testid="finance-invoice-reading"]').exists()).toBe(false)
    })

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

    it('leaves changing, approving, paying and undoing the reader\'s own receipt to somebody else', async () => {
        const parts = {id: 7, accountId: 5, categoryId: 2, amountCents: 4590}
        const inbox = await page(createInvoiceView(parts, {ownReceipt: true}), AccountAccess.BOOKKEEPER)
        expect(inbox.find('[data-testid="finance-invoice-save"]').exists()).toBe(false)
        expect(inbox.find('[data-testid="finance-invoice-approve"]').exists()).toBe(false)
        expect(inbox.find('[data-testid="finance-invoice-own-receipt"]').exists()).toBe(true)
        inbox.unmount()

        const open = await page(createInvoiceView({...parts, status: InvoiceStatus.OPEN}, {ownReceipt: true}), AccountAccess.BOOKKEEPER)
        expect(open.find('[data-testid="finance-invoice-pay"]').exists()).toBe(false)
        open.unmount()

        const paid = await page(createInvoiceView({...parts, status: InvoiceStatus.PAID, paidOn: '2026-06-12', bookingId: 3}, {ownReceipt: true}),
            AccountAccess.BOOKKEEPER)
        expect(paid.find('[data-testid="finance-payment-undo"]').exists()).toBe(false)
        expect(paid.find('[data-testid="finance-invoice-own-receipt"]').exists()).toBe(true)
        paid.unmount()

        const other = await page(createInvoiceView({...parts, status: InvoiceStatus.PAID, paidOn: '2026-06-12', bookingId: 3}), AccountAccess.BOOKKEEPER)
        expect(other.find('[data-testid="finance-payment-undo"]').exists()).toBe(true)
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
