/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {computed} from 'vue'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {AccountAccess, CategoryDirection, ReimbursementAction, ReimbursementStatus, type FinanceFund, type FinanceReimbursement, type MemberBankDetails, type ReadableAccount, type ReadableFund, type ReimbursementTargets} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceCategory, createFinanceFund, createFinanceReimbursement} from '@/test/mocks/factories'
import ReimbursementsView from './ReimbursementsView.vue'

const api = vi.hoisted(() => ({
    listFunds: vi.fn(async (): Promise<FinanceFund[]> => [createFinanceFund({id: 7, accountId: 2, name: 'Kasse'})]),
    listReimbursements: vi.fn(),
    listReimbursementTargets: vi.fn(async (): Promise<ReimbursementTargets> => ({accounts: [], partners: []})),
    listReadableAccounts: vi.fn(),
    listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
    listCategories: vi.fn(),
    assignReimbursement: vi.fn(async () => ({})),
    returnReimbursement: vi.fn(async () => {}),
    approveReimbursement: vi.fn(async () => ({})),
    rejectReimbursement: vi.fn(async () => {}),
    payReimbursement: vi.fn(async () => ({})),
    getMemberBank: vi.fn(async (): Promise<MemberBankDetails | null> => null),
    getReimbursementPayee: vi.fn(),
    memberPaymentCodePath: (id: number) => `/finance/members/${id}/payment-code`,
    invoicePaymentCodePath: (id: number) => `/finance/invoices/${id}/payment-code`,
    getPaymentCode: vi.fn(),
}))

vi.mock('@/api/finance', () => api)
const federation = vi.hoisted(() => ({
    listFederatedFunds: vi.fn(async (): Promise<FinanceFund[]> => []),
}))
vi.mock('@/api/financeFederation', () => federation)
const roles = vi.hoisted(() => ({sortsInbox: false, worksReimbursements: false}))

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({member: {id: 9}, finance: {...roles}})), stationTimezone: computed(() => null)}),
}))

const KASSE = createFinanceAccount({id: 2, name: 'Kasse'})
const GIRO = createFinanceAccount({id: 5, name: 'Giro'})
const YOUTH = createFinanceFund({id: 8, accountId: 2, name: 'Jugend'})
const GEAR = createFinanceCategory({id: 3, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
const DUES = createFinanceCategory({id: 4, name: 'Beiträge', direction: CategoryDirection.INCOME})
const TARGETS: ReimbursementTargets = {
    accounts: [
        {accountId: 2, accountName: 'Kasse', funds: [{id: 7, name: 'Kasse'}, {id: 8, name: 'Jugend'}]},
        {accountId: 5, accountName: 'Giro', funds: [{id: 9, name: 'Giro'}]},
    ],
    partners: [{partnerAccountId: 11, accountName: 'Girokonto', partnerName: 'Förderverein', stationUid: 'station-uid', accountUid: 'account-uid'}],
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

/**
 * What the server marks as the reader's to do with a reimbursement, as it decides it: assigning and taking back what
 * they sort or handle, approving and paying on books they keep, rejecting, and changing or withdrawing their own.
 */
function marked(reimbursement: FinanceReimbursement, keeps: boolean): FinanceReimbursement {
    const actions: ReimbursementAction[] = []
    if (reimbursement.memberId === 9) {
        if (reimbursement.status === ReimbursementStatus.SUBMITTED) actions.push(ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW)
        return {...reimbursement, actions}
    }
    if (reimbursement.sorts) actions.push(ReimbursementAction.ASSIGN)
    const assigned = reimbursement.status === ReimbursementStatus.ASSIGNED
    if (assigned && (reimbursement.sorts || reimbursement.handles)) actions.push(ReimbursementAction.RETURN)
    if (assigned && reimbursement.handles && keeps) actions.push(ReimbursementAction.APPROVE)
    if (reimbursement.status === ReimbursementStatus.APPROVED && keeps) actions.push(ReimbursementAction.PAY)
    const rejectable = reimbursement.status === ReimbursementStatus.SUBMITTED ? reimbursement.sorts : reimbursement.handles
    if (rejectable) actions.push(ReimbursementAction.REJECT)
    return {...reimbursement, actions}
}

async function page(accounts: ReadableAccount[], funds: ReadableFund[] = []): Promise<VueWrapper> {
    const keepsKasse = accounts.some(entry => entry.account.id === KASSE.id && entry.access === AccountAccess.BOOKKEEPER)
        || funds.some(entry => entry.account.id === KASSE.id && entry.access === AccountAccess.BOOKKEEPER)
    roles.sortsInbox = accounts.some(entry => entry.access === AccountAccess.BOOKKEEPER)
    roles.worksReimbursements = roles.sortsInbox || funds.some(entry => entry.access === AccountAccess.BOOKKEEPER)
    const listed = await api.listReimbursements() as FinanceReimbursement[]
    api.listReimbursements.mockResolvedValue(listed.map(entry => marked(entry, keepsKasse)))
    api.listReadableAccounts.mockResolvedValue(accounts)
    api.listMyFunds.mockResolvedValue(funds)
    vi.mocked(api.listReimbursements).mockClear()
    view = await mountFinancePage(ReimbursementsView)
    return view
}

async function openMenuItem(wrapper: VueWrapper, id: number, item: string) {
    await wrapper.get(`[data-testid="finance-reimbursement-menu-${id}-trigger"]`).trigger('click')
    await flushPromises()
    document.querySelector<HTMLElement>(`[data-testid="finance-reimbursement-${item}-${id}"]`)?.click()
    await flushPromises()
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listCategories.mockResolvedValue([GEAR, DUES])
    api.getMemberBank.mockResolvedValue(null)
    api.listReimbursementTargets.mockResolvedValue(TARGETS)
    api.listReimbursements.mockResolvedValue([
        createFinanceReimbursement({id: 1, description: 'Getränke', sorts: true}),
        createFinanceReimbursement({id: 4, status: ReimbursementStatus.ASSIGNED, accountId: 2, fundId: 7, description: 'Batterien', sorts: true, handles: true}),
        createFinanceReimbursement({id: 2, status: ReimbursementStatus.APPROVED, accountId: 2, fundId: 7, description: 'Handschuhe', amountCents: 2380, handles: true}),
        createFinanceReimbursement({id: 3, memberId: 9, description: 'Eigene'}),
    ])
})

/** The reimbursements page: sorting onto an account and fund, then approving, paying, returning and rejecting. */
describe('ReimbursementsView', () => {
    it('shows a reader who neither sorts nor keeps any books that the page is not theirs', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.VIEWER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-reimbursements-closed"]').exists()).toBe(true)
    })

    it('opens the page for a reader who keeps the books of one fund only, without asking where to assign', async () => {
        api.listReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 4, status: ReimbursementStatus.ASSIGNED, accountId: 2, fundId: 8, description: 'Batterien', handles: true}),
        ])
        const wrapper = await page([], [{account: KASSE, fund: YOUTH, access: AccountAccess.BOOKKEEPER}])

        expect(wrapper.find('[data-testid="finance-reimbursements-closed"]').exists()).toBe(false)
        expect(api.listReimbursementTargets).not.toHaveBeenCalled()
        expect(wrapper.get('[data-testid="finance-reimbursements-to-handle"]').text()).toContain('Kasse · Jugend')
    })

    it('lists the ones to sort apart from the ones to approve and pay, with where each is assigned', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])

        const sorting = wrapper.get('[data-testid="finance-reimbursements-to-sort"]')
        const handling = wrapper.get('[data-testid="finance-reimbursements-to-handle"]')
        expect(sorting.text()).toContain('Getränke')
        expect(sorting.text()).toContain('Eigene')
        expect(sorting.text()).not.toContain('Batterien')
        expect(handling.text()).toContain('Batterien')
        expect(handling.text()).toContain('Kasse')
        expect(handling.find('[data-testid="finance-reimbursement-approve-4"]').exists()).toBe(true)
    })

    it('links a paid one to the booking that paid it for a reader of its account only', async () => {
        const paid = {status: ReimbursementStatus.PAID, accountId: 2, fundId: 7, description: 'Seile', handles: true,
            bookingId: 41, bookingYear: 2026, bookingNumber: 7, bookingReference: '2026-0007', paidOn: '2026-06-10'}
        api.listReimbursements.mockResolvedValue([createFinanceReimbursement({id: 6, ...paid}), createFinanceReimbursement({id: 7, ...paid, accountId: 5, fundId: 9})])
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])

        await wrapper.get('[data-testid="finance-reimbursement-menu-6-trigger"]').trigger('click')
        await flushPromises()
        const link = document.querySelector<HTMLAnchorElement>('[data-testid="finance-reimbursement-booking-6"]')
        expect(link?.getAttribute('href')).toBe('/station/finance/accounts/2?year=2026&booking=41')
        expect(link?.textContent).toContain('2026-0007')
        await wrapper.get('[data-testid="finance-reimbursement-menu-7-trigger"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="finance-reimbursement-booking-7"]')).toBeNull()
    })

    it('assigns one to an account and one of its funds', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-assign-1"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-reimbursement-assign-fund"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-reimbursement-assign-account"]').setValue('a:2')
        await wrapper.get('[data-testid="finance-reimbursement-assign-fund"]').setValue('8')
        await wrapper.get('[data-testid="finance-reimbursement-assign-submit"]').trigger('click')
        await flushPromises()

        expect(api.assignReimbursement).toHaveBeenCalledWith(1, {accountId: 2, fundId: 8, partnerAccountId: null})
        expect(api.listReimbursements).toHaveBeenCalledTimes(2)
    })

    it('forwards one to an account a partner shares with one fund, without asking for the fund', async () => {
        federation.listFederatedFunds.mockResolvedValueOnce([createFinanceFund({id: 30, accountId: 4, name: 'Giro'})])
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-assign-1"]').trigger('click')
        await flushPromises()

        await wrapper.get('[data-testid="finance-reimbursement-assign-account"]').setValue('p:11')
        await flushPromises()
        expect(wrapper.find('[data-testid="finance-reimbursement-assign-fund"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-forward-hint"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-reimbursement-assign-submit"]').trigger('click')
        await flushPromises()

        expect(federation.listFederatedFunds).toHaveBeenCalledWith('station-uid', 'account-uid')
        expect(api.assignReimbursement).toHaveBeenCalledWith(1, {accountId: null, fundId: 30, partnerAccountId: 11})
    })

    it('forwards one to a fund the sorter chooses among the partner\'s funds that are not archived', async () => {
        federation.listFederatedFunds.mockResolvedValueOnce([
            createFinanceFund({id: 30, accountId: 4, name: 'Giro'}),
            createFinanceFund({id: 31, accountId: 4, name: 'Alt', archived: true}),
            createFinanceFund({id: 32, accountId: 4, name: 'Zeltlager'}),
        ])
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-assign-1"]').trigger('click')
        await flushPromises()

        await wrapper.get('[data-testid="finance-reimbursement-assign-account"]').setValue('p:11')
        await flushPromises()
        const offered = wrapper.get('[data-testid="finance-reimbursement-assign-fund"]').findAll('option').map(option => option.text())
        expect(offered).toEqual(['Giro', 'Zeltlager'])
        await wrapper.get('[data-testid="finance-reimbursement-assign-fund"]').setValue('32')
        await wrapper.get('[data-testid="finance-reimbursement-assign-submit"]').trigger('click')
        await flushPromises()

        expect(api.assignReimbursement).toHaveBeenCalledWith(1, {accountId: null, fundId: 32, partnerAccountId: 11})
    })

    it('shows a forwarded one at its partner and one kept by a former partner', async () => {
        api.listReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 5, status: ReimbursementStatus.ASSIGNED, remoteState: ReimbursementStatus.ASSIGNED, partnerAccountId: 11, description: 'Seile', sorts: true}),
            createFinanceReimbursement({id: 6, status: ReimbursementStatus.APPROVED, remoteState: ReimbursementStatus.APPROVED, formerPartner: true, description: 'Zelt'}),
        ])
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.get('[data-testid="finance-reimbursements-to-sort"]').text()).toContain('Girokonto (Förderverein)')
        expect(wrapper.get('[data-testid="finance-reimbursements-to-handle"]').text()).toContain('Beim früheren Partner')
        expect(wrapper.find('[data-testid="finance-reimbursement-approve-5"]').exists()).toBe(false)
    })

    it('approves on the assigned account under a spending category, showing the member has no bank details', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-approve-4"]').trigger('click')
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-reimbursement-approve-account"]').text()).toContain('Kasse')
        const categories = wrapper.get('[data-testid="finance-reimbursement-approve-category"]').findAll('option').map(option => option.text())
        expect(categories).toEqual(['Kategorie wählen', 'Ausrüstung'])
        expect(wrapper.find('[data-testid="finance-reimbursement-no-bank"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-reimbursement-approve-category"]').setValue('3')
        await wrapper.get('[data-testid="finance-reimbursement-approve-submit"]').trigger('click')
        await flushPromises()

        expect(api.approveReimbursement).toHaveBeenCalledWith(4, {categoryId: 3, amountCents: 5000, fundId: 7})
        expect(api.listReimbursements).toHaveBeenCalledTimes(2)
    })

    it('offers no approval to a handler who keeps no books there, only returning it to sorting', async () => {
        const wrapper = await page([{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-reimbursement-approve-4"]').exists()).toBe(false)
        await openMenuItem(wrapper, 4, 'return')

        expect(api.returnReimbursement).toHaveBeenCalledWith(4)
        expect(api.listReimbursements).toHaveBeenCalledTimes(2)
    })

    it('pays an approved one with the member\'s IBAN shown, and rejects with a reason', async () => {
        api.getMemberBank.mockResolvedValue({memberId: 7, accountHolder: 'Paul Becker', iban: 'DE89370400440532013000', bic: null, updatedAt: '2026-06-01T10:00:00Z'})
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-pay-2"]').trigger('click')
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-reimbursement-payout-iban"]').text()).toBe('DE89 3704 0044 0532 0130 00')
        expect((wrapper.get('[data-testid="finance-reimbursement-purpose"]').element as HTMLInputElement).value).toBe('Erstattung Handschuhe')
        await wrapper.get('[data-testid="finance-reimbursement-paid-on"]').setValue('2026-06-12')
        await wrapper.get('[data-testid="finance-reimbursement-pay-submit"]').trigger('click')
        await flushPromises()
        expect(api.payReimbursement).toHaveBeenCalledWith(2, {paidOn: '2026-06-12', amountCents: 2380, purpose: 'Erstattung Handschuhe'})

        await openMenuItem(wrapper, 1, 'reject')
        await wrapper.get('[data-testid="finance-reimbursement-reason"]').setValue('Schon erstattet')
        await wrapper.get('[data-testid="finance-reimbursement-reject-submit"]').trigger('click')
        await flushPromises()
        expect(api.rejectReimbursement).toHaveBeenCalledWith(1, 'Schon erstattet')
    })

    it('leaves the reader\'s own reimbursement to somebody else', async () => {
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])

        expect(wrapper.find('[data-testid="finance-reimbursement-own-3"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-assign-3"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-reject-3"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-reimbursement-assign-1"]').exists()).toBe(true)
    })

    it('pays one a partner forwarded to the bank details it sent along, with the code of its receipt', async () => {
        api.listReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 7, memberId: null, originRef: 3, originPartnerId: 4, status: ReimbursementStatus.APPROVED, accountId: 2, fundId: 7, handles: true}),
        ])
        api.getReimbursementPayee.mockResolvedValue({reimbursementId: 7, name: 'Fiona Test', iban: 'DE89370400440532013000', bic: null})
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-pay-7"]').trigger('click')
        await flushPromises()

        expect(api.getMemberBank).not.toHaveBeenCalled()
        expect(wrapper.get('[data-testid="finance-reimbursement-payout-iban"]').text()).toBe('DE89 3704 0044 0532 0130 00')
        expect(wrapper.find('[data-testid="finance-reimbursement-partner-payee"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-payout-code"]').exists()).toBe(true)
    })

    it('tells a failed read of a forwarded payee apart from a partner that sent no IBAN', async () => {
        api.listReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 7, memberId: null, originRef: 3, originPartnerId: 4, status: ReimbursementStatus.APPROVED, accountId: 2, fundId: 7, handles: true}),
        ])
        api.getReimbursementPayee.mockResolvedValue({reimbursementId: 7, name: 'Fiona Test', iban: null, bic: null})
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-pay-7"]').trigger('click')
        await flushPromises()
        expect(wrapper.find('[data-testid="finance-reimbursement-partner-no-bank"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-partner-payee-failed"]').exists()).toBe(false)
    })

    it('shows that the forwarded payee could not be read when the request fails', async () => {
        api.listReimbursements.mockResolvedValue([
            createFinanceReimbursement({id: 7, memberId: null, originRef: 3, originPartnerId: 4, status: ReimbursementStatus.APPROVED, accountId: 2, fundId: 7, handles: true}),
        ])
        api.getReimbursementPayee.mockRejectedValue(new Error('refused'))
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-pay-7"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-reimbursement-partner-payee-failed"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-partner-no-bank"]').exists()).toBe(false)
    })

    it('shows that the bank details are hidden when the request for them is refused', async () => {
        api.getMemberBank.mockRejectedValue(new Error('refused'))
        const wrapper = await page([{account: KASSE, access: AccountAccess.BOOKKEEPER, fundId: null}])
        await wrapper.get('[data-testid="finance-reimbursement-approve-4"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-reimbursement-bank-hidden"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-reimbursement-no-bank"]').exists()).toBe(false)
    })
})
