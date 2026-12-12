/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {
    BorrowerInvoice,
    CartDetails,
    CartLineCheck,
    CartView,
    LendingRequestResponse,
    MemberLoanDraft,
    NewCartLine,
    OwnLoanDetail,
    OwnLoanMessage,
    OwnLoanView,
    RemoteLendingDocument,
} from './generated/schema'

/** The member's own list of gear to borrow from the station. */
export async function getOwnCart(): Promise<CartView> {
    return (await client.get<CartView>('/lending/own/cart')).data
}

/** Sets the days, the occasion and the note of the member's own list. */
export async function setOwnCartDetails(details: CartDetails): Promise<CartView> {
    return (await client.put<CartView>('/lending/own/cart', details)).data
}

/** Puts gear of the station in the member's own list. */
export async function addOwnCartLine(line: NewCartLine): Promise<CartView> {
    return (await client.post<CartView>('/lending/own/cart/lines', line)).data
}

export async function setOwnCartQuantity(lineId: number, quantity: number): Promise<CartView> {
    return (await client.put<CartView>(`/lending/own/cart/lines/${lineId}`, {quantity})).data
}

export async function removeOwnCartLine(lineId: number): Promise<CartView> {
    return (await client.delete<CartView>(`/lending/own/cart/lines/${lineId}`)).data
}

/** What of the member's own list is free on its days. */
export async function checkOwnCart(): Promise<CartLineCheck[]> {
    return (await client.get<CartLineCheck[]>('/lending/own/cart/check')).data
}

/** Sends the member's own list to the station as one request. */
export async function checkoutOwnCart(): Promise<OwnLoanView> {
    return (await client.post<OwnLoanView>('/lending/own/cart/checkout')).data
}

/** The member's own loans and those of the people in their care, newest first. */
export async function listOwnLoans(): Promise<OwnLoanView[]> {
    return (await client.get<OwnLoanView[]>('/lending/own/loans')).data
}

export async function getOwnLoan(loanId: number): Promise<OwnLoanDetail> {
    return (await client.get<OwnLoanDetail>(`/lending/own/loans/${loanId}`)).data
}

/** Withdraws one of the member's own loans while the station has not answered it. */
export async function withdrawOwnLoan(loanId: number): Promise<OwnLoanView> {
    return (await client.post<OwnLoanView>(`/lending/own/loans/${loanId}/withdraw`)).data
}

export async function listOwnLoanMessages(loanId: number): Promise<OwnLoanMessage[]> {
    return (await client.get<OwnLoanMessage[]>(`/lending/own/loans/${loanId}/messages`)).data
}

export async function sendOwnLoanMessage(loanId: number, message: string): Promise<OwnLoanMessage> {
    return (await client.post<OwnLoanMessage>(`/lending/own/loans/${loanId}/messages`, {message})).data
}

/** The documents of the gear of one of the member's loans, while it is handed over. */
export async function listOwnLoanDocuments(loanId: number): Promise<RemoteLendingDocument[]> {
    return (await client.get<RemoteLendingDocument[]>(`/lending/own/loans/${loanId}/documents`)).data
}

/** Where one of those documents is downloaded from. */
/** The invoice of the member's own loan and what is still open of it; null while none is issued. */
export async function getOwnLoanInvoice(loanId: number): Promise<BorrowerInvoice | null> {
    const response = await client.get<BorrowerInvoice | ''>(`/lending/own/loans/${loanId}/invoice`)
    return response.status === 204 || !response.data ? null : response.data
}

/** Where the invoice's PDF of the member's own loan is read, relative to the API. */
export function ownLoanInvoiceFileUrl(loanId: number): string {
    return `/lending/own/loans/${loanId}/invoice/file`
}

/** Where the payment code of the member's own loan is read, relative to the API and behind the session. */
export function ownLoanPaymentCodeUrl(loanId: number): string {
    return `/lending/own/loans/${loanId}/invoice/payment-code`
}

export function ownLoanDocumentUrl(loanId: number, documentId: number): string {
    return `/lending/own/loans/${loanId}/documents/${documentId}/file`
}

/** Lends gear of the station to one of its members, approved at once. */
export async function lendToMember(draft: MemberLoanDraft): Promise<LendingRequestResponse> {
    return (await client.post<LendingRequestResponse>('/lending/member-loans', draft)).data
}
