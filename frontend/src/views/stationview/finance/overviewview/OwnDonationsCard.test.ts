/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountFinancePage} from '@/test/finance'
import {
    FinanceDocumentKind,
    FinanceReceiptBlocker,
    type FinanceDonationShare,
    type FinanceDonationYear,
    type FinanceOwnDonations,
    type FinanceOwnReceipt,
} from '@/api/generated/schema'
import OwnDonationsCard from './OwnDonationsCard.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    getOwnDonations: vi.fn(),
    issueOwnReceipt: vi.fn(),
    getOwnReceiptFile: vi.fn(async () => new Blob(['%PDF'])),
}))
vi.mock('@/api/finance', () => api)
const files = vi.hoisted(() => ({saveBlob: vi.fn(async () => 'DONE')}))
vi.mock('@/util/saveBlob', () => files)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

function receipt(id: number, reference: string, amountCents: number): FinanceOwnReceipt {
    return {id, reference, amountCents, holderId: 1, donationYear: 2026, issuedOn: '2026-11-02', kind: FinanceDocumentKind.COLLECTIVE_RECEIPT}
}

function share(memberId: number, name: string, totalCents: number, ward = false): FinanceDonationShare {
    return {memberId, name, ward, totalCents, unconfirmedCents: totalCents}
}

function year(parts: Partial<FinanceDonationYear> = {}): FinanceDonationYear {
    return {
        holderId: 1, holderName: 'Förderverein', year: 2026, totalCents: 15000, unconfirmedCents: 5000,
        shares: [share(7, 'Paul Becker', 15000)], receipts: [], canIssue: true, blocker: null, ...parts,
    }
}

function donations(years: FinanceDonationYear[], missingAddressFields: string[] = []): FinanceOwnDonations {
    return {years, addressFields: ['Straße', 'Ort'], missingAddressFields}
}

async function card(answer: FinanceOwnDonations): Promise<VueWrapper> {
    api.getOwnDonations.mockResolvedValue(answer)
    view = await mountFinancePage(OwnDonationsCard)
    return view
}

beforeEach(() => vi.clearAllMocks())

/** What a member and the children they look after donated, and the one receipt the member draws for it. */
describe('the donations of a member', () => {
    it('lists the sum per holder and year, the part not confirmed yet and the receipts issued, to save', async () => {
        const wrapper = await card(donations([
            year({receipts: [receipt(31, 'SP-2026-0004', 10000)]}),
            year({year: 2025, totalCents: 8000, unconfirmedCents: 0, canIssue: false, blocker: FinanceReceiptBlocker.NOTHING_TO_CONFIRM}),
        ]))

        const current = wrapper.get('[data-testid="finance-donation-1-2026"]')
        expect(current.get('[data-testid="finance-donation-total"]').text()).toContain('150,00')
        expect(current.get('[data-testid="finance-donation-unconfirmed"]').text()).toMatch(/^50,00\s€ unbestätigt$/)
        expect(current.get('[data-testid="finance-donation-share-7"]').text()).toContain('Ich')
        expect(current.find('[data-testid="finance-donation-ward-7"]').exists()).toBe(false)
        expect(current.get('[data-testid="finance-own-receipt-31"]').text()).toContain('SP-2026-0004')
        const past = wrapper.get('[data-testid="finance-donation-1-2025"]')
        expect(past.find('[data-testid="finance-donation-confirmed"]').exists()).toBe(true)
        expect(past.find('[data-testid="finance-donation-issue"]').exists()).toBe(false)

        await current.get('[data-testid="finance-own-receipt-download-31"]').trigger('click')
        await flushPromises()

        expect(api.getOwnReceiptFile).toHaveBeenCalledWith(31)
        expect(files.saveBlob).toHaveBeenCalledWith(expect.any(Blob), 'SP-2026-0004.pdf')
    })

    it('issues a receipt for the unconfirmed donations, then offers its file', async () => {
        const wrapper = await card(donations([year()]))
        api.issueOwnReceipt.mockResolvedValue(receipt(32, 'SP-2026-0005', 5000))
        api.getOwnDonations.mockResolvedValue(donations([
            year({unconfirmedCents: 0, canIssue: false, blocker: FinanceReceiptBlocker.NOTHING_TO_CONFIRM, receipts: [receipt(32, 'SP-2026-0005', 5000)]}),
        ]))

        await wrapper.get('[data-testid="finance-donation-issue"]').trigger('click')
        await flushPromises()

        expect(api.issueOwnReceipt).toHaveBeenCalledWith({holderId: 1, year: 2026})
        expect(wrapper.get('[data-testid="finance-donation-issued"]').text()).toContain('SP-2026-0005')
        expect(wrapper.find('[data-testid="finance-own-receipt-32"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-donation-issued-download"]').trigger('click')
        await flushPromises()

        expect(api.getOwnReceiptFile).toHaveBeenCalledWith(32)
    })

    it('shows the children on their own lines and draws one receipt for everybody', async () => {
        const wrapper = await card(donations([year({
            holderId: 2, holderName: 'Jugendfeuerwehr', totalCents: 9000, unconfirmedCents: 9000,
            shares: [share(7, 'Paul Becker', 4000), share(9, 'Mia Becker', 3000, true), share(10, 'Tom Becker', 2000, true)],
        })]))
        api.issueOwnReceipt.mockResolvedValue(receipt(33, 'SP-2026-0006', 9000))

        const row = wrapper.get('[data-testid="finance-donation-2-2026"]')
        expect(row.get('[data-testid="finance-donation-share-7"]').text()).toContain('Ich')
        expect(row.get('[data-testid="finance-donation-share-9"]').text()).toContain('Mia Becker')
        expect(row.get('[data-testid="finance-donation-share-9"]').text()).toContain('30,00')
        expect(row.find('[data-testid="finance-donation-ward-9"]').exists()).toBe(true)
        expect(row.find('[data-testid="finance-donation-ward-10"]').exists()).toBe(true)
        expect(row.get('[data-testid="finance-donation-total"]').text()).toContain('90,00')
        expect(row.findAll('[data-testid="finance-donation-issue"]')).toHaveLength(1)
        await row.get('[data-testid="finance-donation-issue"]').trigger('click')
        await flushPromises()

        expect(api.issueOwnReceipt).toHaveBeenCalledTimes(1)
        expect(api.issueOwnReceipt).toHaveBeenCalledWith({holderId: 2, year: 2026})
    })

    it('shows the profile fields to fill where the address is missing, with a link to the profile', async () => {
        const wrapper = await card(donations([
            year({canIssue: false, blocker: FinanceReceiptBlocker.ADDRESS_MISSING}),
        ], ['Straße', 'Ort']))

        const hint = wrapper.get('[data-testid="finance-donation-address-missing"]')
        expect(hint.text()).toContain('Straße, Ort')
        expect(hint.get('[data-testid="finance-donation-to-profile"]').attributes('href')).toBe('/station/profile')
        expect(wrapper.find('[data-testid="finance-donation-issue"]').exists()).toBe(false)
    })

    it('shows a receipt setup the station has not finished, for every such cause', async () => {
        const wrapper = await card(donations([
            year({year: 2026, canIssue: false, blocker: FinanceReceiptBlocker.TEMPLATE_MISSING}),
            year({year: 2025, canIssue: false, blocker: FinanceReceiptBlocker.ADDRESS_FIELDS_NOT_SET}),
            year({year: 2024, canIssue: false, blocker: FinanceReceiptBlocker.VALUES_MISSING}),
            year({year: 2023, canIssue: false, blocker: FinanceReceiptBlocker.EXEMPTION_EXPIRED}),
        ]))

        expect(wrapper.findAll('[data-testid="finance-donation-not-set-up"]')).toHaveLength(4)
        expect(wrapper.find('[data-testid="finance-donation-issue"]').exists()).toBe(false)
    })

    it('shows that a holder no longer confirms donations, and offers no receipt', async () => {
        const wrapper = await card(donations([
            year({canIssue: false, blocker: FinanceReceiptBlocker.RECEIPTS_NOT_ALLOWED, receipts: [receipt(31, 'SP-2026-0004', 10000)]}),
        ]))

        expect(wrapper.find('[data-testid="finance-donation-not-allowed"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-donation-issue"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-own-receipt-31"]').exists()).toBe(true)
    })

    it('is left out while nobody has donated anything', async () => {
        const wrapper = await card(donations([]))

        expect(wrapper.find('[data-testid="finance-own-donations"]').exists()).toBe(false)
    })
})
