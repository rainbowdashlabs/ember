/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {DuesEntryAction, AccountAccess, DuesStatus, type ReadableAccount} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceDuesEntry, createFinanceDuesFee, createFinanceDuesPlan} from '@/test/mocks/factories'
import {mountFinancePage} from '@/test/finance'
import DuesFeeView from './DuesFeeView.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    getDuesFee: vi.fn(),
    getDuesPlan: vi.fn(),
    listDuesEntries: vi.fn(),
    archiveDuesFee: vi.fn(),
    reactivateDuesFee: vi.fn(),
    deleteDuesFee: vi.fn(),
}))

vi.mock('@/api/finance', async original => ({...await original<typeof import('@/api/finance')>(), ...api}))
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))
vi.mock('@/api/userTags', () => ({listChoosableTags: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))
vi.mock('vue-router', async original => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: {id: '3'}}),
    useRouter: () => ({push: vi.fn()}),
}))

const GIRO = createFinanceAccount({id: 1, name: 'Girokonto'})
let view: VueWrapper | null = null

async function page(accounts: ReadableAccount[]): Promise<VueWrapper> {
    api.listReadableAccounts.mockResolvedValue(accounts)
    view = await mountFinancePage(DuesFeeView)
    return view
}

afterEach(() => {
    view?.unmount()
    view = null
})

beforeEach(() => {
    vi.clearAllMocks()
    api.getDuesFee.mockResolvedValue(createFinanceDuesFee({id: 3}))
    api.getDuesPlan.mockImplementation(async (id: number) => createFinanceDuesPlan({id, feeId: 3, year: id === 1 ? 2026 : 2025, overdueSentAt: id === 1 ? '2026-04-01T06:00:00Z' : null}))
    api.listDuesEntries.mockImplementation(async (planId: number) => planId === 1
        ? [
            createFinanceDuesEntry({id: 21, planId: 1, memberName: 'Paul Becker', paidCents: 2000, leftOn: '2026-05-02', actions: [DuesEntryAction.PAY, DuesEntryAction.ISSUE_INVOICE, DuesEntryAction.CHANGE_AMOUNT, DuesEntryAction.RELEASE]}),
            createFinanceDuesEntry({id: 22, planId: 1, memberName: 'Jonas Klein', actions: [DuesEntryAction.PAY, DuesEntryAction.ISSUE_INVOICE, DuesEntryAction.CHANGE_AMOUNT, DuesEntryAction.RELEASE]}),
        ]
        : [createFinanceDuesEntry({id: 31, planId: 2, memberName: 'Anna Schmidt', status: DuesStatus.PAID, paidCents: 6000})])
})

/** A standing fee's page: its current period first, earlier years behind the switcher, and dues let go rather than removed. */
describe('DuesFeeView', () => {
    it('opens on the current period with its reminder, and switches to an earlier year', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.VIEWER, fundId: null}])

        expect(api.listDuesEntries).toHaveBeenCalledWith(1)
        expect(wrapper.get('[data-testid="finance-dues-fee-year-2026"]').attributes('aria-current')).toBe('true')
        expect(wrapper.find('[data-testid="finance-dues-fee-reminded"]').exists()).toBe(true)
        expect(wrapper.findAll('[data-testid="finance-dues-entry-row"]')).toHaveLength(2)

        await wrapper.get('[data-testid="finance-dues-fee-year-2025"]').trigger('click')
        await flushPromises()

        expect(api.listDuesEntries).toHaveBeenLastCalledWith(2)
        expect(wrapper.get('[data-testid="finance-dues-entries"]').text()).toContain('Anna Schmidt')
        expect(wrapper.find('[data-testid="finance-dues-fee-reminded"]').exists()).toBe(false)
    })

    it('marks a member who left with the day and the open rest', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.VIEWER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-dues-period-edit"]').exists()).toBe(false)
        const badge = wrapper.get('[data-testid="finance-dues-left-21"]').text()
        expect(badge).toContain('02.05.2026')
        expect(badge).toContain('40,00')
        expect(wrapper.find('[data-testid="finance-dues-left-22"]').exists()).toBe(false)
    })

    it('shows a bookkeeper that the payers decide, offers correcting the period and letting go but no removal and no members by hand', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-dues-period-hint"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-dues-period-edit"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-dues-plan-add"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-dues-menu-22-trigger"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="finance-dues-waive-22"]')).not.toBeNull()
        expect(document.querySelector('[data-testid="finance-dues-remove-22"]')).toBeNull()
    })

    it('archives the fee and offers removal only while it opened no period', async () => {
        api.archiveDuesFee.mockResolvedValue(createFinanceDuesFee({id: 3, active: false}))
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        await wrapper.get('[data-testid="finance-dues-fee-menu-trigger"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="finance-dues-fee-delete"]')).toBeNull()
        ;(document.querySelector('[data-testid="finance-dues-fee-archive"]') as HTMLElement).click()
        await flushPromises()

        expect(api.archiveDuesFee).toHaveBeenCalledWith(3)
        expect(wrapper.find('[data-testid="finance-dues-fee-archived"]').exists()).toBe(true)
    })

    it('shows a fee without a period that none opened yet, and offers its removal', async () => {
        api.getDuesFee.mockResolvedValue(createFinanceDuesFee({id: 3, periods: []}))
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-dues-fee-no-period"]').exists()).toBe(true)
        expect(api.listDuesEntries).not.toHaveBeenCalled()
        await wrapper.get('[data-testid="finance-dues-fee-menu-trigger"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="finance-dues-fee-delete"]')).not.toBeNull()
    })
})
