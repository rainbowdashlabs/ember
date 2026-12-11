/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {menuEntry} from '@/test/actionsMenu'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import type {FundSetup} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund, createFinanceHolder} from '@/test/mocks/factories'
import {emptyRestriction} from '@/components/input/restriction'
import FundsDialog from './FundsDialog.vue'

const api = vi.hoisted(() => ({
    listFundSetups: vi.fn(),
    createFund: vi.fn(async () => ({})),
    updateFund: vi.fn(async () => ({})),
    setFundArchived: vi.fn(async () => ({})),
    removeFund: vi.fn(async () => {}),
}))

vi.mock('@/api/finance', () => api)

const ACCOUNT = createFinanceAccount({id: 4, name: 'Girokonto'})
const HOLDERS = [createFinanceHolder({id: 1, name: 'Förderverein'}), createFinanceHolder({id: 2, name: 'Jugendfeuerwehr'})]

function setup(id: number, name: string, holderId: number): FundSetup {
    return {fund: createFinanceFund({id, accountId: 4, name, holderId, openingBalanceCents: 1000}), bookkeepers: emptyRestriction(), viewers: emptyRestriction()}
}

const mounted: VueWrapper[] = []

afterEach(() => mounted.splice(0).forEach(view => view.unmount()))

async function dialog() {
    const view = await mountFinancePage(FundsDialog, {
        props: {modelValue: true, account: ACCOUNT, holders: HOLDERS, choices: {groups: [], tags: [], members: []}},
    })
    mounted.push(view)
    await flushPromises()
    return view
}

/** The funds of an account and adding one from the setup. */
describe('FundsDialog', () => {
    beforeEach(() => vi.clearAllMocks())

    it('lists the first fund of an account with a hint to add another, without archiving or removing it', async () => {
        api.listFundSetups.mockResolvedValue([setup(5, 'Girokonto', 1)])
        const view = await dialog()

        expect(view.get('[data-testid="finance-fund-5"]').text()).toContain('Girokonto')
        expect(view.find('[data-testid="finance-fund-add-hint"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-fund-add"]').exists()).toBe(true)
        expect((await menuEntry(view, 'finance-fund-menu-5', 'finance-fund-share-5')).exists()).toBe(true)
        expect(document.body.querySelector('[data-testid="finance-fund-archive-5"]')).toBeNull()
        expect(document.body.querySelector('[data-testid="finance-fund-remove-5"]')).toBeNull()
    })

    it('drops the hint once the account has a second fund, which can be removed', async () => {
        api.listFundSetups.mockResolvedValue([setup(5, 'Girokonto', 1), setup(6, 'Jugendfeuerwehr', 2)])
        const view = await dialog()

        expect(view.find('[data-testid="finance-fund-add-hint"]').exists()).toBe(false)
        expect((await menuEntry(view, 'finance-fund-menu-6', 'finance-fund-remove-6')).exists()).toBe(true)
    })

    it('adds a fund of another holder with its share of the opening balance', async () => {
        api.listFundSetups.mockResolvedValue([setup(5, 'Förderverein', 1)])
        const view = await dialog()

        await view.get('[data-testid="finance-fund-add"]').trigger('click')
        await view.get('[data-testid="finance-fund-name"]').setValue('Jugendfeuerwehr')
        await view.get('[data-testid="finance-fund-holder"]').setValue('2')
        await view.get('[data-testid="finance-fund-opening"]').setValue('250,00')
        await view.get('[data-testid="finance-fund-save"]').trigger('click')
        await flushPromises()

        expect(api.createFund).toHaveBeenCalledWith(4, expect.objectContaining({name: 'Jugendfeuerwehr', holderId: 2, openingBalanceCents: 25000}))
    })
})
