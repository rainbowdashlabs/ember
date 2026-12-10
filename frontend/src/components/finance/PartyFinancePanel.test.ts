/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {
    ClaimDirection,
    ClaimKind,
    ClaimState,
    ReimbursementStatus,
    type ClaimView,
    type FinancePartyPanel,
    type FinanceReimbursement,
} from '@/api/generated/schema'
import PartyFinancePanel from './PartyFinancePanel.vue'
import type {FinancePartyRef} from './party/partyRef'

const api = vi.hoisted(() => ({
    getMemberFinance: vi.fn(),
    getCounterpartyFinance: vi.fn(),
    getMemberBank: vi.fn(async () => ({memberId: 7, accountHolder: 'Paula Payer', iban: 'DE89370400440532013000', bic: null, updatedAt: '2026-01-01T00:00:00Z'})),
    getCounterparty: vi.fn(async () => ({
        id: 9, stationId: 1, name: 'Lieferant', iban: 'DE89370400440532013000', bic: null, address: 'Hauptstraße 1', email: null,
        note: '', archived: false, createdAt: '2026-01-01T00:00:00Z',
    })),
}))

vi.mock('@/api/finance', () => api)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

beforeEach(() => vi.clearAllMocks())

function claim(claimId: number, state: ClaimState, parts: Partial<ClaimView> = {}): ClaimView {
    return {
        claimId, kind: ClaimKind.DUES, invoiceId: null, duesEntryId: 50 + claimId, duesPlanId: 3, direction: ClaimDirection.RECEIVABLE,
        accountId: 1, fundId: 1, label: 'Beitrag 2026', partyName: 'Paula Payer', memberId: 7, counterpartyId: null, reference: 'B7K3F9Q',
        purpose: '', amountCents: 6000, paidCents: state === ClaimState.SETTLED ? 6000 : 2000, dueOn: '2026-03-31', state, payments: [],
        actions: [], ...parts,
    }
}

function panel(parts: Partial<FinancePartyPanel> = {}): FinancePartyPanel {
    return {name: 'Paula Payer', claims: [], reimbursements: [], documents: [], bookings: [], bankDetails: false, bankReadable: false, ...parts}
}

async function mounted(party: FinancePartyRef): Promise<VueWrapper> {
    view = await mountFinancePage(PartyFinancePanel, {props: {party}})
    return view
}

/** The finances of one member or address book entry, each section by what the reader reaches. */
describe('the finance panel of a party', () => {
    it('sums the open claims, links each to its owner and opens the bank details once', async () => {
        api.getMemberFinance.mockResolvedValue(panel({
            claims: [claim(1, ClaimState.OPEN), claim(2, ClaimState.SETTLED, {kind: ClaimKind.INVOICE, invoiceId: 44, duesPlanId: null})],
            reimbursements: [{id: 3, description: 'Schläuche', amountCents: 1200, status: ReimbursementStatus.SUBMITTED, createdAt: '2026-02-01T10:00:00Z'} as FinanceReimbursement],
            bookings: [{id: 8, accountId: 1, fundId: 1, accountName: 'Girokonto', year: 2026, reference: '2026-0008', bookedOn: '2026-02-02', amountCents: 2000, purpose: 'Beitrag'}],
            bankDetails: true,
            bankReadable: true,
        }))
        const wrapper = await mounted({kind: 'member', id: 7})

        expect(api.getMemberFinance).toHaveBeenCalledWith(7)
        expect(wrapper.get('[data-testid="finance-party-claims-sums"]').text().replace(/\s+/g, ' ')).toContain('Offen: 1, zusammen 40,00')
        expect(wrapper.get('[data-testid="finance-party-claim-1"]').html()).toContain('/station/finance/dues/3')
        expect(wrapper.get('[data-testid="finance-party-claim-2"]').html()).toContain('/station/finance/invoices/44')
        expect(wrapper.get('[data-testid="finance-party-reimbursement-3"]').text()).toContain('Schläuche')
        expect(wrapper.get('[data-testid="finance-party-booking-8"]').html()).toContain('/station/finance/accounts/1?year=2026&amp;booking=8')
        expect(wrapper.find('[data-testid="finance-party-documents"]').exists()).toBe(false)
        expect(api.getMemberBank).not.toHaveBeenCalled()

        await wrapper.get('[data-testid="finance-party-bank-open"]').trigger('click')
        await flushPromises()

        expect(api.getMemberBank).toHaveBeenCalledWith(7)
        expect(wrapper.get('[data-testid="finance-party-bank-fields"]').text()).toContain('DE89 3704 0044 0532 0130 00')
        expect(wrapper.find('[data-testid="finance-party-bank-open"]').exists()).toBe(false)
    })

    it('takes the button away once the bank details turn out to be gone', async () => {
        api.getMemberBank.mockResolvedValueOnce(null as never)
        api.getMemberFinance.mockResolvedValue(panel({bankDetails: true, bankReadable: true}))
        const wrapper = await mounted({kind: 'member', id: 7})
        await wrapper.get('[data-testid="finance-party-bank-open"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="finance-party-bank-open"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-party-bank-state"]').text()).toBe('Keine Bankverbindung hinterlegt.')
    })

    it('offers no bank details to a reader who may not open them', async () => {
        api.getCounterpartyFinance.mockResolvedValue(panel({name: 'Lieferant', bankDetails: true, bankReadable: false}))
        const wrapper = await mounted({kind: 'counterparty', id: 9})

        expect(api.getCounterpartyFinance).toHaveBeenCalledWith(9)
        expect(wrapper.get('[data-testid="finance-party-bank-state"]').text()).toBe('Eine Bankverbindung ist hinterlegt.')
        expect(wrapper.find('[data-testid="finance-party-bank-open"]').exists()).toBe(false)
    })

    it('opens an address book entry with its address also without an IBAN, and shows a hint where there is nothing', async () => {
        api.getCounterpartyFinance.mockResolvedValueOnce(panel({name: 'Lieferant', bankDetails: false, bankReadable: true}))
        const wrapper = await mounted({kind: 'counterparty', id: 9})
        expect(wrapper.get('[data-testid="finance-party-bank"]').text()).toContain('Bankverbindung und Anschrift')
        await wrapper.get('[data-testid="finance-party-bank-open"]').trigger('click')
        await flushPromises()

        expect(api.getCounterparty).toHaveBeenCalledWith(9)
        expect(wrapper.get('[data-testid="finance-party-bank-fields"]').text()).toContain('Hauptstraße 1')

        wrapper.unmount()
        api.getMemberFinance.mockResolvedValue(panel())
        const empty = await mounted({kind: 'member', id: 2})
        expect(empty.text()).toContain('Hier gibt es nichts, was du in den Finanzen siehst.')
    })
})
