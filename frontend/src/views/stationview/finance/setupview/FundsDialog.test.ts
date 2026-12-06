/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {FundSetup} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund, createFinanceHolder} from '@/test/mocks/factories'
import {emptyRestriction} from '@/components/input/restriction'
import FundsDialog from './FundsDialog.vue'

const api = vi.hoisted(() => ({
    listFundSetups: vi.fn(),
    splitAccount: vi.fn(async () => ({})),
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

async function dialog() {
    const view = await mountSuspended(FundsDialog, {
        props: {modelValue: true, account: ACCOUNT, holders: HOLDERS, choices: {groups: [], tags: [], members: []}},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return view
}

/** Splitting an account into funds and adding one from the setup. */
describe('FundsDialog', () => {
    beforeEach(() => vi.clearAllMocks())

    it('offers to split an account that is not split, and lists the funds after', async () => {
        api.listFundSetups.mockResolvedValueOnce([]).mockResolvedValue([setup(5, 'Förderverein', 1)])
        const view = await dialog()

        await view.get('[data-testid="finance-fund-split"]').trigger('click')
        expect(api.splitAccount).not.toHaveBeenCalled()
        await view.get('[data-testid="finance-fund-split-confirm"]').trigger('click')
        await flushPromises()

        expect(api.splitAccount).toHaveBeenCalledWith(4)
        expect(view.get('[data-testid="finance-fund-5"]').text()).toContain('Förderverein')
        expect(view.find('[data-testid="finance-fund-remove-5"]').exists()).toBe(false)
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
