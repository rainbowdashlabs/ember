/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {ChargesView, InvoicePositionDraft} from './generated/schema'

/** What a loan to a guest or a member charges, with its totals and the address its invoice goes to. */
export async function getLoanCharges(requestId: number): Promise<ChargesView> {
    return (await client.get<ChargesView>(`/lending/requests/${requestId}/charges`)).data
}

/** Replaces the charges of a loan, in their order; none removes them all. */
export async function saveLoanCharges(requestId: number, charges: InvoicePositionDraft[]): Promise<ChargesView> {
    return (await client.put<ChargesView>(`/lending/requests/${requestId}/charges`, {charges})).data
}

/** Writes the address the invoice of a loan goes to; a blank one forgets it. */
export async function saveBillingAddress(requestId: number, address: string): Promise<ChargesView> {
    return (await client.put<ChargesView>(`/lending/requests/${requestId}/billing-address`, {address})).data
}
