/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FinanceDocumentKind, type FinanceDocument} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'
import {stationDayOf} from '@/util/format'

/** The kinds of receipt in the order a filter offers them. */
const RECEIPT_KINDS: readonly FinanceDocumentKind[] = [FinanceDocumentKind.DONATION_RECEIPT, FinanceDocumentKind.COLLECTIVE_RECEIPT]

/**
 * The columns of issued donation receipts: the number, which kind of receipt it is, to whom, the amount, the day of
 * issue and when it was last mailed. The day of mailing is the day at the station, so the column shows and filters
 * the same day the station had.
 *
 * @param t        translates the labels
 * @param timezone the station's time zone, the reader's own where it keeps none
 */
export function documentColumns(t: Translate, timezone?: string | null): TableColumn<FinanceDocument>[] {
    return [
        {key: 'reference', label: t('finance.documents.reference'), type: ColumnTypes.TEXT, value: document => document.reference, pinned: true},
        {
            key: 'kind',
            label: t('finance.documents.kindLabel'),
            type: ColumnTypes.ENUM,
            value: document => document.kind,
            options: enumOptions(RECEIPT_KINDS, kind => t(`finance.documents.kind.${kind}`)),
        },
        {key: 'recipient', label: t('finance.documents.recipient'), type: ColumnTypes.TEXT, value: document => document.recipientName},
        {
            key: 'amount',
            label: t('finance.bookings.amount'),
            type: ColumnTypes.NUMBER,
            value: document => document.amountCents,
            display: document => formatCents(document.amountCents),
        },
        {key: 'bookings', label: t('finance.documents.bookings'), type: ColumnTypes.TEXT, value: document => document.bookings.map(booking => booking.reference).join(', ')},
        {key: 'issuedOn', label: t('finance.documents.issuedOn'), type: ColumnTypes.DATE, value: document => document.issuedOn},
        {key: 'sent', label: t('finance.documents.sent'), type: ColumnTypes.DATE, value: document => document.lastSentAt ? stationDayOf(new Date(document.lastSentAt), timezone) : ''},
    ]
}
