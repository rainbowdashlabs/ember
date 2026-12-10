/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {AccountAccess, CategoryDirection} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createFinanceDuesPlan} from '@/test/mocks/factories'
import DuesPlanDialog from './DuesPlanDialog.vue'
import {NO_REACH} from '@/components/finance/reach'

const api = vi.hoisted(() => ({
    listFunds: vi.fn(async () => []),
    listMyFunds: vi.fn(async () => []),
    createDuesPlan: vi.fn(async (request: unknown) => request),
    updateDuesPlan: vi.fn(async (_id: number, change: unknown) => change),
}))
const federation = vi.hoisted(() => ({
    getFederatedSettings: vi.fn(),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/financeFederation', () => federation)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

/** The dues plan dialog lets members set their own dues through its switch. */
describe('DuesPlanDialog', () => {
    it('saves the switch that lets members pay more', async () => {
        const plan = createFinanceDuesPlan({accountId: 1, categoryId: 1})
        view = await mountFinancePage(DuesPlanDialog, {
            props: {
                modelValue: true,
                reach: NO_REACH,
                plan,
                accounts: [createFinanceAccount({id: 1})],
                categories: [createFinanceCategory({id: 1})],
                choices: {groups: [], tags: [], members: []},
                today: '2026-01-15',
                onSaved: () => {},
            },
        })

        await view.get('[data-testid="finance-dues-plan-members-raise"] button[role="switch"]').trigger('click')
        await view.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()

        expect(api.updateDuesPlan).toHaveBeenCalledWith(plan.id, expect.objectContaining({membersRaise: true}))
    })

    it('asks the day from which a fee for an appointment is asked, not after its due date, and offers it nowhere else', async () => {
        const plan = createFinanceDuesPlan({accountId: 1, categoryId: 1, sourceEventId: 17, sourceEventDate: '2027-07-10', dueOn: '2027-06-30'})
        view = await mountFinancePage(DuesPlanDialog, {
            props: {
                modelValue: true, reach: NO_REACH, plan, accounts: [createFinanceAccount({id: 1})],
                categories: [createFinanceCategory({id: 1})], choices: {groups: [], tags: [], members: []}, today: '2026-01-15', onSaved: () => {},
            },
        })

        await view.get('[data-testid="finance-dues-plan-requested-from"]').setValue('2027-07-01')
        expect(view.get('[data-testid="finance-dues-plan-problem"]').text()).toBe('Der Beitrag wird spätestens ab seiner Fälligkeit verlangt.')
        await view.get('[data-testid="finance-dues-plan-requested-from"]').setValue('2027-05-01')
        await view.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()

        expect(api.updateDuesPlan).toHaveBeenCalledWith(plan.id, expect.objectContaining({requestedFrom: '2027-05-01'}))
        view.unmount()

        view = await mountFinancePage(DuesPlanDialog, {
            props: {
                modelValue: true, reach: NO_REACH, plan: createFinanceDuesPlan({accountId: 1, categoryId: 1}), accounts: [createFinanceAccount({id: 1})],
                categories: [createFinanceCategory({id: 1})], choices: {groups: [], tags: [], members: []}, today: '2026-01-15', onSaved: () => {},
            },
        })
        expect(view.find('[data-testid="finance-dues-plan-requested-from"]').exists()).toBe(false)
    })

    it('corrects a period with its year fixed, and neither its name nor its account offered', async () => {
        const period = createFinanceDuesPlan({accountId: 1, categoryId: 1, feeId: 3, year: 2026, name: 'Mitgliedsbeitrag 2026'})
        view = await mountFinancePage(DuesPlanDialog, {
            props: {
                modelValue: true,
                reach: NO_REACH,
                plan: period,
                accounts: [createFinanceAccount({id: 1})],
                categories: [createFinanceCategory({id: 1})],
                choices: {groups: [], tags: [], members: []},
                today: '2026-01-15',
                onSaved: () => {},
            },
        })

        expect(view.find('[data-testid="finance-dues-plan-name"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-dues-plan-account"]').exists()).toBe(false)
        expect(view.get('[data-testid="finance-dues-plan-year"]').attributes('disabled')).toBeDefined()
        await view.get('[data-testid="finance-dues-plan-amount"]').setValue('70')
        await view.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()

        expect(api.updateDuesPlan).toHaveBeenCalledWith(period.id, expect.objectContaining({
            name: 'Mitgliedsbeitrag 2026', year: 2026, amountCents: 7000, categoryId: 1,
        }))
    })

    it('collects on a partner\'s account with a category of the partner, which it reads once the account is chosen', async () => {
        federation.getFederatedSettings.mockResolvedValue({
            yearStartMonth: 1, year: 2026, start: '2026-01-01', end: '2026-12-31',
            categories: [createFinanceCategory({id: 40, name: 'Lagerbeiträge', direction: CategoryDirection.INCOME})],
        })
        view = await mountFinancePage(DuesPlanDialog, {
            props: {
                modelValue: true,
                reach: NO_REACH,
                plan: null,
                accounts: [createFinanceAccount({id: 1})],
                partners: [{id: 9, stationUid: 'st-9', stationName: 'Förderverein', accountUid: 'acc-9', name: 'Giro · Jugendfeuerwehr', access: AccountAccess.BOOKKEEPER}],
                categories: [createFinanceCategory({id: 1, direction: CategoryDirection.INCOME})],
                choices: {groups: [], tags: [], members: []},
                today: '2026-01-15',
                onSaved: () => {},
            },
        })

        await view.get('[data-testid="finance-dues-plan-name"]').setValue('Zeltlager')
        await view.get('[data-testid="finance-dues-plan-account"]').setValue('partner-9')
        await flushPromises()
        expect(federation.getFederatedSettings).toHaveBeenCalledWith('st-9', 'acc-9')
        expect(view.find('[data-testid="finance-dues-plan-partner-hint"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-dues-plan-fund"]').exists()).toBe(false)
        await view.get('[data-testid="finance-dues-plan-category"]').setValue('40')
        await view.get('[data-testid="finance-dues-plan-amount"]').setValue('40')
        await view.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()

        expect(api.createDuesPlan).toHaveBeenCalledWith(expect.objectContaining({partnerAccountId: 9, categoryId: 40, fundId: null}))
        expect(api.createDuesPlan.mock.calls[0]?.[0]).not.toHaveProperty('accountId')
    })
})
