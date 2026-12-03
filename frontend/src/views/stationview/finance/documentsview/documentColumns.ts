/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceDocument} from '@/api/generated/schema'
import {FINANCE_DOCUMENT_KINDS} from '@/components/finance/financeDocuments'
import {formatCents} from '@/components/finance/money'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/**
 * The columns of issued invoices and donation receipts: the number, what it is, to whom, the amount, the day of
 * issue and when it was last mailed.
 *
 * @param t translates the labels
 */
export function documentColumns(t: Translate): TableColumn<FinanceDocument>[] {
    return [
        {key: 'reference', label: t('finance.documents.reference'), type: ColumnTypes.TEXT, value: document => document.reference, pinned: true},
        {
            key: 'kind',
            label: t('finance.documents.kindLabel'),
            type: ColumnTypes.ENUM,
            value: document => document.kind,
            options: enumOptions(FINANCE_DOCUMENT_KINDS, kind => t(`finance.documents.kind.${kind}`)),
        },
        {key: 'recipient', label: t('finance.documents.recipient'), type: ColumnTypes.TEXT, value: document => document.recipientName},
        {
            key: 'amount',
            label: t('finance.bookings.amount'),
            type: ColumnTypes.NUMBER,
            value: document => document.amountCents,
            display: document => formatCents(document.amountCents),
        },
        {key: 'issuedOn', label: t('finance.documents.issuedOn'), type: ColumnTypes.DATE, value: document => document.issuedOn},
        {key: 'sent', label: t('finance.documents.sent'), type: ColumnTypes.DATE, value: document => document.lastSentAt?.slice(0, 10) ?? ''},
    ]
}
