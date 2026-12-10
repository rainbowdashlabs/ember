/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {CategoryDirection, DuesJoinRule} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createFinanceDuesFee, createGroup, createTag} from '@/test/mocks/factories'
import DuesFeeDialog from './DuesFeeDialog.vue'
import {NO_REACH} from '@/components/finance/reach'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async () => []),
    createDuesFee: vi.fn(async (request: unknown) => request),
    updateDuesFee: vi.fn(async (_id: number, change: unknown) => change),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/financeFederation', () => ({getFederatedSettings: vi.fn(), listReachedPartnerAccounts: vi.fn(async () => [])}))

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

beforeEach(() => {
    vi.clearAllMocks()
})

async function dialog(fee: ReturnType<typeof createFinanceDuesFee> | null, today: string): Promise<VueWrapper> {
    view = await mountFinancePage(DuesFeeDialog, {
        props: {
            modelValue: true,
            reach: NO_REACH,
            fee,
            accounts: [createFinanceAccount({id: 1})],
            categories: [createFinanceCategory({id: 1, direction: CategoryDirection.INCOME})],
            choices: {groups: [createGroup({id: 4, name: 'Jugend'})], tags: [createTag({id: 7, name: 'Fördermitglied'})], members: []},
            today,
            onSaved: () => {},
        },
    })
    return view
}

function checked(wrapper: VueWrapper, testId: string): boolean {
    return (wrapper.get(`[data-testid="${testId}"]`).element as HTMLInputElement).checked
}

/** The fee dialog: its dates as day and month, the first year by the A8 rule, the join rule, and rates by group or tag. */
describe('DuesFeeDialog', () => {
    it('sets up a fee with its dates, join rule and a rate for a tag, the first year left to the server', async () => {
        const wrapper = await dialog(null, '2026-01-02')

        expect(checked(wrapper, 'finance-dues-fee-first-year-2026')).toBe(true)
        await wrapper.get('[data-testid="finance-dues-fee-name"]').setValue('Mitgliedsbeitrag')
        await wrapper.get('[data-testid="finance-dues-plan-category"]').setValue('1')
        await wrapper.get('[data-testid="finance-dues-fee-amount"]').setValue('60')
        await wrapper.get('[data-testid="finance-dues-fee-due-day"]').setValue('30')
        await wrapper.get('[data-testid="finance-dues-fee-due-month"]').setValue('4')
        await wrapper.get('[data-testid="finance-dues-fee-join-rule-JOINING_YEAR"]').setValue(true)
        await wrapper.get('[data-testid="finance-dues-rate-add"]').trigger('click')
        await wrapper.get('[data-testid="finance-dues-rate-target"]').setValue('tag-7')
        await wrapper.get('[data-testid="finance-dues-rate-amount"]').setValue('30')
        await wrapper.get('[data-testid="finance-dues-fee-save"]').trigger('click')
        await flushPromises()

        expect(api.createDuesFee).toHaveBeenCalledWith(expect.objectContaining({
            accountId: 1, categoryId: 1, name: 'Mitgliedsbeitrag', amountCents: 6000, requestMonth: 1, requestDay: 15, dueMonth: 4, dueDay: 30,
            joinRule: DuesJoinRule.JOINING_YEAR, firstYear: null, rates: [{groupId: null, tagId: 7, amountCents: 3000}],
        }))
    })

    it('starts next year once this year\'s request date has passed, and sends this year when it is chosen', async () => {
        const wrapper = await dialog(null, '2026-06-01')

        expect(checked(wrapper, 'finance-dues-fee-first-year-2027')).toBe(true)
        await wrapper.get('[data-testid="finance-dues-fee-first-year-2026"]').setValue(true)
        await wrapper.get('[data-testid="finance-dues-fee-name"]').setValue('Mitgliedsbeitrag')
        await wrapper.get('[data-testid="finance-dues-plan-category"]').setValue('1')
        await wrapper.get('[data-testid="finance-dues-fee-amount"]').setValue('60')
        await wrapper.get('[data-testid="finance-dues-fee-save"]').trigger('click')
        await flushPromises()

        expect(api.createDuesFee).toHaveBeenCalledWith(expect.objectContaining({firstYear: 2026}))
    })

    it('changes a fee with its target fixed, its first year fixed once a period opened, and its tag rate kept', async () => {
        const fee = createFinanceDuesFee({id: 3, firstYear: 2026, rates: [{groupId: null, tagId: 7, amountCents: 3000}]})
        const wrapper = await dialog(fee, '2026-06-01')

        expect(wrapper.get('[data-testid="finance-dues-plan-account"]').attributes('disabled')).toBeDefined()
        expect(wrapper.get('[data-testid="finance-dues-fee-first-year-2026"]').attributes('disabled')).toBeDefined()
        expect(checked(wrapper, 'finance-dues-fee-first-year-2026')).toBe(true)
        await wrapper.get('[data-testid="finance-dues-fee-save"]').trigger('click')
        await flushPromises()

        expect(api.updateDuesFee).toHaveBeenCalledWith(3, expect.objectContaining({firstYear: 2026, rates: [{groupId: null, tagId: 7, amountCents: 3000}]}))
    })

    it('lets the first year change while the fee opened no period', async () => {
        const wrapper = await dialog(createFinanceDuesFee({id: 3, firstYear: 2027, periods: []}), '2026-06-01')

        expect(wrapper.get('[data-testid="finance-dues-fee-first-year-2026"]').attributes('disabled')).toBeUndefined()
    })
})
