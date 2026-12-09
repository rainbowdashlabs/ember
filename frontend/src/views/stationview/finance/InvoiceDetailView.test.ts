/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {ClaimAction, AccountAccess, CategoryDirection, InvoiceAction, InvoiceOrigin, InvoiceStatus, InvoiceDirection, ReadingSource, type Counterparty, type FinanceInvoicePosition, type InvoiceView, type ReadableAccount} from '@/api/generated/schema'
import {createCounterparty, createFinanceAccount, createFinanceCategory, createInvoiceView, createFinanceFund} from '@/test/mocks/factories'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import InvoiceDetailView from './InvoiceDetailView.vue'
import CounterpartyDialog from './addressbookview/CounterpartyDialog.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async (accountId: number) => [createFinanceFund({accountId, name: 'Erster Topf'})]),
    listCounterparties: vi.fn(async () => []),
    getFinanceSettings: vi.fn(async () => ({yearStartMonth: 1})),
    createCounterparty: vi.fn(),
    updateCounterparty: vi.fn(),
    invoicePaymentCodePath: (id: number) => `/finance/invoices/${id}/payment-code`,
    matchBudget: vi.fn(async () => ({budget: {budgetId: 4, name: null, categoryName: 'Ausrüstung', year: 2026}})),
    getPaymentCode: vi.fn(async () => new Blob()),
    listInvoicePositions: vi.fn(async (): Promise<FinanceInvoicePosition[]> => []),
    getFinanceDocument: vi.fn(),
    getFinanceDocumentFile: vi.fn(async () => new Blob()),
    listFinanceDocumentMails: vi.fn(async () => []),
    sendFinanceDocument: vi.fn(async () => ({})),
}))

const ledger = vi.hoisted(() => ({
    invoice: vi.fn(),
    updateInvoice: vi.fn(),
    approveInvoice: vi.fn(),
    setInvoiceCancelled: vi.fn(),
    removeInvoice: vi.fn(async () => {}),
    invoiceFile: vi.fn(),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))
vi.mock('@/composables/useAuthImage', async () => {
    const {ref} = await import('vue')
    return {useAuthImage: () => ({src: ref(null), loading: ref(false), failed: ref(false)})}
})
const routing = vi.hoisted(() => ({
    params: {id: '7'} as Record<string, string>,
    router: {push: vi.fn(), back: vi.fn()},
}))
vi.mock('vue-router', async original => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: routing.params}),
    useRouter: () => routing.router,
}))
const federation = vi.hoisted(() => ({
    getFederatedAccount: vi.fn(async () => null),
    getFederatedSettings: vi.fn(async () => ({yearStartMonth: 1, categories: []})),
    listFederatedCounterparties: vi.fn(async () => []),
    listFederatedMembers: vi.fn(async () => []),
    listFederatedMemberBanks: vi.fn(async () => []),
}))
vi.mock('@/api/financeFederation', async original => ({...await original<typeof import('@/api/financeFederation')>(), ...federation}))

const ACCOUNT = createFinanceAccount({id: 5, name: 'Girokonto'})
const GEAR = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})

let view: VueWrapper | null = null

afterEach(() => {
    vi.useRealTimers()
    view?.unmount()
    view = null
    routing.params = {id: '7'}
    window.history.replaceState({}, '')
})

/** Sets the clock to a day at noon, leaving every timer real. */
function onTheDay(day: string) {
    vi.useFakeTimers({toFake: ['Date']})
    vi.setSystemTime(new Date(`${day}T12:00:00Z`))
}

/** What the server offers whoever keeps the books of an invoice's account, by its status. */
function keeperActions(invoice: InvoiceView): InvoiceAction[] {
    if (invoice.ownReceipt) return []
    switch (invoice.invoice.status) {
        case InvoiceStatus.INBOX: return [InvoiceAction.EDIT, InvoiceAction.APPROVE, InvoiceAction.DELETE]
        case InvoiceStatus.OPEN: return [InvoiceAction.EDIT, InvoiceAction.PAY, InvoiceAction.CANCEL, InvoiceAction.DELETE]
        case InvoiceStatus.CANCELLED: return [InvoiceAction.EDIT, InvoiceAction.REOPEN, InvoiceAction.DELETE]
        default: return []
    }
}

async function page(invoice: InvoiceView, access: AccountAccess): Promise<VueWrapper> {
    const offered = access === AccountAccess.BOOKKEEPER && invoice.actions.length === 0 ? keeperActions(invoice) : invoice.actions
    ledger.invoice.mockResolvedValue({...invoice, actions: offered})
    api.listReadableAccounts.mockResolvedValue([{account: ACCOUNT, access, fundId: null}] satisfies ReadableAccount[])
    view = await mountSuspended(InvoiceDetailView)
    await flushPromises()
    return view
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listCategories.mockResolvedValue([GEAR])
    ledger.updateInvoice.mockImplementation(async (_id: number, request: object) => createInvoiceView({id: 7, ...request}))
    ledger.approveInvoice.mockResolvedValue(createInvoiceView({id: 7, status: InvoiceStatus.OPEN}))
})

describe('the invoice page', () => {
    it('goes back to the page it was opened from, and to the invoices where it was the first page', async () => {
        window.history.replaceState({back: '/station/finance/accounts/5'}, '')
        const opened = await page(createInvoiceView({id: 7, status: InvoiceStatus.OPEN}), AccountAccess.VIEWER)
        await opened.get('[data-testid="finance-invoice-back"]').trigger('click')
        expect(routing.router.back).toHaveBeenCalledOnce()
        expect(routing.router.push).not.toHaveBeenCalled()
        opened.unmount()

        window.history.replaceState({}, '')
        const first = await page(createInvoiceView({id: 7, status: InvoiceStatus.OPEN}), AccountAccess.VIEWER)
        await first.get('[data-testid="finance-invoice-back"]').trigger('click')
        expect(routing.router.push).toHaveBeenCalledWith('/station/finance/invoices')
    })

    it('goes back to the partner\'s invoices where a partner\'s invoice was the first page', async () => {
        routing.params = {id: '7', stationUid: 'st-2', accountUid: 'acc-9'}
        const first = await page(createInvoiceView({id: 7, status: InvoiceStatus.OPEN}), AccountAccess.VIEWER)
        await first.get('[data-testid="finance-invoice-back"]').trigger('click')
        expect(routing.router.back).not.toHaveBeenCalled()
        expect(routing.router.push).toHaveBeenCalledWith('/station/finance/partners/st-2/accounts/acc-9')
    })

    it('shows what was read from the e-invoice, and which values somebody changed since', async () => {
        const reading = {
            source: ReadingSource.E_INVOICE, invoiceNumber: 'RE-2026-0815', invoiceDate: '2026-11-15', dueDate: null,
            amountCents: 11900, vatCents: 1900, vatRatePermille: 190, partyName: 'Müller GmbH',
            iban: 'DE89370400440532013000', bic: null, lines: [],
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

    it('draws an e-invoice that arrived as XML from its data, its positions included', async () => {
        const reading = {
            source: ReadingSource.E_INVOICE, invoiceNumber: '4711', invoiceDate: '2026-11-20', dueDate: '2026-12-04',
            amountCents: 5350, vatCents: 350, vatRatePermille: 70, partyName: 'Schlauchwerk Nord GmbH',
            iban: 'DE89370400440532013000', bic: null,
            lines: [
                {name: 'C-Schlauch 20 m', quantity: '20', unit: 'MTR', unitPriceCents: 275, netCents: 5500, vatRatePermille: 70},
                {name: 'Treuerabatt', quantity: '1', unit: 'XYZ', unitPriceCents: -500, netCents: -500, vatRatePermille: 70},
            ],
        }
        const wrapper = await page(
            createInvoiceView({id: 7}, {reading, mimeType: 'application/xml', fileName: 'rechnung.xml'}), AccountAccess.VIEWER)

        const drawn = wrapper.get('[data-testid="finance-einvoice-document"]')
        expect(drawn.text()).toContain('Schlauchwerk Nord GmbH')
        expect(drawn.text()).toContain('Rechnung 4711')
        const rows = wrapper.get('[data-testid="finance-einvoice-lines"]').findAll('tbody tr').map(row => row.text())
        expect(rows[0]).toContain('20 m')
        expect(rows[1]).toContain('1 XYZ')
        expect(wrapper.get('[data-testid="finance-einvoice-totals"]').text()).toContain('50,00')
        expect(wrapper.find('[data-testid="finance-invoice-no-preview"]').exists()).toBe(false)
    })

    it('names the recipient of an invoice the station issued, not as its sender', async () => {
        const reading = {
            source: ReadingSource.E_INVOICE, invoiceNumber: null, invoiceDate: null, dueDate: null, amountCents: 11900,
            vatCents: 1900, vatRatePermille: 190, partyName: 'Gemeinde Musterstadt', iban: null, bic: null, lines: [],
        }
        const wrapper = await page(
            createInvoiceView({id: 7, direction: InvoiceDirection.OUTGOING}, {reading, mimeType: 'application/xml', fileName: 'rechnung.xml'}),
            AccountAccess.VIEWER)

        const drawn = wrapper.get('[data-testid="finance-einvoice-document"]')
        expect(drawn.text()).toContain('An Gemeinde Musterstadt')
        expect(drawn.text()).not.toContain('Rechnung null')
    })

    it('lists the positions of an invoice the station issued, with what they add up to', async () => {
        api.listInvoicePositions.mockResolvedValue([
            {text: 'Saalmiete', quantity: 2.5, unit: 'Tag', unitPriceCents: 4000, vatRate: 19},
            {text: 'Getränke', quantity: 1, unit: null, unitPriceCents: 1070, vatRate: 7},
        ])
        const wrapper = await page(createInvoiceView({id: 7, direction: InvoiceDirection.OUTGOING}), AccountAccess.VIEWER)

        expect(api.listInvoicePositions).toHaveBeenCalledWith(7)
        const panel = wrapper.get('[data-testid="finance-invoice-positions"]')
        expect(panel.get('[data-testid="invoice-position-0"]').text()).toContain('Saalmiete')
        expect(panel.get('[data-testid="invoice-position-0"]').text()).toContain('2,5')
        expect(panel.get('[data-testid="invoice-totals-gross"]').text()).toContain('130,45')
    })

    it('shows the document of an issued invoice and mails it where the server allows', async () => {
        api.getFinanceDocument.mockResolvedValue({id: 9, reference: 'RE-2026-0003', recipientEmail: 'kasse@schuetzen.example'})
        const issued = createInvoiceView({id: 7, direction: InvoiceDirection.OUTGOING, status: InvoiceStatus.OPEN}, {
            origin: InvoiceOrigin.ISSUED,
            issued: {documentId: 9, reference: 'RE-2026-0003', lastSentAt: null},
            actions: [InvoiceAction.PAY, InvoiceAction.CANCEL, InvoiceAction.SEND],
        })
        const wrapper = await page(issued, AccountAccess.BOOKKEEPER)

        const panel = wrapper.get('[data-testid="finance-invoice-document"]')
        expect(panel.text()).toContain('RE-2026-0003')
        expect(panel.get('[data-testid="finance-invoice-document-sent"]').text()).toBe('Noch nicht per E-Mail verschickt')
        expect(wrapper.text()).toContain('Ausgestellt')
        await panel.get('[data-testid="finance-invoice-document-send"]').trigger('click')
        await flushPromises()
        await flushPromises()
        expect(api.getFinanceDocument).toHaveBeenCalledWith(9)
        expect(globalThis.document.querySelector<HTMLInputElement>('[data-testid="finance-document-send-email"]')?.value).toBe('kasse@schuetzen.example')
    })

    it('offers no mailing of a cancelled issued invoice, and shows a reader without books no document', async () => {
        const cancelled = createInvoiceView({id: 7, direction: InvoiceDirection.OUTGOING, status: InvoiceStatus.CANCELLED}, {
            origin: InvoiceOrigin.ISSUED,
            issued: {documentId: 9, reference: 'RE-2026-0003', lastSentAt: '2026-06-01T10:00:00Z'},
            actions: [],
        })
        const keeper = await page(cancelled, AccountAccess.BOOKKEEPER)
        expect(keeper.find('[data-testid="finance-invoice-document"]').exists()).toBe(true)
        expect(keeper.find('[data-testid="finance-invoice-document-send"]').exists()).toBe(false)
        keeper.unmount()

        const reader = await page({...cancelled, issued: null, fileWithheld: true}, AccountAccess.VIEWER)
        expect(reader.find('[data-testid="finance-invoice-document"]').exists()).toBe(false)
    })

    it('lists no positions for an invoice that came in', async () => {
        await page(createInvoiceView({id: 7, direction: InvoiceDirection.INCOMING}), AccountAccess.VIEWER)

        expect(api.listInvoicePositions).not.toHaveBeenCalled()
    })

    it('offers a bookkeeper to take an unknown IBAN into the address book, and makes the new entry the payee', async () => {
        const reading = {
            source: ReadingSource.PAYMENT_CODE, invoiceNumber: null, invoiceDate: null, dueDate: null, amountCents: 11900,
            vatCents: null, vatRatePermille: null, partyName: 'Müller GmbH', iban: 'DE89370400440532013000', bic: 'COBADEFFXXX', lines: [],
        }
        const wrapper = await page(createInvoiceView({id: 7, counterpartyName: 'Müller GmbH'}, {reading}), AccountAccess.BOOKKEEPER)

        await wrapper.get('[data-testid="finance-invoice-add-entry"]').trigger('click')
        const dialog = wrapper.findComponent(CounterpartyDialog)
        expect(dialog.props('modelValue')).toBe(true)
        expect(dialog.props('prefill')).toEqual({name: 'Müller GmbH', iban: 'DE89 3704 0044 0532 0130 00', bic: 'COBADEFFXXX'})

        await (dialog.props('onSaved') as (entry: Counterparty) => Promise<void>)(createCounterparty({id: 31, iban: reading.iban}))
        await flushPromises()

        expect(ledger.updateInvoice).toHaveBeenCalledWith(7, expect.objectContaining({counterpartyId: 31, counterpartyName: null}))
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
        expect(ledger.updateInvoice).toHaveBeenCalledWith(7, expect.objectContaining({accountId: 5, categoryId: 2, amountCents: 11900}))
        expect(ledger.approveInvoice).toHaveBeenCalledWith(7)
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

        const paidParts = {...parts, status: InvoiceStatus.PAID, paidCents: 4590, paidOn: '2026-06-12', bookingId: 3}
        const payments = [{bookingId: 3, bookedOn: '2026-06-12', amountCents: 4590, year: 2026, number: 3, reference: '2026-0003', confirmed: false, actions: [] as ClaimAction[]}]
        const paid = await page(createInvoiceView(paidParts, {ownReceipt: true, payments}), AccountAccess.BOOKKEEPER)
        expect(paid.find('[data-testid="finance-invoice-payment-3"]').exists()).toBe(true)
        expect(paid.find('[data-testid="finance-payment-undo-3"]').exists()).toBe(false)
        expect(paid.find('[data-testid="finance-invoice-own-receipt"]').exists()).toBe(true)
        paid.unmount()

        const undoable = payments.map(paid => ({...paid, actions: [ClaimAction.UNDO]}))
        const other = await page(createInvoiceView(paidParts, {payments: undoable}), AccountAccess.BOOKKEEPER)
        expect(other.find('[data-testid="finance-payment-undo-3"]').exists()).toBe(true)
    })

    it('suggests the VAT from the gross amount and the rate, and saves what is typed over it', async () => {
        const wrapper = await page(createInvoiceView({id: 7}), AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-invoice-amount"]').setValue('119')
        await wrapper.get('[data-testid="finance-invoice-vat-rate"]').setValue('19')

        expect((wrapper.get('[data-testid="finance-invoice-vat"]').element as HTMLInputElement).value).toBe('19,00')
        await wrapper.get('[data-testid="finance-invoice-vat"]').setValue('18,99')
        await wrapper.get('[data-testid="finance-invoice-save"]').trigger('click')
        await flushPromises()

        expect(ledger.updateInvoice).toHaveBeenCalledWith(7, expect.objectContaining({amountCents: 11900, vatRatePermille: 190, vatCents: 1899}))
    })

    it('offers only what the server allows, such as deleting a paid invoice past its retention', async () => {
        const paid = createInvoiceView({id: 7, status: InvoiceStatus.PAID, accountId: 5, amountCents: 5000, paidCents: 5000, paidOn: '2014-03-01'},
            {actions: [InvoiceAction.DELETE]})
        const wrapper = await page(paid, AccountAccess.BOOKKEEPER)

        expect(wrapper.find('[data-testid="finance-invoice-facts"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-invoice-save"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-invoice-pay"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-invoice-remove"]').trigger('click')
        await wrapper.findAllComponents(ConfirmDeleteModal).at(-1)?.vm.$emit('confirm')
        await flushPromises()

        expect(ledger.removeInvoice).toHaveBeenCalledWith(7)
    })

    it('offers a sorter of the inbox without books the form but no approving', async () => {
        const wrapper = await page(createInvoiceView({id: 7}, {actions: [InvoiceAction.EDIT, InvoiceAction.DELETE]}), AccountAccess.VIEWER)

        expect(wrapper.find('[data-testid="finance-invoice-save"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-invoice-approve"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-invoice-incomplete"]').exists()).toBe(false)
    })

    it('shows an invoice to a reader of its account without anything to change', async () => {
        const wrapper = await page(createInvoiceView({id: 7, status: InvoiceStatus.OPEN, accountId: 5, amountCents: 5000, counterpartyName: 'Müller'}), AccountAccess.VIEWER)

        expect(wrapper.find('[data-testid="finance-invoice-facts"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-invoice-fact-account"]').text()).toBe('Girokonto')
        expect(wrapper.find('[data-testid="finance-invoice-save"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-invoice-amount"]').exists()).toBe(false)
    })

    it('offers no archived account but the one the invoice already has', async () => {
        ledger.invoice.mockResolvedValue(createInvoiceView({id: 7}, {actions: [InvoiceAction.EDIT, InvoiceAction.APPROVE, InvoiceAction.DELETE]}))
        api.listReadableAccounts.mockResolvedValue([
            {account: ACCOUNT, access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: createFinanceAccount({id: 6, name: 'Altes Konto', archived: true}), access: AccountAccess.BOOKKEEPER, fundId: null},
        ] satisfies ReadableAccount[])
        view = await mountSuspended(InvoiceDetailView)
        await flushPromises()

        const offered = view.get('[data-testid="finance-invoice-account"]').findAll('option').map(option => option.text())
        expect(offered).toEqual(['Noch kein Konto', 'Girokonto'])
    })

    it('reads the invoice again when it moved on before a save', async () => {
        const wrapper = await page(createInvoiceView({id: 7}), AccountAccess.BOOKKEEPER)
        ledger.updateInvoice.mockRejectedValueOnce({response: {status: 409, data: {code: 'FI-067'}}})
        ledger.invoice.mockResolvedValueOnce(createInvoiceView({id: 7, status: InvoiceStatus.PAID, accountId: 5}))
        await wrapper.get('[data-testid="finance-invoice-save"]').trigger('click')
        await flushPromises()

        expect(ledger.invoice).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[data-testid="finance-invoice-facts"]').exists()).toBe(true)
        expect(wrapper.text()).toContain('Bezahlt')
    })

    it('names the budget the payment counts against next to the category', async () => {
        onTheDay('2026-12-05')
        const wrapper = await page(createInvoiceView({id: 7, accountId: 1, fundId: 3, categoryId: 1, invoiceDate: '2026-05-02'}), AccountAccess.VIEWER)

        expect(api.matchBudget).toHaveBeenCalledWith(1, 1, '2026-05-02', 3)
        expect(wrapper.get('[data-testid="finance-invoice-budget"]').text()).toContain('Ausrüstung (2026)')
    })

    it('follows the category a bookkeeper picks in the form', async () => {
        onTheDay('2026-12-05')
        const wrapper = await page(createInvoiceView({id: 7, accountId: ACCOUNT.id, categoryId: null, invoiceDate: '2026-11-02'}), AccountAccess.BOOKKEEPER)
        expect(api.matchBudget).not.toHaveBeenCalled()

        await wrapper.get('[data-testid="finance-invoice-category"]').setValue(String(GEAR.id))
        await flushPromises()

        expect(api.matchBudget).toHaveBeenLastCalledWith(ACCOUNT.id, GEAR.id, '2026-11-02', expect.any(Number))
        expect(wrapper.get('[data-testid="finance-invoice-budget"]').text()).toContain('Ausrüstung')
    })

    it('counts an unpaid invoice of a passed financial year on today', async () => {
        onTheDay('2027-01-10')
        await page(createInvoiceView({id: 7, accountId: 1, categoryId: 1, invoiceDate: '2026-12-20'}), AccountAccess.VIEWER)

        expect(api.matchBudget).toHaveBeenCalledWith(1, 1, '2027-01-10', null)
    })
})
