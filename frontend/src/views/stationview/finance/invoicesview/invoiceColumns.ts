/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {InvoiceOrigin, InvoiceStatus, type InvoiceView} from '@/api/generated/schema'
import {INVOICE_STATE_ORDER, invoiceState} from '@/components/finance/invoices'
import {amountWithOpenRest} from '@/components/finance/money'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/** The origins in the order a filter offers them. */
const ORIGIN_ORDER: readonly InvoiceOrigin[] = [InvoiceOrigin.UPLOADED, InvoiceOrigin.ISSUED, InvoiceOrigin.DUES, InvoiceOrigin.COLLECTIVE, InvoiceOrigin.RECEIPT]

/**
 * The columns of the invoice list: whether it was received or sent, the due date, the day it was paid, who it is from or
 * to, how it came to the station, its number, the gross amount, the account, the category, and where it stands, so
 * as to distinguish an open invoice paid in part. The day it was paid, its number and the category start hidden, so the
 * table fits a common screen without scrolling; the column choice shows them. An invoice not yet read in shows its file's title in place of a payee.
 *
 * @param t            translates the labels
 * @param accountName  the name of an account by its id
 * @param categoryName the name of a category by its id
 */
export function invoiceColumns(t: Translate, accountName: (id: number) => string, categoryName: (id: number) => string): TableColumn<InvoiceView>[] {
    return [
        {
            key: 'direction',
            label: t('finance.invoices.direction'),
            type: ColumnTypes.ENUM,
            value: view => view.invoice.direction,
            options: enumOptions(['INCOMING', 'OUTGOING'], direction => t(`finance.invoices.directionName.${direction}`)),
        },
        {key: 'dueDate', label: t('finance.invoices.dueDate'), type: ColumnTypes.DATE, value: view => view.invoice.dueDate},
        {key: 'paidOn', label: t('finance.invoices.paidOn'), type: ColumnTypes.DATE, value: view => view.invoice.paidOn, defaultVisible: false},
        {key: 'payee', label: t('finance.invoices.payee'), type: ColumnTypes.TEXT, value: view => view.invoice.counterpartyName || view.title, pinned: true},
        {
            key: 'origin',
            label: t('finance.invoices.originLabel'),
            type: ColumnTypes.ENUM,
            value: view => view.origin,
            options: enumOptions(ORIGIN_ORDER, origin => t(`finance.invoices.origin.${origin}`)),
        },
        {key: 'number', label: t('finance.invoices.number'), type: ColumnTypes.TEXT, value: view => view.invoice.invoiceNumber, defaultVisible: false},
        {
            key: 'amount',
            label: t('finance.invoices.amount'),
            type: ColumnTypes.NUMBER,
            value: view => view.invoice.amountCents,
            display: view => view.invoice.amountCents === null ? '' : amountWithOpenRest(t, view.invoice.amountCents, view.invoice.status === InvoiceStatus.OPEN ? view.invoice.paidCents : 0),
        },
        {key: 'account', label: t('finance.invoices.account'), type: ColumnTypes.TEXT, value: view => view.invoice.accountId === null ? '' : accountName(view.invoice.accountId)},
        {key: 'category', label: t('finance.invoices.category'), type: ColumnTypes.TEXT, value: view => view.invoice.categoryId === null ? '' : categoryName(view.invoice.categoryId), defaultVisible: false},
        {
            key: 'status',
            label: t('finance.invoices.statusLabel'),
            type: ColumnTypes.ENUM,
            value: view => invoiceState(view.invoice),
            options: enumOptions(INVOICE_STATE_ORDER, state => t(`finance.invoices.status.${state}`)),
        },
    ]
}
