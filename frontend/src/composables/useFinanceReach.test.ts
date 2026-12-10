/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {AccountAccess, type FinanceReachedPartnerAccount, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import type {FinanceSource} from '@/components/finance/financeSource'
import {createFinanceAccount, createFinanceFund} from '@/test/mocks/factories'
import {useFinanceReach} from './useFinanceReach'

const GIRO: ReadableAccount = {account: createFinanceAccount({id: 1}), access: AccountAccess.BOOKKEEPER, fundId: null}
const YOUTH: ReadableFund = {account: createFinanceAccount({id: 2}), fund: createFinanceFund({id: 5}), access: AccountAccess.BOOKKEEPER}
const CAMP = {id: 9, access: AccountAccess.BOOKKEEPER} as FinanceReachedPartnerAccount

const api = vi.hoisted(() => ({
    listReadableAccounts: vi.fn(async (): Promise<ReadableAccount[]> => []),
    listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
}))
const federation = vi.hoisted(() => ({
    listReachedPartnerAccounts: vi.fn(async (): Promise<FinanceReachedPartnerAccount[]> => []),
}))
vi.mock('@/api/finance', () => api)
vi.mock('@/api/financeFederation', () => federation)
vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => true, isModuleEnabled: () => true}),
}))

beforeEach(() => {
    vi.clearAllMocks()
    api.listReadableAccounts.mockResolvedValue([GIRO])
    api.listMyFunds.mockResolvedValue([YOUTH])
    federation.listReachedPartnerAccounts.mockResolvedValue([CAMP])
})

/** The reach a view loads once: own accounts and funds, partners' accounts only where asked for. */
describe('useFinanceReach', () => {
    it('loads the accounts and funds without asking for partners, and books on both', async () => {
        const {reach, bookkeeping, keepsWhole, managesFinances, load} = useFinanceReach()

        await load()

        expect(federation.listReachedPartnerAccounts).not.toHaveBeenCalled()
        expect(reach.value.partners).toEqual([])
        expect(bookkeeping.value.map(account => account.id)).toEqual([1, 2])
        expect(keepsWhole.value).toBe(true)
        expect(managesFinances.value).toBe(true)
    })

    it('loads the partners\' accounts where the view asks for them', async () => {
        const {bookablePartnerAccounts, load} = useFinanceReach(undefined, {partners: true})

        const loaded = await load()

        expect(loaded.partners).toEqual([CAMP])
        expect(bookablePartnerAccounts.value).toEqual([CAMP])
    })

    it('reaches a partner\'s shared account alone, without own funds or setting up the finances', async () => {
        const shared = {partner: {stationUid: 'st', accountUid: 'acc'}, accounts: vi.fn(async () => [GIRO])} as unknown as FinanceSource
        const {reach, managesFinances, load} = useFinanceReach(shared, {partners: true})

        await load()

        expect(reach.value.accounts).toEqual([GIRO])
        expect(reach.value.funds).toEqual([])
        expect(api.listMyFunds).not.toHaveBeenCalled()
        expect(federation.listReachedPartnerAccounts).not.toHaveBeenCalled()
        expect(managesFinances.value).toBe(false)
    })

    it('counts what cannot be read as nothing', async () => {
        api.listReadableAccounts.mockRejectedValue(new Error('down'))
        api.listMyFunds.mockRejectedValue(new Error('down'))
        const {reach, load} = useFinanceReach()

        await load()

        expect(reach.value.accounts).toEqual([])
        expect(reach.value.funds).toEqual([])
    })

    it('fails a required load on a failing account list', async () => {
        api.listReadableAccounts.mockRejectedValue(new Error('down'))
        const {load} = useFinanceReach()

        await expect(load({required: true})).rejects.toThrow('down')
    })

    it('reads the funds only for a reader who keeps the books of no whole account, where asked', async () => {
        const {reach, load} = useFinanceReach()

        await load({fundsUnlessWhole: true})
        expect(api.listMyFunds).not.toHaveBeenCalled()
        expect(reach.value.funds).toEqual([])

        api.listReadableAccounts.mockResolvedValue([{...GIRO, access: AccountAccess.VIEWER}])
        await load({fundsUnlessWhole: true})
        expect(api.listMyFunds).toHaveBeenCalledOnce()
        expect(reach.value.funds).toEqual([YOUTH])
    })
})
