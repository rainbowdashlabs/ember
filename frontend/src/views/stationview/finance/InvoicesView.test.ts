/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, InvoiceStatus, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund, createInvoiceView} from '@/test/mocks/factories'
import InvoicesView from './InvoicesView.vue'

const api = vi.hoisted(() => ({
    listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
    listReadableAccounts: vi.fn(async (): Promise<ReadableAccount[]> => []),
}))

const ledger = vi.hoisted(() => ({
    invoices: vi.fn(),
    uploadInvoice: vi.fn(async () => ({})),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)

const INBOX = createInvoiceView({id: 1, status: InvoiceStatus.INBOX}, {title: 'Scan Juni'})
const OVERDUE = createInvoiceView({id: 2, status: InvoiceStatus.OPEN, counterpartyName: 'Müller GmbH', dueDate: '2020-01-31', accountId: 5, amountCents: 5000, paidCents: 2000})
const PAID = createInvoiceView({id: 3, status: InvoiceStatus.PAID, counterpartyName: 'Gemeinde', dueDate: '2020-01-31'})

/** The invoice list: the tabs by status, overdue ones marked, and who may put files into the inbox. */
describe('InvoicesView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        ledger.invoices.mockResolvedValue([INBOX, OVERDUE, PAID])
    })

    it('opens on the inbox and shows each tab the invoices of its status', async () => {
        const view = await mountSuspended(InvoicesView)
        await flushPromises()

        expect(view.findAll('[data-testid="finance-invoice-row"]').map(row => row.text()).join()).toContain('Scan Juni')
        expect(view.findAll('[data-testid="finance-invoice-row"]')).toHaveLength(1)
        await view.findAll('[role="tab"]')[1]!.trigger('click')
        expect(view.findAll('[data-testid="finance-invoice-row"]')).toHaveLength(1)
        expect(view.text()).toContain('Müller GmbH')
        await view.findAll('[role="tab"]')[4]!.trigger('click')
        expect(view.findAll('[data-testid="finance-invoice-row"]')).toHaveLength(3)
    })

    it('shows the open rest of an invoice paid in part', async () => {
        const view = await mountSuspended(InvoicesView)
        await flushPromises()
        await view.findAll('[role="tab"]')[1]!.trigger('click')

        expect(view.text()).toContain('(offen 30,00')
    })

    it('marks an open invoice past its due date, and not a paid one', async () => {
        const view = await mountSuspended(InvoicesView)
        await flushPromises()
        await view.findAll('[role="tab"]')[4]!.trigger('click')

        expect(view.get('[data-testid="finance-invoice-due-2"]').classes()).toContain('text-error')
        expect(view.get('[data-testid="finance-invoice-due-3"]').classes()).not.toContain('text-error')
    })

    it('lets whoever keeps books put files into the inbox, and nobody else', async () => {
        const reader = await mountSuspended(InvoicesView)
        await flushPromises()
        expect(reader.find('[data-testid="finance-invoice-upload"]').exists()).toBe(false)

        api.listReadableAccounts.mockResolvedValue([{account: createFinanceAccount({id: 5, name: 'Girokonto'}), access: AccountAccess.BOOKKEEPER, fundId: null}])
        const bookkeeper = await mountSuspended(InvoicesView)
        await flushPromises()
        expect(bookkeeper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(true)
        expect(bookkeeper.get('[data-testid="finance-invoice-upload"] input[type="file"]').attributes('accept')).toContain('application/xml')
    })

    it('leaves putting files into the inbox to the keepers of whole accounts, not of one fund', async () => {
        api.listReadableAccounts.mockResolvedValue([])
        api.listMyFunds.mockResolvedValue([{account: createFinanceAccount({id: 5, name: 'Kasse'}), fund: createFinanceFund({id: 8, accountId: 5, name: 'Jugend'}), access: AccountAccess.BOOKKEEPER}])
        const fundKeeper = await mountSuspended(InvoicesView)
        await flushPromises()

        expect(fundKeeper.find('[data-testid="finance-invoice-upload"]').exists()).toBe(false)
    })
})
