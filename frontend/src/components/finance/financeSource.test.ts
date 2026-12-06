/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {localFinanceSource, partnerFinanceSource} from './financeSource'

const client = vi.hoisted(() => ({
    get: vi.fn(async () => ({data: []})),
    post: vi.fn(async () => ({data: {}})),
    put: vi.fn(async () => ({data: {}})),
    delete: vi.fn(async () => ({})),
}))
const local = vi.hoisted(() => ({
    counterpartyPaymentCodePath: (id: number) => `/finance/counterparties/${id}/payment-code`,
    memberPaymentCodePath: (id: number) => `/finance/members/${id}/payment-code`,
}))
const partner = vi.hoisted(() => ({
    getFederatedAccount: vi.fn(async () => ({readable: {account: {id: 9}, access: 'BOOKKEEPER'}})),
    federatedAccountPath: (station: string, account: string) => `/federated/finance/${station}/accounts/${account}`,
    listFederatedDuesPlans: vi.fn(async () => [{id: 1}, {id: 2}]),
    listFederatedDuesEntries: vi.fn(async (_station: string, _account: string, planId: number) => [
        {id: planId * 10, status: 'OPEN'}, {id: planId * 10 + 1, status: 'PAID'},
    ]),
    federatedPaymentCodePath: (station: string, account: string, payee: {memberId?: number}) =>
        `/federated/finance/${station}/accounts/${account}/payment-code?memberId=${payee.memberId}`,
}))

vi.mock('@/api/client', () => ({default: client}))
vi.mock('@/api/finance', () => local)
vi.mock('@/api/financeFederation', () => partner)
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

beforeEach(() => vi.clearAllMocks())

describe('the finance sources', () => {
    it('keeps the station\'s own finances at their own addresses, with transfers', async () => {
        const source = localFinanceSource()
        await source.bookings(3, 2026)

        expect(source.partner).toBeNull()
        expect(source.transfers).toBe(true)
        expect(source.invoiceHref(5)).toBe('/station/finance/invoices/5')
        expect(source.paymentCodePath({counterpartyId: 4})).toBe('/finance/counterparties/4/payment-code')
        expect(client.get).toHaveBeenCalledWith('/finance/accounts/3/bookings', {params: {year: 2026}})
    })

    it('reaches a shared account through the partner station, without transfers', async () => {
        const source = partnerFinanceSource('st-2', 'acc-9')
        await source.bookings(9, 2026)
        await source.createBooking(9, {bookedOn: '2026-05-01', amountCents: 100} as never)

        expect(source.transfers).toBe(false)
        expect(source.partner).toEqual({stationUid: 'st-2', accountUid: 'acc-9'})
        expect(source.accountHref(9)).toBe('/station/finance/partners/st-2/accounts/acc-9')
        expect(source.invoiceHref(5)).toBe('/station/finance/partners/st-2/accounts/acc-9/invoices/5')
        expect(source.invoiceFilePath(5, true)).toBe('/federated/finance/st-2/accounts/acc-9/invoices/5/file?original=true')
        expect(source.paymentCodePath({memberId: 7})).toBe('/federated/finance/st-2/accounts/acc-9/payment-code?memberId=7')
        expect(client.get).toHaveBeenCalledWith('/federated/finance/st-2/accounts/acc-9/bookings', {params: {year: 2026}})
        expect(client.post).toHaveBeenCalledWith('/federated/finance/st-2/accounts/acc-9/bookings', expect.objectContaining({amountCents: 100}))
        expect(await source.accounts()).toEqual([{account: {id: 9}, access: 'BOOKKEEPER'}])
        expect(client.get).not.toHaveBeenCalledWith(expect.stringMatching(/^\/finance\//), expect.anything())
    })

    it('keeps the statements and dues of a shared account at the partner station, and its years closed there', async () => {
        const source = partnerFinanceSource('st-2', 'acc-9')
        await source.confirmStatement(4, [])
        const open = await source.openDues(9)

        expect(source.statementHref(4)).toBe('/station/finance/partners/st-2/accounts/acc-9/statements/4')
        expect(source.closeYear).toBeUndefined()
        expect(client.post).toHaveBeenCalledWith('/federated/finance/st-2/accounts/acc-9/statements/4/confirm', {decisions: []})
        expect(open.map(entry => entry.id)).toEqual([10, 20])
    })
})
