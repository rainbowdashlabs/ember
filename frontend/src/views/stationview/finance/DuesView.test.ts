/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, CategoryDirection, type ReadableAccount} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createFinanceDuesEntry, createFinanceDuesPlan, createFinanceFund} from '@/test/mocks/factories'
import DuesView from './DuesView.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async (accountId: number) => [createFinanceFund({accountId, name: 'Erster Topf'})]),
    listDuesPlans: vi.fn(),
    listMissingDues: vi.fn(),
    getFinanceSettings: vi.fn(async () => ({yearStartMonth: 1, budgetVisibility: 'ACCOUNT_READERS'})),
    createDuesPlan: vi.fn(),
}))

const ledger = vi.hoisted(() => ({
    payDues: vi.fn(async () => ({})),
    duesPayments: vi.fn(async () => []),
    undoDuesPayment: vi.fn(),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))
vi.mock('@/api/userTags', () => ({listChoosableTags: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

const GIRO = createFinanceAccount({id: 1, name: 'Girokonto'})
const KASSE = createFinanceAccount({id: 2, name: 'Kasse'})

const MODAL = {template: '<div><slot/></div>'}
let view: VueWrapper | null = null

async function page(accounts: ReadableAccount[]): Promise<VueWrapper> {
    api.listReadableAccounts.mockResolvedValue(accounts)
    view = await mountSuspended(DuesView, {global: {stubs: {Modal: MODAL}}})
    await flushPromises()
    return view
}

afterEach(() => {
    view?.unmount()
    view = null
})

beforeEach(() => {
    vi.clearAllMocks()
    api.listCategories.mockResolvedValue([createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})])
    api.listDuesPlans.mockResolvedValue([createFinanceDuesPlan({id: 5, name: 'Beitrag 2026'})])
    api.listMissingDues.mockResolvedValue([
        createFinanceDuesEntry({id: 11, planId: 5, accountId: 1, memberName: 'Paul Becker'}),
        createFinanceDuesEntry({id: 12, planId: 6, accountId: 2, memberName: 'Anna Schmidt'}),
    ])
})

/** The dues page: for the readers of an account dues are paid into, payments only on accounts whose books the reader keeps. */
describe('DuesView', () => {
    it('shows a reader of no account that the page is not theirs', async () => {
        const wrapper = await page([])

        expect(wrapper.find('[data-testid="finance-dues-closed"]').exists()).toBe(true)
    })

    it('lists the plans and the missing dues, and lets a viewer set up nothing and pay nothing', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.VIEWER, fundId: null}])

        expect(wrapper.get('[data-testid="finance-dues-plans"]').text()).toContain('Beitrag 2026')
        expect(wrapper.findAll('[data-testid="finance-dues-entry-row"]')).toHaveLength(2)
        expect(wrapper.find('[data-testid="finance-dues-plan-create"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-dues-pay-11"]').exists()).toBe(false)
    })

    it('books a payment on dues of an account the reader keeps the books of, with what is left as amount', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}, {account: KASSE, access: AccountAccess.VIEWER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-dues-pay-12"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-dues-pay-11"]').trigger('click')
        await flushPromises()
        expect((wrapper.get('[data-testid="finance-dues-pay-amount"]').element as HTMLInputElement).value).toBe('60,00')
        await wrapper.get('[data-testid="finance-dues-paid-on"]').setValue('2026-04-02')
        await wrapper.get('[data-testid="finance-dues-pay-amount"]').setValue('20')
        await wrapper.get('[data-testid="finance-dues-pay-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.payDues).toHaveBeenCalledWith(11, {paidOn: '2026-04-02', amountCents: 2000, purpose: 'Beitrag 2026'})
        expect(api.listMissingDues).toHaveBeenCalledTimes(2)
    })

    it('keeps paying a button of its own and puts what else a row allows in its menu', async () => {
        api.listMissingDues.mockResolvedValue([createFinanceDuesEntry({id: 11, planId: 5, accountId: 1, memberName: 'Paul Becker', paidCents: 2000})])
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-dues-pay-11"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-dues-menu-11-trigger"]').trigger('click')
        await flushPromises()

        expect(document.querySelector('[data-testid="finance-dues-payments-11"]')).not.toBeNull()
    })
})
