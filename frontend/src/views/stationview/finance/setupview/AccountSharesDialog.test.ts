/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {FinanceShareLevel} from '@/api/generated/schema'
import {createFinanceAccount} from '@/test/mocks/factories'
import AccountSharesDialog from './AccountSharesDialog.vue'

const api = vi.hoisted(() => ({
    listAccountShares: vi.fn(),
    listSharePartners: vi.fn(),
    shareAccount: vi.fn(),
    unshareAccount: vi.fn(async () => []),
}))

vi.mock('@/api/financeFederation', () => api)

const ACCOUNT = createFinanceAccount({id: 4, name: 'Girokonto'})

async function dialog() {
    const view = await mountSuspended(AccountSharesDialog, {
        props: {modelValue: true, account: ACCOUNT},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return view
}

/** Sharing an account with partner stations from the setup. */
describe('AccountSharesDialog', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listAccountShares.mockResolvedValue([])
        api.listSharePartners.mockResolvedValue([{partnerId: 2, stationUid: 'st-2', name: 'Wache Nord'}])
        api.shareAccount.mockResolvedValue([{partnerId: 2, partnerStationUid: 'st-2', partnerName: 'Wache Nord', level: FinanceShareLevel.MANAGER}])
    })

    it('points out that the payees and the members\' bank details cross before an account is shared to keep the books', async () => {
        const view = await dialog()
        expect(view.find('[data-testid="finance-account-share-manager-notice"]').exists()).toBe(false)

        await view.get('[data-testid="finance-account-share-partner"]').setValue('2')
        await view.get('[data-testid="finance-account-share-level"]').setValue(FinanceShareLevel.MANAGER)

        expect(view.get('[data-testid="finance-account-share-manager-notice"]').text()).toContain('Bankverbindungen eurer Mitglieder')
        await view.get('[data-testid="finance-account-share-submit"]').trigger('click')
        await flushPromises()

        expect(api.shareAccount).toHaveBeenCalledWith(4, 2, FinanceShareLevel.MANAGER)
        expect(view.get('[data-testid="finance-account-share-2"]').text()).toContain('Wache Nord')
    })

    it('points to switching the finances on where no partner shares them', async () => {
        api.listSharePartners.mockResolvedValue([])
        const view = await dialog()

        expect(view.find('[data-testid="finance-account-shares-no-partners"]').exists()).toBe(true)
        expect(view.get('[data-testid="finance-account-share-submit"]').attributes('disabled')).toBeDefined()
    })
})
