/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {InvoiceDirection, InvoiceStatus, type InvoiceView} from '@/api/generated/schema'
import {ownLedger} from '@/api/ledger'
import {formatCents} from '@/components/finance/money'

/** What an invoice is listed as: who it is from, its number and its amount, as far as they are known. */
export function candidateLabel(view: InvoiceView): string {
    const invoice = view.invoice
    const parts = [invoice.counterpartyName || view.title, invoice.invoiceNumber]
    if (invoice.amountCents != null) parts.push(formatCents(invoice.amountCents))
    return parts.filter(part => !!part).join(' · ')
}

/** The incoming invoices the reader sees that wait for payment or are paid, the only ones an order may name. */
export async function loadInvoiceCandidates(): Promise<InvoiceView[]> {
    const all = await ownLedger.invoices()
    return all.filter(view => view.invoice.direction === InvoiceDirection.INCOMING
        && (view.invoice.status === InvoiceStatus.OPEN || view.invoice.status === InvoiceStatus.PAID))
}
