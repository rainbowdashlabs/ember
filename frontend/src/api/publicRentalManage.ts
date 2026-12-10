/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {BorrowerInvoice, GuestAgreementView, GuestAgreementResponse, GuestChange, GuestMessage, GuestRentalView, GuestSigning, RemoteLendingDocument} from './generated/schema'

export type {GuestRentalState, GuestRentalView} from './generated/schema'

function base(token: string): string {
    return `/public/rental/${encodeURIComponent(token)}`
}

/** A guest's request by the link's token. Reading it changes nothing. */
export async function getGuestRental(token: string): Promise<GuestRentalView> {
    return (await client.get<GuestRentalView>(base(token))).data
}

/** Changes the days and lines of a request the station has not answered yet. */
export async function changeGuestRental(token: string, change: GuestChange): Promise<void> {
    await client.put(base(token), change)
}

/** Withdraws the request: one not confirmed yet is dropped, an answered one ends as declined. */
export async function withdrawGuestRental(token: string): Promise<void> {
    await client.post(`${base(token)}/withdrawn`)
}

/** The messages between the guest and the station; none while the request waits for its confirmation. */
export async function listGuestRentalMessages(token: string): Promise<GuestMessage[]> {
    return (await client.get<GuestMessage[]>(`${base(token)}/messages`)).data
}

export async function sendGuestRentalMessage(token: string, text: string): Promise<void> {
    await client.post(`${base(token)}/messages`, {text})
}

/** The documents of the rented gear, while the guest has it. */
export async function listGuestRentalDocuments(token: string): Promise<RemoteLendingDocument[]> {
    return (await client.get<RemoteLendingDocument[]>(`${base(token)}/documents`)).data
}

export function guestRentalDocumentUrl(token: string, documentId: number): string {
    return `${base(token)}/documents/${documentId}/file`
}

/** Deletes the guest's data at once; the link is unknown afterwards. */
export async function deleteGuestData(token: string): Promise<void> {
    await client.post(`${base(token)}/data-deleted`)
}

/** The rental agreement of the guest's loan, or null where the loan has none. */
export async function getGuestAgreement(token: string): Promise<GuestAgreementView | null> {
    return (await client.get<GuestAgreementResponse>(`${base(token)}/agreement`)).data.agreement
}

/** The rental agreement as a PDF, sealed with the guest's signature once signed. */
export function guestAgreementFileUrl(token: string): string {
    return `${base(token)}/agreement/file`
}

/** Signs the rental agreement with the confirmed statement, the name signed under and the drawn picture. */
export async function signGuestAgreement(token: string, signing: GuestSigning): Promise<void> {
    await client.post(`${base(token)}/agreement/signature`, signing)
}

/** The invoice of the guest's loan and what is still open of it; null while none is issued. */
export async function getGuestRentalInvoice(token: string): Promise<BorrowerInvoice | null> {
    const response = await client.get<BorrowerInvoice | ''>(`${base(token)}/invoice`)
    return response.status === 204 || !response.data ? null : response.data
}

/** Where the invoice's PDF is read, relative to the API. */
export function guestRentalInvoiceFileUrl(token: string): string {
    return `${base(token)}/invoice/file`
}

/** The payment code for what is still open, as an address an image loads from. */
export function guestRentalPaymentCodeUrl(token: string): string {
    return `${client.defaults.baseURL ?? ''}${base(token)}/invoice/payment-code`
}
