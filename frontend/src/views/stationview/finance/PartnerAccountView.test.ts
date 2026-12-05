/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, AccountKind, CategoryDirection, type AccountSummary} from '@/api/generated/schema'
import {createBookingLine, createFinanceAccount, createFinanceCategory} from '@/test/mocks/factories'
import AccountView from './AccountView.vue'

const SUMMARY: AccountSummary = {
    year: 2026, start: '2026-01-01', end: '2027-01-01', openingCents: 0, incomeCents: 5000, expenseCents: 0,
    transferCents: 0, closingCents: 5000, balanceCents: 5000, closed: false, openingOn: null, openingBalanceCents: 0,
}

const local = vi.hoisted(() => ({listReadableAccounts: vi.fn(async () => [])}))
const partner = vi.hoisted(() => ({
    getFederatedAccount: vi.fn(),
    getFederatedSettings: vi.fn(),
    getFederatedSummary: vi.fn(),
    listFederatedBookings: vi.fn(),
    listFederatedCounterparties: vi.fn(async () => [{id: 3, name: 'Gemeinde Musterstadt', iban: 'DE89370400440532013000'}]),
    listFederatedMembers: vi.fn(async () => [{id: 7, name: 'Paul Becker', memberUid: 'u7', stationUid: 's', stationName: null, nameColor: null, displayTag: null}]),
    listFederatedMemberBanks: vi.fn(async () => []),
    listFederatedInvoices: vi.fn(async () => []),
    removeFederatedBooking: vi.fn(async () => {}),
    federatedAccountPath: (station: string, account: string) => `/federated/finance/${station}/accounts/${account}`,
    federatedPaymentCodePath: () => '/federated/code',
    listPartnerActivity: vi.fn(async () => []),
    getFederatedYearState: vi.fn(async () => ({
        year: 2026, start: '2026-01-01', end: '2027-01-01', over: false, closed: false, closedAt: null, closedBy: null,
        countedCents: null, closingCents: 5000, inboxInvoices: 0, earlierOpenYear: null, laterClosed: false, reopenings: [],
    })),
    listFederatedStatements: vi.fn(async () => []),
    listFederatedDuesPlans: vi.fn(async () => [{id: 4}]),
    listFederatedDuesEntries: vi.fn(async () => [{
        id: 12, planId: 4, stationId: 's', memberId: 7, memberName: 'Paul Becker', amountCents: 6000, paidCents: 2000, status: 'OPEN',
        waiveReason: '', amountSet: false, planName: 'Mitgliedsbeitrag 2026', year: 2026, dueOn: '2026-03-31', accountId: 9,
        createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
    }]),
    payFederatedDues: vi.fn(async () => ({})),
    listFederatedDocuments: vi.fn(async () => [{
        id: 31, reference: 'RE-2026-0004', recipientName: 'Gemeinde Musterstadt', issuedOn: '2026-05-02', amountCents: 12000, fileName: 're.pdf',
    }]),
}))

vi.mock('@/api/finance', () => local)
vi.mock('@/api/financeFederation', () => partner)
vi.mock('vue-router', async original => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: {stationUid: 'st-2', accountUid: 'acc-9'}}),
}))

const ACCOUNT = createFinanceAccount({id: 9, name: 'Jugendkasse', kind: AccountKind.CASH})
const DUES = createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(access: AccountAccess): Promise<VueWrapper> {
    partner.getFederatedAccount.mockResolvedValue({stationUid: 'st-2', stationName: 'Wache Nord', accountUid: 'acc-9', readable: {account: ACCOUNT, access}, level: 'MANAGER'})
    view = await mountSuspended(AccountView, {global: {stubs: {Modal: {template: '<div><slot/></div>'}}}})
    await flushPromises()
    return view
}

/** An account a partner station shares, on the same page as an own account. */
describe('the page of a shared account', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        partner.getFederatedSettings.mockResolvedValue({yearStartMonth: 1, categories: [DUES]})
        partner.getFederatedSummary.mockResolvedValue(SUMMARY)
        partner.listFederatedBookings.mockResolvedValue([createBookingLine({id: 10, number: 1, amountCents: 5000, categoryId: 1, counterpartyName: 'Spende'})])
    })

    it('reads the account through the partner station and marks it as shared', async () => {
        const wrapper = await page(AccountAccess.VIEWER)

        expect(partner.listFederatedBookings).toHaveBeenCalledWith('st-2', 'acc-9', null)
        expect(wrapper.find('[data-testid="finance-account-shared-hint"]').exists()).toBe(true)
        expect(wrapper.findAll('[data-testid="finance-booking-row"]')).toHaveLength(1)
        expect(wrapper.find('[data-testid="finance-partner-payees"]').exists()).toBe(false)
        expect(partner.listPartnerActivity).not.toHaveBeenCalled()
    })

    it('lets a bookkeeper book but not transfer, and offers the partner\'s payees with a payment code', async () => {
        const wrapper = await page(AccountAccess.BOOKKEEPER)

        expect(wrapper.find('[data-testid="finance-booking-create"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-transfer-create"]').exists()).toBe(false)
        expect(local.listReadableAccounts).not.toHaveBeenCalled()
        expect(wrapper.get('[data-testid="finance-partner-payees"]').text()).toContain('Gemeinde Musterstadt')
        expect(partner.listFederatedMemberBanks).toHaveBeenCalledWith('st-2', 'acc-9')
        expect(wrapper.get('[data-testid="finance-partner-dues-12"]').text()).toContain('Paul Becker')
        expect(wrapper.find('[data-testid="finance-statement-open"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-partner-document-31"]').text()).toContain('RE-2026-0004')

        await wrapper.get('[data-testid="finance-partner-dues-amount-12"]').setValue('20,00')
        await wrapper.get('[data-testid="finance-partner-dues-pay-12"]').trigger('click')
        await flushPromises()
        expect(partner.payFederatedDues).toHaveBeenCalledWith('st-2', 'acc-9', 12, expect.objectContaining({amountCents: 2000}))
    })

    it('shows the year of a shared account from the partner station', async () => {
        await page(AccountAccess.VIEWER)

        expect(partner.getFederatedYearState).toHaveBeenCalledWith('st-2', 'acc-9', 2026)
        expect(partner.listFederatedDuesPlans).not.toHaveBeenCalled()
        expect(partner.listFederatedDocuments).not.toHaveBeenCalled()
    })
})
