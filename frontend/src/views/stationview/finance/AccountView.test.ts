/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {menuEntry, openMenu} from '@/test/actionsMenu'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {AccountAccess, AccountKind, BookingAction, BudgetVisibility, CategoryDirection, type AccountSummary, type BookingLine, type FinanceFund} from '@/api/generated/schema'
import {createBookingLine, createFinanceAccount, createFinanceCategory, createFinanceFund} from '@/test/mocks/factories'
import {ledgerEndpoints} from '@/api/ledger'
import AccountView from './AccountView.vue'

const SUMMARY: AccountSummary = {
    year: 2026, start: '2026-04-01', end: '2027-04-01', openingCents: 100000, incomeCents: 50000, expenseCents: 20000,
    transferCents: -10000, closingCents: 120000, balanceCents: 120000, closed: false, openingOn: null, openingBalanceCents: 0,
}

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    getReadableAccount: vi.fn(),
    listCounterparties: vi.fn(async () => []),
    listFunds: vi.fn(async (_accountId: number): Promise<FinanceFund[]> => []),
    moveBookingsToFund: vi.fn(async () => 1),
    createTransfer: vi.fn(async () => []),
    updateTransfer: vi.fn(async () => []),
    closeYear: vi.fn(),
    reopenYear: vi.fn(),
    listReceiptHolders: vi.fn(async (): Promise<{id: number, name: string, expired: boolean}[]> => []),
    issueDonationReceipt: vi.fn(async () => ({})),
}))

const ledger = vi.hoisted(() => ({
    summary: vi.fn(),
    bookings: vi.fn(),
    createBooking: vi.fn(async () => ({})),
    updateBooking: vi.fn(async () => ({})),
    removeBooking: vi.fn(async () => {}),
    setOpening: vi.fn(async () => ({})),
    invoices: vi.fn(async () => []),
    yearState: vi.fn(async (_id: number, year: number) => ({
        year, start: '2026-04-01', end: '2027-04-01', over: false, closed: false, closedAt: null, closedBy: null,
        countedCents: null, closingCents: 120000, inboxInvoices: 0, earlierOpenYear: null, laterClosed: false, reopenings: [],
    })),
    yearReport: vi.fn(),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('@/api/financeChanges', () => ({
    listAccountActivity: vi.fn(async () => []),
    listDeletedBookings: vi.fn(async () => []),
    listChangeHistory: vi.fn(async () => []),
}))
vi.mock('@/api/stationMembers', () => ({
    listCompletions: vi.fn(async () => [{id: 7, name: 'Paul Becker', memberUid: 'u7', stationUid: 's', stationName: null, nameColor: null, displayTag: null}]),
}))
const route = vi.hoisted(() => ({query: {} as Record<string, string>}))
vi.mock('vue-router', async original => {
    const {reactive} = await import('vue')
    const followed = reactive({params: {id: '1'}, query: route.query})
    return {
        ...await original<typeof import('vue-router')>(),
        useRoute: () => {
            followed.query = route.query
            return followed
        },
    }
})

const NBSP = ' '
const ACCOUNT = createFinanceAccount({id: 1, name: 'Girokonto', kind: AccountKind.BANK, iban: 'DE89370400440532013000'})
const DUES = createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})
const GEAR = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
const KEPT = [BookingAction.EDIT, BookingAction.DELETE]
const LINES: BookingLine[] = [
    createBookingLine({id: 10, number: 1, amountCents: 50000, categoryId: 1, counterpartyName: 'Beiträge März'}, {actions: KEPT}),
    createBookingLine({id: 11, number: 2, amountCents: -10000, categoryId: null, transfer: true, counterpartyName: ''}, {otherAccountId: 2, otherAccountName: 'Kasse', actions: KEPT}),
]

const ONLY_FUND = createFinanceFund({id: 30, accountId: 1, name: 'Girokonto'})

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(access: AccountAccess, summary: AccountSummary = SUMMARY): Promise<VueWrapper> {
    api.getReadableAccount.mockResolvedValue({account: ACCOUNT, access})
    ledger.summary.mockImplementation(async (_id: number, year?: number | null) => ({...summary, year: year ?? summary.year}))
    view = await mountFinancePage(AccountView)
    return view
}

beforeEach(() => {
    vi.clearAllMocks()
    route.query = {}
    api.listFunds.mockResolvedValue([ONLY_FUND])
    api.listMyFunds.mockResolvedValue([])
    api.getFinanceSettings.mockResolvedValue({yearStartMonth: 4, currentYear: 2026, currentStart: '2026-04-01', currentEnd: '2027-04-01', budgetVisibility: BudgetVisibility.ACCOUNT_READERS, addressFieldIds: []})
    api.listCategories.mockResolvedValue([DUES, GEAR])
    ledger.bookings.mockResolvedValue(LINES)
    api.listReceiptHolders.mockResolvedValue([])
})

describe('an account with two funds', () => {
    const FIRST = createFinanceFund({id: 31, name: 'Förderverein'})
    const YOUTH = createFinanceFund({id: 32, name: 'Jugendfeuerwehr'})

    it('shows a tab per fund, reads one fund alone, and moves a booking to another fund', async () => {
        api.listFunds.mockResolvedValue([FIRST, YOUTH])
        ledger.bookings.mockResolvedValue([createBookingLine({id: 40, number: 5, amountCents: 3000, categoryId: 1, fundId: 31}, {actions: [...KEPT, BookingAction.MOVE]})])
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        const tabs = wrapper.findAll('[data-testid="finance-account-funds"] [role="tab"]').map(tab => tab.text())
        expect(tabs).toEqual(['Ganzes Konto', 'Förderverein', 'Jugendfeuerwehr'])
        await wrapper.findAll('[data-testid="finance-account-funds"] [role="tab"]')[2]?.trigger('click')
        await flushPromises()
        expect(ledger.bookings).toHaveBeenLastCalledWith(1, 2026, 32)
        expect(ledgerEndpoints).toHaveBeenCalledWith(expect.objectContaining({ledger: '/finance'}))
        await (await menuEntry(wrapper, 'finance-booking-menu-40', 'finance-booking-move-40')).trigger('click')
        await wrapper.get('[data-testid="finance-booking-move-submit"]').trigger('click')
        await flushPromises()
        expect(api.moveBookingsToFund).toHaveBeenCalledWith(1, 32, [40])
    })

    it('moves several selected bookings to another fund at once, leaving those already there', async () => {
        api.listFunds.mockResolvedValue([FIRST, YOUTH])
        ledger.bookings.mockResolvedValue([
            createBookingLine({id: 40, number: 5, amountCents: 3000, categoryId: 1, fundId: 31}, {actions: [...KEPT, BookingAction.MOVE]}),
            createBookingLine({id: 41, number: 6, amountCents: 2000, categoryId: 1, fundId: 32}, {actions: [...KEPT, BookingAction.MOVE]}),
            createBookingLine({id: 42, number: 7, amountCents: 1000, categoryId: 1, fundId: 31}, {actions: KEPT}),
        ])
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(wrapper.find('[data-testid="finance-booking-select-42"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-booking-move-selected"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-booking-select-all"]').setValue(true)
        expect(wrapper.get('[data-testid="finance-booking-selection"]').text()).toContain('2 ausgewählt')
        await wrapper.get('[data-testid="finance-booking-move-selected"]').trigger('click')
        await wrapper.get('[data-testid="finance-booking-move-target"]').setValue('32')
        await wrapper.get('[data-testid="finance-booking-move-submit"]').trigger('click')
        await flushPromises()

        expect(api.moveBookingsToFund).toHaveBeenCalledWith(1, 32, [40])
        expect(wrapper.find('[data-testid="finance-booking-selection"]').exists()).toBe(false)
    })

    it('moves money from the one fund the reader keeps to a fund they keep on another account', async () => {
        route.query = {fund: '32'}
        const youth = createFinanceAccount({id: 3, name: 'Jugend'})
        const camp = createFinanceFund({id: 41, accountId: 3, name: 'Zeltlager'})
        api.listFunds.mockRejectedValue(new Error('not the whole account'))
        api.listReadableAccounts.mockResolvedValue([])
        api.listMyFunds.mockResolvedValue([
            {account: ACCOUNT, fund: YOUTH, access: AccountAccess.BOOKKEEPER},
            {account: youth, fund: camp, access: AccountAccess.BOOKKEEPER},
        ])
        const wrapper = await page(AccountAccess.VIEWER)
        await wrapper.get('[data-testid="finance-transfer-create"]').trigger('click')

        const offered = wrapper.get('[data-testid="finance-transfer-target"]').findAll('option').map(option => option.text())
        expect(offered).toEqual(['Konto wählen', 'Jugend'])
        await wrapper.get('[data-testid="finance-transfer-target"]').setValue('3')
        await flushPromises()
        await wrapper.get('[data-testid="finance-transfer-amount"]').setValue('50')
        await wrapper.get('[data-testid="finance-transfer-submit"]').trigger('click')
        await flushPromises()

        expect(api.createTransfer).toHaveBeenCalledWith(expect.objectContaining({
            fromAccountId: 1, fromFundId: 32, toAccountId: 3, toFundId: 41, amountCents: 5000,
        }))
    })

    it('sets the start of the books from the whole account only, with the whole account\'s balance', async () => {
        api.listFunds.mockResolvedValue([FIRST, YOUTH])
        ledger.summary.mockImplementation(async (_id: number, year?: number | null, fundId?: number | null) =>
            ({...SUMMARY, year: year ?? SUMMARY.year, openingOn: null, openingBalanceCents: fundId ? 1500 : 10000}))
        api.getReadableAccount.mockResolvedValue({account: ACCOUNT, access: AccountAccess.BOOKKEEPER})
        view = await mountFinancePage(AccountView)

        await view.get('[data-testid="finance-opening-open"]').trigger('click')
        expect((view.get('[data-testid="finance-opening-amount"]').element as HTMLInputElement).value).toBe('100,00')
        await view.findAll('[data-testid="finance-account-funds"] [role="tab"]')[2]?.trigger('click')
        await flushPromises()
        expect(view.find('[data-testid="finance-opening-open"]').exists()).toBe(false)
    })

    it('shows whoever keeps one fund only that fund and its reports, without statements, the start of the books or the year close', async () => {
        route.query = {fund: '32'}
        api.listFunds.mockRejectedValue(new Error('not the whole account'))
        api.listMyFunds.mockResolvedValue([{account: ACCOUNT, fund: YOUTH, access: AccountAccess.BOOKKEEPER}])
        const wrapper = await page(AccountAccess.VIEWER)

        expect(ledger.yearState).not.toHaveBeenCalled()

        expect(api.getReadableAccount).not.toHaveBeenCalled()
        expect(ledger.bookings).toHaveBeenCalledWith(1, null, 32)
        expect(wrapper.find('[data-testid="finance-booking-create"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-statement-open"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-opening-open"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-transfer-create"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-account-funds"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-year-close-open"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-year-report"]').exists()).toBe(true)
    })

    it('offers the year report of the holder of the fund shown, where the reader reads all it holds', async () => {
        route.query = {fund: '32'}
        api.listFunds.mockRejectedValue(new Error('not the whole account'))
        api.listMyFunds.mockResolvedValue([{account: ACCOUNT, fund: YOUTH, access: AccountAccess.BOOKKEEPER}])
        api.listReportableHolders.mockResolvedValue([{id: YOUTH.holderId, name: 'Jugendverein'}])
        const wrapper = await page(AccountAccess.VIEWER)

        expect(wrapper.get('[data-testid="finance-year-holder-report"]').text()).toContain('Jugendverein')
    })

    it('shows a fund keeper that a booking comes from a statement, without the link they could not follow', async () => {
        route.query = {fund: '32'}
        api.listFunds.mockRejectedValue(new Error('not the whole account'))
        api.listMyFunds.mockResolvedValue([{account: ACCOUNT, fund: YOUTH, access: AccountAccess.BOOKKEEPER}])
        ledger.bookings.mockResolvedValue([createBookingLine({id: 17, number: 4, amountCents: -1500, categoryId: 2, fundId: 32}, {statementId: 8, statementLineId: 81, actions: KEPT})])
        const wrapper = await page(AccountAccess.VIEWER)
        await wrapper.get('[data-testid="finance-booking-edit-17"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-booking-from-statement"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-booking-statement-link"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-booking-amount"]').attributes('disabled')).toBeDefined()
    })
})

describe('a fund kept by a reader of the whole account', () => {
    it('books on the fund whose books the reader keeps, on its tab only', async () => {
        const first = createFinanceFund({id: 41, name: 'Förderverein'})
        const youth = createFinanceFund({id: 42, name: 'Jugend'})
        api.listFunds.mockResolvedValue([first, youth])
        api.listMyFunds.mockResolvedValue([{account: ACCOUNT, fund: youth, access: AccountAccess.BOOKKEEPER}])
        const wrapper = await page(AccountAccess.VIEWER)

        expect(wrapper.find('[data-testid="finance-booking-create"]').exists()).toBe(false)
        await wrapper.findAll('[data-testid="finance-account-funds"] [role="tab"]')[2]?.trigger('click')
        await flushPromises()
        expect(wrapper.find('[data-testid="finance-booking-create"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-statement-open"]').exists()).toBe(false)
    })
})

describe('the account page', () => {
    it('shows the year, the summary and the bookings, a transfer named by the other account', async () => {
        const wrapper = await page(AccountAccess.VIEWER)

        expect(wrapper.get('[data-testid="finance-year-label"]').text()).toBe('Geschäftsjahr 2026/27')
        expect(wrapper.text()).toContain('01.04.2026 bis 31.03.2027')
        expect(wrapper.get('[data-testid="finance-summary-closing"]').text()).toContain(`1.200,00${NBSP}€`)
        expect(wrapper.get('[data-testid="finance-summary-expense"]').text()).toContain(`-200,00${NBSP}€`)
        expect(wrapper.text()).toContain('DE89 3704 0044 0532 0130 00')
        const rows = wrapper.findAll('[data-testid="finance-booking-row"]').map(row => row.text())
        expect(rows.some(row => row.includes('Umbuchung an Kasse') && row.includes(`-100,00${NBSP}€`))).toBe(true)
        expect(rows.some(row => row.includes(`+500,00${NBSP}€`))).toBe(true)
        expect(wrapper.find('[data-testid="finance-booking-create"]').exists()).toBe(false)
    })

    it('loads the next financial year when stepping forward', async () => {
        const wrapper = await page(AccountAccess.VIEWER)
        await wrapper.get('[data-testid="finance-year-next"]').trigger('click')
        await flushPromises()

        expect(ledger.summary).toHaveBeenLastCalledWith(1, 2027, null)
        expect(ledger.bookings).toHaveBeenLastCalledWith(1, 2027, null)
    })

    it('books money coming in from a member, the amount signed by the direction', async () => {
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-booking-create"]').trigger('click')
        await wrapper.get('[data-testid="finance-booking-direction"] button').trigger('click')
        await wrapper.get('[data-testid="finance-booking-amount"]').setValue('25')
        await wrapper.get('[data-testid="finance-booking-category"]').setValue('1')
        await wrapper.get('[data-testid="finance-booking-payee-kind"]').setValue('MEMBER')
        await wrapper.get('[data-testid="finance-booking-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.createBooking).toHaveBeenCalledWith(1, expect.objectContaining({amountCents: 2500, categoryId: 1, counterpartyId: null, counterpartyName: null}))
    })

    it('shows no fund tabs, fund column or fund picker on an account with one fund, and books on that fund', async () => {
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(wrapper.find('[data-testid="finance-account-funds"]').exists()).toBe(false)
        await openMenu(wrapper, 'finance-booking-menu-10')
        expect(document.body.querySelector('[data-testid="finance-booking-move-10"]')).toBeNull()
        await wrapper.get('[data-testid="finance-booking-create"]').trigger('click')
        expect(wrapper.find('[data-testid="finance-booking-fund"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-booking-amount"]').setValue('25')
        await wrapper.get('[data-testid="finance-booking-category"]').setValue('2')
        await wrapper.get('[data-testid="finance-booking-submit"]').trigger('click')
        await flushPromises()

        expect(ledger.createBooking).toHaveBeenCalledWith(1, expect.objectContaining({fundId: 30}))
    })

    it('asks before deleting a transfer and names both halves as going', async () => {
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        await (await menuEntry(wrapper, 'finance-booking-menu-11', 'finance-booking-remove-11')).trigger('click')

        expect(wrapper.findComponent(ConfirmDeleteModal).props('message')).toContain('Die Buchung auf dem anderen Konto wird mitgelöscht')
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(ledger.removeBooking).toHaveBeenCalledWith(11)
    })

    it('takes no changes in a closed year', async () => {
        ledger.bookings.mockResolvedValue(LINES.map(line => ({...line, actions: []})))
        const wrapper = await page(AccountAccess.BOOKKEEPER, {...SUMMARY, closed: true})

        expect(wrapper.get('[data-testid="finance-summary-closed"]').text()).toBe('abgeschlossen')
        expect(wrapper.get('[data-testid="finance-booking-create"]').attributes('disabled')).toBeDefined()
        expect(wrapper.find('[data-testid="finance-booking-edit-10"]').exists()).toBe(false)
    })

    it('moves money to another account the reader keeps the books of', async () => {
        api.listReadableAccounts.mockResolvedValue([
            {account: ACCOUNT, access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: createFinanceAccount({id: 2, name: 'Kasse'}), access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: createFinanceAccount({id: 3, name: 'Jugend'}), access: AccountAccess.VIEWER, fundId: null},
        ])
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-transfer-create"]').trigger('click')

        const offered = wrapper.get('[data-testid="finance-transfer-target"]').findAll('option').map(option => option.text())
        expect(offered).toEqual(['Konto wählen', 'Kasse'])
        await wrapper.get('[data-testid="finance-transfer-target"]').setValue('2')
        await wrapper.get('[data-testid="finance-transfer-amount"]').setValue('300')
        await wrapper.get('[data-testid="finance-transfer-submit"]').trigger('click')
        await flushPromises()

        expect(api.createTransfer).toHaveBeenCalledWith(expect.objectContaining({fromAccountId: 1, toAccountId: 2, amountCents: 30000}))
    })

    it('moves money into a fund the reader keeps on an account they do not keep as a whole', async () => {
        const youth = createFinanceAccount({id: 3, name: 'Jugend'})
        const camp = createFinanceFund({id: 41, accountId: 3, name: 'Zeltlager'})
        api.listReadableAccounts.mockResolvedValue([{account: ACCOUNT, access: AccountAccess.BOOKKEEPER, fundId: null}])
        api.listMyFunds.mockResolvedValue([{account: youth, fund: camp, access: AccountAccess.BOOKKEEPER}])
        api.listFunds.mockImplementation(async (accountId: number) => {
            if (accountId === 3) throw new Error('not the whole account')
            return [ONLY_FUND]
        })
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-transfer-create"]').trigger('click')

        const offered = wrapper.get('[data-testid="finance-transfer-target"]').findAll('option').map(option => option.text())
        expect(offered).toEqual(['Konto wählen', 'Jugend'])
        await wrapper.get('[data-testid="finance-transfer-target"]').setValue('3')
        await flushPromises()
        await wrapper.get('[data-testid="finance-transfer-amount"]').setValue('50')
        await wrapper.get('[data-testid="finance-transfer-submit"]').trigger('click')
        await flushPromises()

        expect(api.createTransfer).toHaveBeenCalledWith(expect.objectContaining({toAccountId: 3, toFundId: 41, amountCents: 5000}))
    })

    it('offers only the kept fund of an account the reader reads as a whole', async () => {
        const youth = createFinanceAccount({id: 3, name: 'Jugend'})
        const camp = createFinanceFund({id: 41, accountId: 3, name: 'Zeltlager'})
        const other = createFinanceFund({id: 40, accountId: 3, name: 'Jugend'})
        api.listReadableAccounts.mockResolvedValue([
            {account: ACCOUNT, access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: youth, access: AccountAccess.VIEWER, fundId: null},
        ])
        api.listMyFunds.mockResolvedValue([{account: youth, fund: camp, access: AccountAccess.BOOKKEEPER}])
        api.listFunds.mockImplementation(async (accountId: number) => accountId === 3 ? [other, camp] : [ONLY_FUND])
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-transfer-create"]').trigger('click')
        await wrapper.get('[data-testid="finance-transfer-target"]').setValue('3')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-transfer-to-fund"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-transfer-amount"]').setValue('20')
        await wrapper.get('[data-testid="finance-transfer-submit"]').trigger('click')
        await flushPromises()

        expect(api.createTransfer).toHaveBeenCalledWith(expect.objectContaining({toAccountId: 3, toFundId: 41}))
    })

    it('opens the opening balance with the stored amount in any year', async () => {
        const wrapper = await page(AccountAccess.BOOKKEEPER, {...SUMMARY, openingOn: '2024-05-01', openingBalanceCents: 12345})
        await wrapper.get('[data-testid="finance-opening-open"]').trigger('click')

        expect((wrapper.get('[data-testid="finance-opening-amount"]').element as HTMLInputElement).value).toBe('123,45')
    })

    it('takes no new or changed bookings on an archived account, but still deletes one', async () => {
        api.getReadableAccount.mockResolvedValue({account: {...ACCOUNT, archived: true}, access: AccountAccess.BOOKKEEPER, fundId: null})
        ledger.summary.mockResolvedValue(SUMMARY)
        ledger.bookings.mockResolvedValue(LINES.map(line => ({...line, actions: [BookingAction.DELETE]})))
        view = await mountFinancePage(AccountView)

        expect(view.find('[data-testid="finance-account-archived-hint"]').exists()).toBe(true)
        expect(view.get('[data-testid="finance-booking-create"]').attributes('disabled')).toBeDefined()
        expect(view.get('[data-testid="finance-transfer-create"]').attributes('disabled')).toBeDefined()
        expect(view.find('[data-testid="finance-booking-edit-10"]').exists()).toBe(false)
        expect((await menuEntry(view, 'finance-booking-menu-10', 'finance-booking-remove-10')).exists()).toBe(true)
    })

    it('goes back no further than the year the books start in', async () => {
        const wrapper = await page(AccountAccess.VIEWER, {...SUMMARY, openingOn: '2026-05-01'})

        expect(wrapper.get('[data-testid="finance-year-previous"]').attributes('disabled')).toBeDefined()
    })

    it('links a booking that paid an invoice to the invoice, in place of changing or deleting it', async () => {
        ledger.bookings.mockResolvedValue([...LINES, createBookingLine({id: 12, number: 3, amountCents: -4000, categoryId: 2}, {invoiceId: 44})])
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(wrapper.get('[data-testid="finance-booking-invoice-12"]').html()).toContain('/station/finance/invoices/44')
        expect(wrapper.find('[data-testid="finance-booking-edit-12"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-booking-menu-12-trigger"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-booking-edit-10"]').exists()).toBe(true)
    })

    it('links a booking that paid dues to their plan and marks one paying a partner\'s dues, keeping the donation receipt', async () => {
        const GIFTS = createFinanceCategory({id: 5, name: 'Spenden', direction: CategoryDirection.INCOME, donation: true})
        api.listCategories.mockResolvedValue([DUES, GEAR, GIFTS])
        api.listReceiptHolders.mockResolvedValue([{id: ACCOUNT.holderId, name: 'Förderverein', expired: false}])
        ledger.bookings.mockResolvedValue([
            ...LINES,
            createBookingLine({id: 15, number: 3, amountCents: 3000, categoryId: 5}, {claimId: 70, duesPlanId: 4, actions: [BookingAction.ISSUE_RECEIPT]}),
            createBookingLine({id: 16, number: 4, amountCents: 3000, categoryId: 2}, {claimId: 71}),
        ])
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(wrapper.get('[data-testid="finance-booking-dues-15"]').html()).toContain('/station/finance/dues/4')
        expect(wrapper.find('[data-testid="finance-booking-receipt-15"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-booking-edit-15"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-booking-claim-16"]').text()).toBe('Bezahlt einen offenen Posten')
        expect(wrapper.find('[data-testid="finance-booking-menu-16-trigger"]').exists()).toBe(false)
    })

    it('keeps day, amount and direction of a booking a statement line is matched to, with a link to the line', async () => {
        ledger.bookings.mockResolvedValue([...LINES, createBookingLine({id: 17, number: 4, amountCents: -1500, categoryId: 2}, {statementId: 8, statementLineId: 81, actions: KEPT})])
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        await wrapper.get('[data-testid="finance-booking-edit-17"]').trigger('click')
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-booking-from-statement"]').text()).toContain('Kontoauszug')
        expect(wrapper.get('[data-testid="finance-booking-statement-link"]').attributes('href')).toBe('/station/finance/statements/8#statement-line-81')
        expect(wrapper.get('[data-testid="finance-booking-day"]').attributes('disabled')).toBeDefined()
        expect(wrapper.get('[data-testid="finance-booking-amount"]').attributes('disabled')).toBeDefined()
        expect(wrapper.get('[data-testid="finance-booking-category"]').attributes('disabled')).toBeUndefined()
    })

    it('shows the statement of a booking as a link to its line, and marks the booking an address names in its year', async () => {
        route.query = {year: '2025', booking: '17'}
        ledger.bookings.mockResolvedValue([...LINES, createBookingLine({id: 17, number: 4, amountCents: -1500, categoryId: 2},
            {statementId: 8, statementLineId: 81, statementAt: '2026-03-02T10:00:00Z'})])
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(ledger.bookings).toHaveBeenCalledWith(1, 2025, null)
        await wrapper.get('[data-testid="finance-booking-statement-17-trigger"]').trigger('click')
        await flushPromises()
        const link = document.querySelector('[data-testid="finance-booking-statement-link-17"]')
        expect(link?.getAttribute('href')).toBe('/station/finance/statements/8#statement-line-81')
        expect(link?.textContent).toContain('Kontoauszug vom 02.03.2026')
        expect(wrapper.get('#booking-17').element.closest('[class*="ring-primary"]')).not.toBeNull()
    })

    it('follows an address naming another year or fund on the same account, as the quick search opens a booking', async () => {
        route.query = {}
        const wrapper = await page(AccountAccess.BOOKKEEPER)
        ledger.bookings.mockClear()

        const {useRoute} = await import('vue-router')
        useRoute().query = {year: '2025', booking: '17'}
        await flushPromises()

        expect(ledger.bookings).toHaveBeenCalledWith(1, 2025, null)

        useRoute().query = {year: '2025', booking: '17', fund: '32'}
        await flushPromises()

        expect(ledger.bookings).toHaveBeenLastCalledWith(1, 2025, 32)
        wrapper.unmount()
    })

    it('shows the receipt number of a confirmed donation in place of changing, deleting or confirming it again', async () => {
        const GIFTS = createFinanceCategory({id: 5, name: 'Spenden', direction: CategoryDirection.INCOME, donation: true})
        api.listCategories.mockResolvedValue([DUES, GEAR, GIFTS])
        api.listReceiptHolders.mockResolvedValue([{id: ACCOUNT.holderId, name: 'Förderverein', expired: false}])
        ledger.bookings.mockResolvedValue([...LINES, createBookingLine({id: 13, number: 3, amountCents: 5000, categoryId: 5}, {confirmedBy: 'SP-2026-0007'})])
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(wrapper.get('[data-testid="finance-booking-confirmed-13"]').text()).toContain('SP-2026-0007')
        expect(wrapper.find('[data-testid="finance-booking-edit-13"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-booking-menu-13-trigger"]').exists()).toBe(false)
    })

    it('offers a donation receipt where the server allows one', async () => {
        ledger.bookings.mockResolvedValue([...LINES, createBookingLine({id: 14, number: 3, amountCents: 5000, categoryId: 5})])
        const without = await page(AccountAccess.BOOKKEEPER)
        expect(without.find('[data-testid="finance-booking-menu-14-trigger"]').exists()).toBe(false)
        without.unmount()
        view = null

        ledger.bookings.mockResolvedValue([...LINES, createBookingLine({id: 14, number: 3, amountCents: 5000, categoryId: 5}, {actions: [BookingAction.ISSUE_RECEIPT]})])
        const allowed = await page(AccountAccess.BOOKKEEPER)
        expect((await menuEntry(allowed, 'finance-booking-menu-14', 'finance-booking-receipt-14')).exists()).toBe(true)
        expect(allowed.find('[data-testid="finance-booking-edit-14"]').exists()).toBe(false)
    })

    it('gives a reader the history of each booking, in the same actions column a bookkeeper has', async () => {
        const reader = await page(AccountAccess.VIEWER)
        const readerColumns = reader.findAll('th').length
        expect(reader.find('[data-testid^="finance-history-BOOKING-"]').exists()).toBe(true)
        reader.unmount()
        view = null
        const bookkeeper = await page(AccountAccess.BOOKKEEPER)

        expect(bookkeeper.findAll('th').length).toBe(readerColumns)
    })
})
