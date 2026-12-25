/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import { createCrudResource } from './crud'
import { uploadFile } from './upload'
import type { CreateProcurementRequest, CreateStorageProcurementRequest, EventBudgetChoice, GearReimbursement, InvoiceProcurement, IssueFromStockResponse, ProcurementResponse } from './generated/schema'

const procurement = createCrudResource<ProcurementResponse, CreateProcurementRequest>('/procurement')

export const listProcurement = procurement.list
export const createProcurement = procurement.create
export const deleteProcurement = procurement.remove

/** Creates procurements for storage, one per piece, from lines of size, quantity and price per piece. */
export async function createForStorage(request: CreateStorageProcurementRequest): Promise<ProcurementResponse[]> {
    const res = await client.post<ProcurementResponse[]>('/procurement/storage', request)
    return res.data
}

export async function listOpen(): Promise<ProcurementResponse[]> {
    const res = await client.get<ProcurementResponse[]>('/procurement/open')
    return res.data
}

export async function fulfill(id: number): Promise<void> {
    await client.put(`/procurement/${id}/fulfill`)
}

/** Settles an order with a piece already in storage, handing it out through a movement. */
export async function issueFromStock(id: number, itemId: number): Promise<IssueFromStockResponse> {
    const res = await client.post<IssueFromStockResponse>(`/procurement/${id}/issue-from-stock`, {itemId})
    return res.data
}

/** Orders the replacement a swap is waiting for, when nothing fitting is free in storage. */
export async function procureForSwap(movementId: number): Promise<ProcurementResponse> {
    const res = await client.post<ProcurementResponse>(`/movements/${movementId}/procure`)
    return res.data
}

/** Marks a planned order as ordered. */
export async function markOrdered(id: number): Promise<void> {
    await client.put(`/procurement/${id}/ordered`)
}

/** Puts an ordered order back to planned. */
export async function markPlanned(id: number): Promise<void> {
    await client.delete(`/procurement/${id}/ordered`)
}

/** Sets what an order cost, or clears the price with null. */
export async function setPrice(id: number, priceCents: number | null): Promise<void> {
    await client.put(`/procurement/${id}/price`, {priceCents})
}

/** Names the incoming invoice an order was bought on; its amount is shared out as the prices of every order naming it. */
export async function linkInvoice(id: number, invoiceId: number): Promise<ProcurementResponse> {
    const res = await client.put<ProcurementResponse>(`/procurement/${id}/invoice`, {invoiceId})
    return res.data
}

/** Hands in the invoice of an order: it goes into the finance inbox and the order names it. */
export async function handInInvoice(id: number, file: File, title?: string | null): Promise<ProcurementResponse> {
    return uploadFile<ProcurementResponse>(`/procurement/${id}/invoice`, {file, title: title || null})
}

/** Names one incoming invoice for several orders at once; its amount is shared out as the prices of every order naming it. */
export async function linkInvoiceToAll(procurementIds: number[], invoiceId: number): Promise<ProcurementResponse[]> {
    const res = await client.put<ProcurementResponse[]>('/procurement/invoice', {procurementIds, invoiceId})
    return res.data
}

/** Hands in one invoice for several orders: it goes into the finance inbox once and every order names it. */
export async function handInInvoiceForAll(procurementIds: number[], file: File, title?: string | null): Promise<ProcurementResponse[]> {
    return uploadFile<ProcurementResponse[]>('/procurement/invoice', {file, title: title || null, procurementIds: procurementIds.join(',')})
}

/** Lets an order name no invoice any more; its price stays. */
export async function unlinkInvoice(id: number): Promise<void> {
    await client.delete(`/procurement/${id}/invoice`)
}

/** The budgets the reader may order procurements against: those they own or read, of this financial year and later ones. */
export async function listBudgetChoices(): Promise<EventBudgetChoice[]> {
    const res = await client.get<EventBudgetChoice[]>('/procurement/budget-choices')
    return res.data
}

/** Orders an order against a budget, or against none with null. */
export async function chooseBudget(id: number, budgetId: number | null): Promise<ProcurementResponse> {
    const res = await client.put<ProcurementResponse>(`/procurement/${id}/budget`, {budgetId})
    return res.data
}

/** The paid reimbursements the reader may name as what paid for the gear of an order. */
export async function listReimbursementChoices(): Promise<GearReimbursement[]> {
    const res = await client.get<GearReimbursement[]>('/procurement/reimbursement-choices')
    return res.data
}

/** Names the paid reimbursement that paid for an order's gear; its amount is shared out as the prices of every order naming it. */
export async function linkReimbursement(id: number, reimbursementId: number): Promise<ProcurementResponse> {
    const res = await client.put<ProcurementResponse>(`/procurement/${id}/reimbursement`, {reimbursementId})
    return res.data
}

/** Lets an order name no reimbursement any more; its price stays. */
export async function unlinkReimbursement(id: number): Promise<void> {
    await client.delete(`/procurement/${id}/reimbursement`)
}

/** The orders naming an invoice the reader sees. */
export async function listInvoiceProcurements(invoiceId: number): Promise<InvoiceProcurement[]> {
    const res = await client.get<InvoiceProcurement[]>(`/finance/invoices/${invoiceId}/procurements`)
    return res.data
}
