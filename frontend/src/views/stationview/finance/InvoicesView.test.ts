/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {computed, ref} from 'vue'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountFinancePage} from '@/test/finance'
import {
    AccountAccess,
    InvoiceDirection,
    InvoiceOrigin,
    InvoiceStatus,
    type FinanceInvoiceHolder,
    type InvoiceFeatureMark,
    type ReadableAccount,
    type ReadableFund,
} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund, createInvoiceView} from '@/test/mocks/factories'
import InvoicesView from './InvoicesView.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listCounterparties: vi.fn(async () => []),
    listFunds: vi.fn(async () => []),
    listInvoiceHolders: vi.fn(async (): Promise<FinanceInvoiceHolder[]> => []),
    issueFinanceInvoice: vi.fn(async () => ({})),
    listInvoiceFeatureMarks: vi.fn(async (): Promise<InvoiceFeatureMark[]> => []),
}))

const ledger = vi.hoisted(() => ({
    invoices: vi.fn(),
    uploadInvoice: vi.fn(async () => ({})),
}))

const roles = vi.hoisted(() => ({sortsInbox: false}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))
vi.mock('@/api/financeFederation', () => ({listReachedPartnerAccounts: vi.fn(async () => [])}))
vi.mock('@/api/documentTemplates', () => ({financeTemplatesInUse: vi.fn(async () => [])}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({finance: {...roles}})), stationTimezone: ref(null)}),
}))

const INBOX = createInvoiceView({id: 1, status: InvoiceStatus.INBOX, createdBy: 7}, {title: 'Scan Juni', uploadedBy: 'Karla Kasse'})
const OVERDUE = createInvoiceView({id: 2, status: InvoiceStatus.OPEN, counterpartyName: 'Müller GmbH', dueDate: '2020-01-31', accountId: 5, amountCents: 5000, paidCents: 2000})
const PAID = createInvoiceView({id: 3, status: InvoiceStatus.PAID, counterpartyName: 'Gemeinde', dueDate: '2020-01-31'})
const ISSUED = createInvoiceView({id: 4, status: InvoiceStatus.OPEN, direction: InvoiceDirection.OUTGOING, counterpartyName: 'Schützenverein'},
    {origin: InvoiceOrigin.ISSUED, issued: {documentId: 9, reference: 'RE-2026-0003', lastSentAt: null}})
const DUES = createInvoiceView({id: 5, status: InvoiceStatus.PAID, direction: InvoiceDirection.OUTGOING, counterpartyName: 'Paul Becker'}, {origin: InvoiceOrigin.DUES})
const RECEIPT = createInvoiceView({id: 6, status: InvoiceStatus.OPEN, counterpartyName: 'Anna Schmidt'}, {origin: InvoiceOrigin.RECEIPT})
const BOOKKEEPER: ReadableAccount = {account: createFinanceAccount({id: 5, name: 'Girokonto'}), access: AccountAccess.BOOKKEEPER, fundId: null}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(): Promise<VueWrapper> {
    view = await mountFinancePage(InvoicesView)
    return view
}

function rows(wrapper: VueWrapper): string[] {
    return wrapper.findAll('[data-testid="finance-invoice-row"]').map(row => row.text())
}

async function openTab(wrapper: VueWrapper, label: string) {
    const tab = wrapper.findAll('[role="tab"]').find(candidate => candidate.text() === label)
    await tab!.trigger('click')
    await flushPromises()
}

/** The invoice list: the inbox, the incoming and the outgoing tab, markers, and the new outgoing invoice per role. */
describe('InvoicesView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        roles.sortsInbox = false
        api.listReadableAccounts.mockResolvedValue([])
        api.listMyFunds.mockResolvedValue([])
        ledger.invoices.mockResolvedValue([INBOX, OVERDUE, PAID, ISSUED, DUES, RECEIPT])
        api.listInvoiceFeatureMarks.mockResolvedValue([])
    })

    it('marks an outgoing invoice another feature issued with its label, linked where the reader may follow it', async () => {
        api.listInvoiceFeatureMarks.mockResolvedValue([
            {invoiceId: 4, feature: 'lending', label: 'Vermietung', link: '/lending/requests/9'},
            {invoiceId: 5, feature: 'gone', label: 'Alt', link: null},
        ])
        const wrapper = await page()
        await openTab(wrapper, 'Ausgehend')

        const linked = wrapper.get('[data-testid="finance-invoice-feature-4"]')
        expect(linked.text()).toBe('Vermietung')
        expect(linked.attributes('href')).toBe('/lending/requests/9')
        expect(linked.attributes('title')).toBe('Ausgestellt über Vermietung')
        const unlinked = wrapper.get('[data-testid="finance-invoice-feature-5"]')
        expect(unlinked.text()).toBe('Alt')
        expect(unlinked.attributes('href')).toBeUndefined()
    })

    it('opens a sorter on the inbox and lists incoming invoices with receipts and outgoing ones in their tabs', async () => {
        roles.sortsInbox = true
        const wrapper = await page()

        expect(wrapper.findAll('[role="tab"]').map(tab => tab.text())).toEqual(['Eingang', 'Eingehend', 'Ausgehend'])
        expect(rows(wrapper)).toHaveLength(1)
        expect(rows(wrapper).join()).toContain('Scan Juni')
        expect(wrapper.get('[data-testid="finance-invoice-uploader-1"]').text()).toBe('Hochgeladen von Karla Kasse')
        expect(wrapper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(true)

        await openTab(wrapper, 'Eingehend')
        expect(rows(wrapper)).toHaveLength(3)
        expect(wrapper.get('[data-testid="finance-invoice-origin-6"]').text()).toBe('Erstattungsbeleg')
        expect(wrapper.get('[data-testid="finance-invoice-origin-2"]').text()).toBe('')

        await openTab(wrapper, 'Ausgehend')
        expect(rows(wrapper)).toHaveLength(2)
        expect(wrapper.get('[data-testid="finance-invoice-origin-4"]').text()).toBe('Ausgestellt')
        expect(wrapper.get('[data-testid="finance-invoice-origin-5"]').text()).toBe('Beitrag')
    })

    it('leaves the inbox out for a reader with nothing there who does not sort it, and opens on the first tab with open invoices', async () => {
        ledger.invoices.mockResolvedValue([PAID, ISSUED])
        const wrapper = await page()

        expect(wrapper.findAll('[role="tab"]').map(tab => tab.text())).toEqual(['Eingehend', 'Ausgehend'])
        expect(rows(wrapper).join()).toContain('Schützenverein')
        expect(wrapper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(false)
    })

    it('shows an open invoice paid in part with its open rest and its state', async () => {
        const wrapper = await page()
        await openTab(wrapper, 'Eingehend')

        expect(wrapper.text()).toContain('(offen 30,00')
        expect(wrapper.text()).toContain('Teilweise bezahlt')
    })

    it('marks an open invoice past its due date, and not a paid one', async () => {
        const wrapper = await page()
        await openTab(wrapper, 'Eingehend')

        expect(wrapper.get('[data-testid="finance-invoice-due-2"]').classes()).toContain('text-error')
        expect(wrapper.get('[data-testid="finance-invoice-due-3"]').classes()).not.toContain('text-error')
    })

    it('offers a sorter who keeps books the choice of issuing or uploading an outgoing invoice', async () => {
        roles.sortsInbox = true
        api.listReadableAccounts.mockResolvedValue([BOOKKEEPER])
        const wrapper = await page()
        await openTab(wrapper, 'Ausgehend')

        await wrapper.get('[data-testid="finance-invoice-new-outgoing-trigger"]').trigger('click')
        await flushPromises()
        globalThis.document.querySelector<HTMLElement>('[data-testid="finance-invoice-new-upload"]')?.click()
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(true)
        expect(wrapper.get<HTMLSelectElement>('[data-testid="finance-invoice-upload-direction"]').element.value).toBe(InvoiceDirection.OUTGOING)
    })

    it('gives the bookkeeper of one fund the issue dialog directly, and no upload', async () => {
        api.listMyFunds.mockResolvedValue([{account: createFinanceAccount({id: 5, name: 'Kasse'}), fund: createFinanceFund({id: 8, accountId: 5, name: 'Jugend'}), access: AccountAccess.BOOKKEEPER}] as ReadableFund[])
        const wrapper = await page()
        await openTab(wrapper, 'Ausgehend')

        expect(wrapper.find('[data-testid="finance-invoice-new-outgoing-trigger"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-invoice-new-issue"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-document-issue"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(false)
    })

    it('leads a sorter without books from the new outgoing invoice to the upload', async () => {
        roles.sortsInbox = true
        const wrapper = await page()
        await openTab(wrapper, 'Ausgehend')

        await wrapper.get('[data-testid="finance-invoice-new-upload"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(true)
    })
})
