/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    CategoryDirection,
    InvoiceDirection,
    InvoiceStatus,
    type FinanceCategory,
    type FinanceInvoice,
    type InvoiceDraft,
    type InvoiceView,
} from '@/api/generated/schema'
import {categoryTree} from './categories'
import {centsAsInput, parseEuro} from './money'
import {payeeKindOf, payeeRequest, type PayeeDraft} from './payee'

/** The tabs of the invoice list: the inbox, the invoices received and the invoices sent. */
export type InvoiceTab = 'INBOX' | 'INCOMING' | 'OUTGOING'

/**
 * The tab an invoice is listed in: the inbox while it waits there, else the tab of its direction. A reimbursement's
 * receipt is an invoice received, so it is listed with those.
 *
 * @param invoice the invoice
 */
export function invoiceTabOf(invoice: Pick<FinanceInvoice, 'status' | 'direction'>): InvoiceTab {
    if (invoice.status === InvoiceStatus.INBOX) return 'INBOX'
    return invoice.direction === InvoiceDirection.INCOMING ? 'INCOMING' : 'OUTGOING'
}

/**
 * The tab the list opens on where the address names none: the inbox where it is offered and holds something, then the
 * first tab with an invoice waiting for payment, else the invoices received.
 *
 * @param views   the invoices the reader sees
 * @param offered the tabs offered, in their order
 */
export function openingInvoiceTab(views: readonly InvoiceView[], offered: readonly InvoiceTab[]): InvoiceTab {
    const holds = (tab: InvoiceTab, wanted: (view: InvoiceView) => boolean) =>
        views.some(view => invoiceTabOf(view.invoice) === tab && wanted(view))
    if (offered.includes('INBOX') && holds('INBOX', () => true)) return 'INBOX'
    return offered.find(tab => tab !== 'INBOX' && holds(tab, view => view.invoice.status === InvoiceStatus.OPEN)) ?? 'INCOMING'
}

/** Where an invoice stands as its list shows it: its status, so as to distinguish an open invoice paid in part. */
export type InvoiceState = InvoiceStatus | 'PARTLY_PAID'

/** The states in the order a filter offers them. */
export const INVOICE_STATE_ORDER: readonly InvoiceState[] = [InvoiceStatus.INBOX, InvoiceStatus.OPEN, 'PARTLY_PAID', InvoiceStatus.PAID, InvoiceStatus.CANCELLED]

/**
 * Where an invoice stands: an open one with a payment on it is paid in part.
 *
 * @param invoice the invoice
 */
export function invoiceState(invoice: Pick<FinanceInvoice, 'status' | 'paidCents'>): InvoiceState {
    return invoice.status === InvoiceStatus.OPEN && invoice.paidCents > 0 ? 'PARTLY_PAID' : invoice.status
}

/**
 * Whether an invoice waits for payment past its due date.
 *
 * @param invoice the invoice
 * @param today   the station's day, as an ISO date
 */
export function isOverdue(invoice: Pick<FinanceInvoice, 'status' | 'dueDate'>, today: string): boolean {
    return invoice.status === InvoiceStatus.OPEN && invoice.dueDate !== null && invoice.dueDate < today
}

/**
 * The VAT contained in a gross amount at a rate, rounded to the cent: the gross less the gross without
 * the tax.
 *
 * @param grossCents  the gross amount in cents
 * @param ratePermille the rate in thousandths, 190 for 19 %
 */
export function vatSuggestion(grossCents: number, ratePermille: number): number {
    return Math.round(grossCents - grossCents * 1000 / (1000 + ratePermille))
}

/**
 * A rate in percent as typed, `19` or `7,5`, in thousandths, or `null` for anything that is not one.
 * At most one decimal is kept, which is what thousandths hold.
 *
 * @param text the rate as typed
 */
export function parsePercent(text: string): number | null {
    const written = text.replace(/[\s%]/g, '').replace(',', '.')
    if (!/^\d+(\.\d)?$/.test(written)) return null
    return Math.round(Number(written) * 10)
}

/**
 * A rate in thousandths as it is put into an input, `19` or `7,5`.
 *
 * @param permille the rate in thousandths
 */
export function percentAsInput(permille: number): string {
    return permille % 10 === 0 ? String(permille / 10) : `${Math.floor(permille / 10)},${permille % 10}`
}

/** An invoice as its form edits it. */
export interface InvoiceFormDraft extends PayeeDraft {
    direction: InvoiceDirection
    accountId: number | null
    /** The fund of its account the invoice belongs to, or null for the account's first fund and without an account. */
    fundId: number | null
    categoryId: number | null
    invoiceNumber: string
    invoiceDate: string
    dueDate: string
    /** The gross amount in euros as typed. */
    amount: string
    /** The VAT rate in percent as typed. */
    vatRate: string
    /** The VAT in euros as typed. */
    vat: string
    note: string
}

/**
 * The form an invoice opens with, every amount written as it is typed.
 *
 * @param invoice the invoice
 */
export function invoiceDraft(invoice: FinanceInvoice): InvoiceFormDraft {
    return {
        direction: invoice.direction,
        accountId: invoice.accountId,
        fundId: invoice.fundId ?? null,
        categoryId: invoice.categoryId,
        payeeKind: payeeKindOf(invoice),
        memberId: invoice.memberId,
        counterpartyId: invoice.counterpartyId,
        payeeName: payeeKindOf(invoice) === 'TEXT' ? invoice.counterpartyName : '',
        invoiceNumber: invoice.invoiceNumber,
        invoiceDate: invoice.invoiceDate ?? '',
        dueDate: invoice.dueDate ?? '',
        amount: invoice.amountCents === null ? '' : centsAsInput(invoice.amountCents),
        vatRate: invoice.vatRatePermille === null ? '' : percentAsInput(invoice.vatRatePermille),
        vat: invoice.vatCents === null ? '' : centsAsInput(invoice.vatCents),
        note: invoice.note,
    }
}

/** What in a form is not readable as typed, the first thing found. */
export type InvoiceProblem = 'amount' | 'vatRate' | 'vat'

/**
 * What in a form is typed so it cannot be read: a gross amount that is not above zero, a rate that is
 * not a percentage from 0 to 100, a VAT that is negative or above the gross. Empty fields are fine.
 *
 * @param draft the form
 */
export function invoiceProblem(draft: InvoiceFormDraft): InvoiceProblem | null {
    const amount = draft.amount.trim() === '' ? null : parseEuro(draft.amount)
    if (draft.amount.trim() !== '' && (amount === null || amount <= 0)) return 'amount'
    const rate = draft.vatRate.trim() === '' ? null : parsePercent(draft.vatRate)
    if (draft.vatRate.trim() !== '' && (rate === null || rate > 1000)) return 'vatRate'
    const vat = draft.vat.trim() === '' ? null : parseEuro(draft.vat)
    if (draft.vat.trim() !== '' && (vat === null || vat < 0 || (amount !== null && vat > amount))) return 'vat'
    return null
}

/**
 * Whether a form holds what an invoice needs to leave the inbox: an account, a gross amount and a
 * category.
 *
 * @param draft the form
 */
export function readyForApproval(draft: InvoiceFormDraft): boolean {
    return draft.accountId !== null && draft.categoryId !== null && invoiceProblem(draft) === null && draft.amount.trim() !== ''
}

/**
 * What is sent for a form that passed {@link invoiceProblem}: amounts in cents, the rate in
 * thousandths, empty fields as not given, and the payee as the one kind chosen.
 *
 * @param draft the form
 */
export function invoiceRequest(draft: InvoiceFormDraft): InvoiceDraft {
    const optional = (text: string) => text.trim() === '' ? null : text.trim()
    return {
        direction: draft.direction,
        accountId: draft.accountId,
        fundId: draft.fundId,
        categoryId: draft.categoryId,
        ...payeeRequest(draft),
        invoiceNumber: optional(draft.invoiceNumber),
        invoiceDate: optional(draft.invoiceDate),
        dueDate: optional(draft.dueDate),
        amountCents: draft.amount.trim() === '' ? null : parseEuro(draft.amount),
        vatRatePermille: draft.vatRate.trim() === '' ? null : parsePercent(draft.vatRate),
        vatCents: draft.vat.trim() === '' ? null : parseEuro(draft.vat),
        note: optional(draft.note),
    }
}

/** A category as an invoice can choose it, named with the category it sits below. */
export interface InvoiceCategory {
    id: number
    label: string
}

/**
 * The categories an invoice can take: an incoming one pays out, so spending or both ways; an outgoing
 * one takes in, so income or both ways. Archived ones are left out unless the invoice already has it.
 *
 * @param categories the station's categories
 * @param direction  whether the invoice was received or sent
 * @param current    the category the invoice has now, or nothing
 */
export function invoiceCategories(categories: readonly FinanceCategory[], direction: InvoiceDirection, current: number | null): InvoiceCategory[] {
    const wanted = direction === InvoiceDirection.INCOMING ? CategoryDirection.EXPENSE : CategoryDirection.INCOME
    const nameOf = (id: number | null) => categories.find(category => category.id === id)?.name ?? ''
    return categoryTree(categories)
        .filter(({category}) => category.id === current || !category.archived)
        .filter(({category}) => category.direction === wanted || category.direction === CategoryDirection.BOTH)
        .map(({category, depth}) => ({id: category.id, label: depth === 1 ? `${nameOf(category.parentId)} / ${category.name}` : category.name}))
}
