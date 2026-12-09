/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {computed} from 'vue'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {AccountAccess, CategoryDirection, ReimbursementStatus, type FinanceFund, type MemberBankDetails, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createFinanceFund, createFinanceReimbursement} from '@/test/mocks/factories'
import ReimbursementsView from './ReimbursementsView.vue'

const api = vi.hoisted(() => ({
    listFunds: vi.fn(async (): Promise<FinanceFund[]> => [createFinanceFund({id: 7, accountId: 2, name: 'Kasse'})]),
    listReimbursements: vi.fn(),
    listReadableAccounts: vi.fn(),
    listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
    listCategories: vi.fn(),
    approveReimbursement: vi.fn(async () => ({})),
    rejectReimbursement: vi.fn(async () => {}),
    payReimbursement: vi.fn(async () => ({})),
    getMemberBank: vi.fn(async (): Promise<MemberBankDetails | null> => null),
    memberPaymentCodePath: (id: number) => `/finance/members/${id}/payment-code`,
    getPaymentCode: vi.fn(),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({member: {id: 9}})), stationTimezone: computed(() => null)}),
}))

const KASSE = createFinanceAccount({id: 2, name: 'Kasse'})
const GIRO = createFinanceAccount({id: 5, name: 'Giro'})
const YOUTH = createFinanceFund({id: 8, accountId: 2, name: 'Jugend'})
const GEAR = createFinanceCategory({id: 3, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
const DUES = createFinanceCategory({id: 4, name: 'Beiträge', direction: CategoryDirection.INCOME})

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(accounts: ReadableAccount[], funds: ReadableFund[] = []): Promise<VueWrapper> {
    api.listReadableAccounts.mockResolvedValue(accounts)
    api.listMyFunds.mockResolvedValue(funds)
    view = await mountFinancePage(ReimbursementsView)
    return view
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listCategories.mockResolvedValue([GEAR, DUES])
    api.getMemberBank.mockResolvedValue(null)
    api.listReimbursements.mockResolvedValue([
        createFinanceReimbursement({id: 1, description: 'Getränke'}),
        createFinanceReimbursement({id: 2, status: ReimbursementStatus.APPROVED, accountId: 2, description: 'Handschuhe', amountCents: 2380}),
        createFinanceReimbursement({id: 3, memberId: 9, description: 'Eigene'}),
    ])
})

/** The reimbursements page: for bookkeepers only, approving with an account and a category, paying and rejecting. */
describe('ReimbursementsView', () => {
    it('shows a reader who keeps no books that the page is not theirs', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.VIEWER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-reimbursements-closed"]').exists()).toBe(true)
    })

    it('shows a reader who keeps the books of one fund only that the page is not theirs', async () => {
        const wrapper = await page([], [{account: KASSE, fund: YOUTH, access: AccountAccess.BOOKKEEPER}])

        expect(wrapper.find('[data-testid="finance-reimbursements-closed"]').exists()).toBe(true)
    })

    it('names an account the reader keeps one fund of, but approves on whole accounts only', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}],
            [{account: KASSE, fund: YOUTH, access: AccountAccess.BOOKKEEPER}])

        expect(wrapper.text()).toContain('Kasse')
        await wrapper.get('[data-testid="finance-reimbursement-approve-1"]').trigger('click')
        await flushPromises()
        const accounts = wrapper.get('[data-testid="finance-reimbursement-approve-account"]').findAll('option').map(option => option.text())
        expect(accounts).toEqual(['Konto wählen', 'Giro'])
    })

    it('approves on the one fund of an account the reader keeps the books of, under a spending category, showing the member has no bank details', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-approve-1"]').trigger('click')
        await flushPromises()

        const categories = wrapper.get('[data-testid="finance-reimbursement-approve-category"]').findAll('option').map(option => option.text())
        expect(categories).toEqual(['Kategorie wählen', 'Ausrüstung'])
        expect(wrapper.find('[data-testid="finance-reimbursement-no-bank"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-reimbursement-approve-account"]').setValue('2')
        await wrapper.get('[data-testid="finance-reimbursement-approve-category"]').setValue('3')
        await wrapper.get('[data-testid="finance-reimbursement-approve-submit"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-reimbursement-approve-fund"]').exists()).toBe(false)
        expect(api.approveReimbursement).toHaveBeenCalledWith(1, {accountId: 2, categoryId: 3, amountCents: 5000, fundId: 7})
        expect(api.listReimbursements).toHaveBeenCalledTimes(2)
    })

    it('pays an approved one with the member\'s IBAN shown, and rejects with a reason', async () => {
        api.getMemberBank.mockResolvedValue({memberId: 7, accountHolder: 'Paul Becker', iban: 'DE89370400440532013000', bic: null, updatedAt: '2026-06-01T10:00:00Z'})
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-pay-2"]').trigger('click')
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-reimbursement-payout-iban"]').text()).toBe('DE89 3704 0044 0532 0130 00')
        expect((wrapper.get('[data-testid="finance-reimbursement-purpose"]').element as HTMLInputElement).value).toBe('Erstattung Handschuhe')
        await wrapper.get('[data-testid="finance-reimbursement-paid-on"]').setValue('2026-06-12')
        await wrapper.get('[data-testid="finance-reimbursement-pay-submit"]').trigger('click')
        await flushPromises()
        expect(api.payReimbursement).toHaveBeenCalledWith(2, {paidOn: '2026-06-12', amountCents: 2380, purpose: 'Erstattung Handschuhe'})

        await wrapper.get('[data-testid="finance-reimbursement-menu-1-trigger"]').trigger('click')
        await flushPromises()
        document.querySelector<HTMLElement>('[data-testid="finance-reimbursement-reject-1"]')?.click()
        await flushPromises()
        await wrapper.get('[data-testid="finance-reimbursement-reason"]').setValue('Schon erstattet')
        await wrapper.get('[data-testid="finance-reimbursement-reject-submit"]').trigger('click')
        await flushPromises()
        expect(api.rejectReimbursement).toHaveBeenCalledWith(1, 'Schon erstattet')
    })

    it('leaves the reader\'s own reimbursement to somebody else', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-reimbursement-own-3"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-approve-3"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-reject-3"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-approve-1"]').exists()).toBe(true)
    })

    it('shows that the bank details are hidden when the request for them is refused', async () => {
        api.getMemberBank.mockRejectedValue(new Error('refused'))
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-approve-1"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-reimbursement-bank-hidden"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-no-bank"]').exists()).toBe(false)
    })
})
