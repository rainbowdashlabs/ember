/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {AccountAccess, type Counterparty, type MemberBankDetails, type ReadableFund} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund} from '@/test/mocks/factories'
import AddressBookView from './AddressBookView.vue'
import {counterpartyRequest, counterpartyDraft} from './addressbookview/counterparties'

const api = vi.hoisted(() => ({
    listCounterparties: vi.fn(),
    listReadableAccounts: vi.fn(async () => [{account: {id: 1}, access: 'BOOKKEEPER'}]),
    createCounterparty: vi.fn(),
    updateCounterparty: vi.fn(),
    removeCounterparty: vi.fn(),
    setCounterpartyArchived: vi.fn(async () => ({})),
    counterpartyPaymentCodePath: (id: number) => `/finance/counterparties/${id}/payment-code`,
    memberPaymentCodePath: (id: number) => `/finance/members/${id}/payment-code`,
    getPaymentCode: vi.fn(),
    listMemberBanks: vi.fn(async (): Promise<MemberBankDetails[]> => []),
    saveMemberBank: vi.fn(async () => ({})),
    removeMemberBank: vi.fn(async () => {}),
    listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
    getCounterparty: vi.fn(),
    getMemberBank: vi.fn(),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/stationMembers', () => ({
    listCompletions: vi.fn(async () => [
        {id: 7, name: 'Paul Becker', memberUid: 'u7', stationUid: 's', stationName: null, nameColor: null, displayTag: null},
        {id: 8, name: 'Anna Schulz', memberUid: 'u8', stationUid: 's', stationName: null, nameColor: null, displayTag: null},
    ]),
}))

function entry(id: number, name: string, parts: Partial<Counterparty> = {}): Counterparty {
    return {id, stationId: 's', name, iban: null, bic: null, address: '', email: null, note: '', archived: false, createdAt: '2026-01-01T00:00:00Z', ...parts}
}

/** The address book: its entries, the payment code only where there is an IBAN, and who it is for. */
describe('AddressBookView', () => {
    beforeEach(() => vi.clearAllMocks())

    it('lists the entries with the IBAN grouped, and offers a payment code only with an IBAN', async () => {
        api.listCounterparties.mockResolvedValue([entry(1, 'Gemeinde', {iban: 'DE89370400440532013000'}), entry(2, 'Bäckerei')])

        const view = await mountFinancePage(AddressBookView)

        const rows = view.findAll('[data-testid="finance-counterparty-row"]')
        expect(rows).toHaveLength(2)
        expect(view.text()).toContain('DE89 3704 0044 0532 0130 00')
        expect(view.get('[data-testid="finance-counterparty-code-1"]').attributes('disabled')).toBeUndefined()
        expect(view.get('[data-testid="finance-counterparty-code-2"]').attributes('disabled')).toBeDefined()
    })

    it('puts archived entries last, whatever their name', async () => {
        api.listCounterparties.mockResolvedValue([entry(1, 'Altlieferant Adler', {archived: true}), entry(2, 'Zeltverleih'), entry(3, 'Bäckerei')])

        const view = await mountFinancePage(AddressBookView)

        const rows = view.findAll('[data-testid="finance-counterparty-row"]').map(row => row.text())
        expect(rows[0]).toContain('Bäckerei')
        expect(rows[1]).toContain('Zeltverleih')
        expect(rows[2]).toContain('Altlieferant Adler')
    })

    it('keeps the bank details of members, entering them for one who has none', async () => {
        api.listCounterparties.mockResolvedValue([])
        api.listMemberBanks.mockResolvedValue([{memberId: 7, accountHolder: 'Paul Becker', iban: 'DE89370400440532013000', bic: null, updatedAt: '2026-10-07T17:42:00Z'}])

        const view = await mountFinancePage(AddressBookView)
        await view.findAll('[role="tab"]')[1]!.trigger('click')
        await flushPromises()

        expect(view.text()).toContain('DE89 3704 0044 0532 0130 00')
        expect(view.text()).toContain('keine Bankverbindung')
        expect(view.get('[data-testid="finance-member-bank-code-8"]').attributes('disabled')).toBeDefined()

        await view.get('[data-testid="finance-member-bank-edit-8"]').trigger('click')
        expect((view.get('[data-testid="finance-member-bank-holder-input"]').element as HTMLInputElement).value).toBe('Anna Schulz')
        await view.get('[data-testid="finance-member-bank-iban-input"]').setValue('DE02 1203 0000 0000 2020 51')
        await view.get('[data-testid="finance-member-bank-save"]').trigger('click')
        await flushPromises()

        expect(api.saveMemberBank).toHaveBeenCalledWith(8, {accountHolder: 'Anna Schulz', iban: 'DE02120300000000202051', bic: null})
    })

    it('does not ask for the address book of a reader who keeps the books of no account', async () => {
        api.listReadableAccounts.mockResolvedValueOnce([{account: {id: 1}, access: 'VIEWER'}])

        const view = await mountFinancePage(AddressBookView)

        expect(view.find('[data-testid="finance-address-book-closed"]').exists()).toBe(true)
        expect(api.listCounterparties).not.toHaveBeenCalled()
    })

    it('shows a failing account list as a failure, not as a page for others, and reads no funds of a keeper of a whole account', async () => {
        api.listReadableAccounts.mockRejectedValueOnce({response: {status: 500, data: {}}})

        const view = await mountFinancePage(AddressBookView)

        expect(view.find('[data-testid="finance-address-book-closed"]').exists()).toBe(false)
        expect(api.listCounterparties).not.toHaveBeenCalled()
        view.unmount()

        await mountFinancePage(AddressBookView)
        expect(api.listMyFunds).not.toHaveBeenCalled()
    })

    it('shows a reader who keeps no books that the page is not for them', async () => {
        api.listCounterparties.mockRejectedValue({response: {status: 403, data: {code: 'FI-038'}}})

        const view = await mountFinancePage(AddressBookView)

        expect(view.get('[data-testid="finance-address-book-closed"]').text()).toContain('die bei einem Konto oder Topf die Bücher führen')
        expect(view.find('[data-testid="finance-counterparty-create"]').exists()).toBe(false)
    })

    it('shows a fund bookkeeper the names, opens a payee\'s bank details on request and offers no changes', async () => {
        api.listReadableAccounts.mockResolvedValueOnce([])
        api.listMyFunds.mockResolvedValueOnce([{account: createFinanceAccount({id: 1}), fund: createFinanceFund({id: 3}), access: AccountAccess.BOOKKEEPER}])
        api.listCounterparties.mockResolvedValue([entry(1, 'Zeltverleih', {iban: ''}), entry(2, 'Bäckerei')])
        api.getCounterparty.mockResolvedValue(entry(1, 'Zeltverleih', {iban: 'DE89370400440532013000', note: 'Rabatt'}))

        const view = await mountFinancePage(AddressBookView)

        expect(view.find('[data-testid="finance-counterparty-create"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-counterparty-menu-1"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-counterparty-details-2"]').exists()).toBe(false)
        await view.get('[data-testid="finance-counterparty-details-1"]').trigger('click')
        await flushPromises()
        expect(api.getCounterparty).toHaveBeenCalledWith(1)
        expect(view.get('[data-testid="finance-counterparty-shown"]').text()).toContain('DE89 3704 0044 0532 0130 00')
        view.unmount()
    })

    it('archives an entry and loads the book again', async () => {
        api.listCounterparties.mockResolvedValue([entry(1, 'Gemeinde')])

        const view = await mountFinancePage(AddressBookView)
        await view.get('[data-testid="finance-counterparty-menu-1-trigger"]').trigger('click')
        await flushPromises()
        document.querySelector<HTMLElement>('[data-testid="finance-counterparty-archive-1"]')?.click()
        await flushPromises()
        await flushPromises()

        expect(api.setCounterpartyArchived).toHaveBeenCalledWith(1, true)
        expect(api.listCounterparties).toHaveBeenCalledTimes(2)
    })
})

describe('counterpartyRequest', () => {
    it('sends the IBAN compact and an empty field as not given', () => {
        expect(counterpartyRequest({...counterpartyDraft(null), name: ' Gemeinde ', iban: 'de89 3704 0044 0532 0130 00'})).toEqual({
            name: 'Gemeinde', iban: 'DE89370400440532013000', bic: null, address: null, email: null, note: null,
        })
    })
})
