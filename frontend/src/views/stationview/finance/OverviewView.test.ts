/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, AccountKind, InvoiceDirection, InvoiceStatus, type FinanceOverview} from '@/api/generated/schema'
import {createBudgetSide, createFinanceCategory, createFinanceDuesEntry, createFinanceReimbursement} from '@/test/mocks/factories'
import OverviewView from './OverviewView.vue'

const api = vi.hoisted(() => ({
    getFinanceOverview: vi.fn(),
    listCategories: vi.fn(),
    getOwnBank: vi.fn(async () => null),
    saveOwnBank: vi.fn(),
    removeOwnBank: vi.fn(),
    changeDuesAmount: vi.fn(),
    setOwnDuesAmount: vi.fn(),
    getOwnDonations: vi.fn(async () => ({years: [], addressFields: [], missingAddressFields: []})),
    listOwnInvoices: vi.fn(async (): Promise<unknown[]> => []),
    ownDocumentFilePath: (id: number) => `/finance/documents/mine/${id}/file`,
    ownInvoicePaymentCodePath: (id: number) => `/finance/me/invoices/${id}/payment-code`,
}))

vi.mock('@/api/finance', () => api)
const federation = vi.hoisted(() => ({getFederatedOverview: vi.fn(async (): Promise<unknown[]> => [])}))
vi.mock('@/api/financeFederation', () => federation)

function overview(parts: Partial<FinanceOverview> = {}): FinanceOverview {
    return {
        year: 2026, yearStart: '2026-01-01', yearEnd: '2027-01-01', ownBank: false,
        accounts: [], categories: [], budgets: [],
        openInvoices: {count: 0, payableCents: 0, receivableCents: 0, next: []},
        sortReimbursements: {count: 0, totalCents: 0, first: []},
        handleReimbursements: {count: 0, totalCents: 0, first: []},
        missingDues: {count: 0, leftCents: 0, first: []},
        ...parts,
    }
}

async function shown() {
    const view = await mountSuspended(OverviewView)
    await flushPromises()
    return view
}

/** The finance home, the overview: the reader's own part first, then the organisation as far as their role reaches it. */
describe('OverviewView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listCategories.mockResolvedValue([])
        federation.getFederatedOverview.mockResolvedValue([])
    })

    it('shows an account a partner station shares beside the own ones, with the station keeping it', async () => {
        api.getFinanceOverview.mockResolvedValue(overview())
        federation.getFederatedOverview.mockResolvedValue([{stationUid: 'st-2', stationName: 'Wache Nord', accountUid: 'acc-9',
            account: {id: 9, name: 'Jugendkasse', kind: AccountKind.CASH, archived: false, access: AccountAccess.VIEWER,
                balanceCents: 4200, incomeCents: 0, expenseCents: 0}}])

        const view = await shown()

        expect(view.html().indexOf('finance-overview-for-me')).toBeLessThan(view.html().indexOf('finance-overview-organisation'))
        const card = view.get('[data-testid="finance-overview-shared-acc-9"]')
        expect(card.text()).toContain('Jugendkasse')
        expect(card.text()).toContain('von Wache Nord')
        expect(card.get('a').attributes('href')).toBe('/station/finance/partners/st-2/accounts/acc-9')
    })

    it('shows the reader\'s own invoices among their part, and no card while there are none', async () => {
        api.getFinanceOverview.mockResolvedValue(overview())
        expect((await shown()).find('[data-testid="finance-own-invoices"]').exists()).toBe(false)

        api.listOwnInvoices.mockResolvedValue([{documentId: 4, reference: 'RE-2026-0004', issuedOn: '2026-06-01', dueOn: '2026-06-15',
            purpose: 'Ausleihe', recipient: 'Mia', ward: false, amountCents: 2500, openCents: 2500, state: 'OPEN', payable: true}])
        const view = await shown()

        expect(view.get('[data-testid="finance-overview-for-me"] [data-testid="finance-own-invoices"]').text()).toContain('RE-2026-0004')
    })

    it('shows only the part for the member to a member without a role', async () => {
        api.getFinanceOverview.mockResolvedValue(overview())

        const view = await shown()

        expect(view.get('[data-testid="finance-overview-for-me"]').text()).toContain('Für mich')
        expect(view.find('[data-testid="finance-overview-for-me"] [data-testid="finance-own-bank"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-overview-organisation"]').exists()).toBe(false)
        for (const section of ['accounts', 'invoices', 'reimbursements', 'dues', 'budgets', 'categories']) {
            expect(view.find(`[data-testid="finance-overview-${section}"]`).exists()).toBe(false)
        }
        expect(api.listCategories).not.toHaveBeenCalled()
    })

    it('shows the accounts, waiting invoices, missing dues, budgets and category sums rolled up to their parents', async () => {
        api.getFinanceOverview.mockResolvedValue(overview({
            accounts: [{id: 7, name: 'Girokonto', kind: AccountKind.BANK, archived: false, access: AccountAccess.VIEWER,
                balanceCents: 123456, incomeCents: 50000, expenseCents: 20000}],
            openInvoices: {count: 1, payableCents: 59500, receivableCents: 0, next: [
                {id: 11, direction: InvoiceDirection.INCOMING, status: InvoiceStatus.OPEN, counterpartyName: 'Ausstatter Müller',
                    dueDate: '2026-06-20', amountCents: 59500, accountId: 7},
            ]},
            sortReimbursements: {count: 1, totalCents: 1290, first: [createFinanceReimbursement({id: 22, amountCents: 1290, sorts: true})]},
            handleReimbursements: {count: 1, totalCents: 4590, first: [createFinanceReimbursement({id: 21, amountCents: 4590})]},
            missingDues: {count: 1, leftCents: 4000, first: [createFinanceDuesEntry({id: 31, planId: 5, amountCents: 9000, minimumCents: 6000, paidCents: 2000})]},
            budgets: [{id: 3, categoryId: 2, categoryName: 'Ausrüstung', name: '', accountName: null,
                spending: createBudgetSide(100000, {usedCents: 120000, leftCents: -20000}), income: createBudgetSide(0),
                yearStart: '2026-01-01', yearEnd: '2027-01-01'}],
            categories: [{categoryId: 4, parentId: 2, name: 'Stiefel', incomeCents: 0, expenseCents: 20000}],
        }))
        api.listCategories.mockResolvedValue([createFinanceCategory({id: 2, name: 'Ausrüstung'})])

        const view = await shown()

        expect(view.get('[data-testid="finance-overview-account-7"]').text()).toContain('1.234,56')
        expect(view.get('[data-testid="finance-overview-account-7"] a').attributes('href')).toBe('/station/finance/accounts/7')
        expect(view.get('[data-testid="finance-overview-invoice-11"] a').attributes('href')).toBe('/station/finance/invoices/11')
        expect(view.get('[data-testid="finance-overview-reimbursements-sums"]').text()).toContain('45,90')
        expect(view.get('[data-testid="finance-overview-reimbursements-to-sort-sums"]').text()).toContain('12,90')
        expect(view.get('[data-testid="finance-overview-reimbursement-21"] a').attributes('href')).toBe('/station/finance/reimbursements')
        expect(view.get('[data-testid="finance-overview-dues-sums"]').text()).toContain('40,00')
        expect(view.get('[data-testid="finance-overview-dues-31"] a').attributes('href')).toBe('/station/finance/dues/5')
        expect(view.get('[data-testid="finance-overview-dues-31"]').text()).toContain('40,00')
        expect(view.get('[data-testid="finance-overview-budget-usage-spending-3-amounts"]').classes()).toContain('text-error')
        expect(view.get('[data-testid="finance-overview-category-2"]').text()).toContain('Ausrüstung')
        expect(view.get('[data-testid="finance-overview-category-2"]').text()).toContain('Stiefel')
        expect(view.find('[data-testid="finance-own-bank"]').exists()).toBe(true)
    })
})
