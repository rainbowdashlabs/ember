/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, AccountKind, type ReadableAccount} from '@/api/generated/schema'
import {createFinanceAccount} from '@/test/mocks/factories'
import AccountsView from './AccountsView.vue'

const listReadableAccounts = vi.fn(async (): Promise<ReadableAccount[]> => [])

vi.mock('@/api/finance', () => ({listReadableAccounts: () => listReadableAccounts()}))

const reader = {managesFinances: false}

vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => reader.managesFinances, isModuleEnabled: () => true}),
}))

/**
 * The accounts a member reaches: what each row shows, and where a finance manager reaching none is
 * sent, since setting accounts up does not show them.
 */
describe('AccountsView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        reader.managesFinances = false
    })

    it('shows the IBAN of a bank account in blocks of four and whether the reader keeps its books', async () => {
        listReadableAccounts.mockResolvedValueOnce([
            {account: createFinanceAccount({name: 'Girokonto', kind: AccountKind.BANK, iban: 'DE89370400440532013000'}), access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: createFinanceAccount({name: 'Kasse', archived: true}), access: AccountAccess.VIEWER, fundId: null},
        ])

        const view = await mountSuspended(AccountsView)
        await flushPromises()

        const rows = view.findAll('[data-testid="finance-account-row"]')
        expect(rows).toHaveLength(2)
        expect(rows[0]!.text()).toContain('DE89 3704 0044 0532 0130 00')
        expect(rows[0]!.text()).toContain('Führt die Bücher')
        expect(rows[1]!.text()).toContain('Archiviert')
        expect(rows[1]!.text()).toContain('Darf einsehen')
    })

    it('leaves a member reaching no account with the empty list alone', async () => {
        const view = await mountSuspended(AccountsView)
        await flushPromises()

        expect(view.find('[data-testid="finance-accounts-empty"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-accounts-to-setup"]').exists()).toBe(false)
    })

    it('sends a finance manager reaching no account to the setup', async () => {
        reader.managesFinances = true

        const view = await mountSuspended(AccountsView)
        await flushPromises()

        expect(view.find('[data-testid="finance-accounts-to-setup"]').exists()).toBe(true)
    })
})
