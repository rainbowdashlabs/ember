/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, FinanceDocumentKind, type FinanceDocument, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund} from '@/test/mocks/factories'
import DocumentsView from './DocumentsView.vue'

const api = vi.hoisted(() => ({
    listFunds: vi.fn(async (accountId: number) => [createFinanceFund({accountId, name: 'Erster Topf'})]),
    listFinanceDocuments: vi.fn(),
    listReadableAccounts: vi.fn(),
    listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
    listCounterparties: vi.fn(async () => []),
    listReceiptHolders: vi.fn(async (): Promise<{id: number, name: string, expired: boolean}[]> => []),
    issueCollectiveReceipt: vi.fn(),
    getFinanceDocumentFile: vi.fn(),
    listFinanceDocumentMails: vi.fn(async () => []),
    sendFinanceDocument: vi.fn(async () => ({})),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

const GIRO = createFinanceAccount({id: 1, name: 'Girokonto'})
const MODAL = {template: '<div><slot/></div>'}

function document(parts: Partial<FinanceDocument>): FinanceDocument {
    return {
        id: 1, stationId: 'test-station', holderId: 1, kind: FinanceDocumentKind.DONATION_RECEIPT, year: 2026, number: 3, reference: 'SP-2026-0003',
        documentId: 10, invoiceId: null, invoiceStatus: null, accountId: null, memberId: null, counterpartyId: null, recipientName: 'Schützenverein',
        recipientAddress: '', recipientEmail: 'kasse@schuetzen.example', amountCents: 15000, issuedOn: '2026-06-01', purpose: '',
        fileName: 'SP-2026-0003.pdf', lastSentTo: null, lastSentAt: null, createdAt: '2026-06-01T10:00:00Z', bookings: [], ...parts,
    }
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(accounts: ReadableAccount[]): Promise<VueWrapper> {
    api.listReadableAccounts.mockResolvedValue(accounts)
    view = await mountSuspended(DocumentsView, {global: {stubs: {Modal: MODAL}}})
    await flushPromises()
    return view
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listFinanceDocuments.mockResolvedValue([document({})])
})

/** Issued donation receipts: closed to readers of no account, mailed by whoever keeps the books. */
describe('DocumentsView', () => {
    it('shows a reader of no account that the page is not theirs', async () => {
        const wrapper = await page([])

        expect(wrapper.find('[data-testid="finance-documents-closed"]').exists()).toBe(true)
    })

    it('opens to the bookkeeper of one fund, without collective receipts', async () => {
        api.listMyFunds.mockResolvedValueOnce([{account: GIRO, fund: createFinanceFund({accountId: 1, name: 'Jugendkasse'}), access: AccountAccess.BOOKKEEPER}])
        const wrapper = await page([])

        expect(wrapper.find('[data-testid="finance-documents-closed"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-document-new-collective"]').exists()).toBe(false)
    })

    it('shows a viewer only that documents are for bookkeepers', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.VIEWER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-documents-closed"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-documents"]').exists()).toBe(false)
    })

    it('links each booking a receipt confirms', async () => {
        api.listFinanceDocuments.mockResolvedValue([document({bookings: [{id: 41, accountId: 1, year: 2026, reference: '2026-0041'}]})])
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        const link = wrapper.get('[data-testid="finance-document-booking-1-41"]')
        expect(link.text()).toBe('2026-0041')
        expect(link.attributes('href')).toBe('/station/finance/accounts/1?year=2026&booking=41')
    })

    it('mails a receipt to the recipient\'s address', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        await wrapper.get('[data-testid="finance-document-menu-1-trigger"]').trigger('click')
        await flushPromises()
        globalThis.document.querySelector<HTMLElement>('[data-testid="finance-document-send-1"]')?.click()
        await flushPromises()
        await flushPromises()
        expect((wrapper.get('[data-testid="finance-document-send-email"]').element as HTMLInputElement).value).toBe('kasse@schuetzen.example')
        await wrapper.get('[data-testid="finance-document-send-submit"]').trigger('click')
        await flushPromises()
        expect(api.sendFinanceDocument).toHaveBeenCalledWith(1, 'kasse@schuetzen.example')
    })

    it('shows a holder whose notice is too old, but offers only the others for a collective receipt', async () => {
        api.listReceiptHolders.mockResolvedValue([
            {id: 1, name: 'Förderverein', expired: false},
            {id: 2, name: 'Neuer Verein', expired: true},
        ])
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        await wrapper.get('[data-testid="finance-document-new-collective"]').trigger('click')
        await flushPromises()
        const select = wrapper.get<HTMLSelectElement>('[data-testid="finance-document-holder"]')
        const options = select.findAll('option')
        const expired = options.find(option => option.attributes('value') === '2')!

        expect(expired.text()).toBe('Neuer Verein (Bescheid zu alt)')
        expect(expired.attributes('disabled')).toBeDefined()
        expect(options.find(option => option.attributes('value') === '1')!.attributes('disabled')).toBeUndefined()
        expect(select.element.value).toBe('1')
    })
})
