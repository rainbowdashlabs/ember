/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {ChargesView, InvoicePositionDraft, LoanInvoiceView} from './generated/schema'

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

/** Where the invoice of a loan stands, and what keeps it from being issued. */
export async function getLoanInvoice(requestId: number): Promise<LoanInvoiceView> {
    return (await client.get<LoanInvoiceView>(`/lending/requests/${requestId}/invoice`)).data
}

/** Issues the invoice of a loan from its charges through the finances. */
export async function issueLoanInvoice(requestId: number): Promise<LoanInvoiceView> {
    return (await client.post<LoanInvoiceView>(`/lending/requests/${requestId}/invoice`)).data
}

/** The address of a loan's current invoice as a PDF, or of an earlier one by its number. */
export function loanInvoiceFileUrl(requestId: number, reference?: string): string {
    const base = `/lending/requests/${requestId}/invoice/file`
    return reference ? `${base}?reference=${encodeURIComponent(reference)}` : base
}

/** Mails the current invoice of a loan to the borrower through the finances. */
export async function sendLoanInvoice(requestId: number): Promise<LoanInvoiceView> {
    return (await client.post<LoanInvoiceView>(`/lending/requests/${requestId}/invoice/sent`)).data
}
