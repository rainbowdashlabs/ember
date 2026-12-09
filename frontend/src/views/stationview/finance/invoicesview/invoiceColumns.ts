/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {InvoiceStatus, type InvoiceView} from '@/api/generated/schema'
import {INVOICE_STATUS_ORDER} from '@/components/finance/invoices'
import {amountWithOpenRest} from '@/components/finance/money'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/**
 * The columns of the invoice list: whether it was received or sent, the due date, the day it was paid, who it is from or
 * to, its number, the gross amount, the account, and where it stands. An invoice not yet read in
 * shows its file's title in place of a payee.
 *
 * @param t           translates the labels
 * @param accountName the name of an account by its id
 */
export function invoiceColumns(t: Translate, accountName: (id: number) => string): TableColumn<InvoiceView>[] {
    return [
        {
            key: 'direction',
            label: t('finance.invoices.direction'),
            type: ColumnTypes.ENUM,
            value: view => view.invoice.direction,
            options: enumOptions(['INCOMING', 'OUTGOING'], direction => t(`finance.invoices.directionName.${direction}`)),
        },
        {key: 'dueDate', label: t('finance.invoices.dueDate'), type: ColumnTypes.DATE, value: view => view.invoice.dueDate},
        {key: 'paidOn', label: t('finance.invoices.paidOn'), type: ColumnTypes.DATE, value: view => view.invoice.paidOn},
        {key: 'payee', label: t('finance.invoices.payee'), type: ColumnTypes.TEXT, value: view => view.invoice.counterpartyName || view.title, pinned: true},
        {key: 'number', label: t('finance.invoices.number'), type: ColumnTypes.TEXT, value: view => view.invoice.invoiceNumber},
        {
            key: 'amount',
            label: t('finance.invoices.amount'),
            type: ColumnTypes.NUMBER,
            value: view => view.invoice.amountCents,
            display: view => view.invoice.amountCents === null ? '' : amountWithOpenRest(t, view.invoice.amountCents, view.invoice.status === InvoiceStatus.OPEN ? view.invoice.paidCents : 0),
        },
        {key: 'account', label: t('finance.invoices.account'), type: ColumnTypes.TEXT, value: view => view.invoice.accountId === null ? '' : accountName(view.invoice.accountId)},
        {
            key: 'status',
            label: t('finance.invoices.statusLabel'),
            type: ColumnTypes.ENUM,
            value: view => view.invoice.status,
            options: enumOptions(INVOICE_STATUS_ORDER, status => t(`finance.invoices.status.${status}`)),
        },
    ]
}
