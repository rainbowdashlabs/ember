/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ReimbursementStatus, type FinanceReimbursement} from '@/api/generated/schema'
import {amountWithOpenRest} from '@/components/finance/money'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'
import {stationDayOf} from '@/util/format'

/** The statuses the bookkeepers work through, in the order they come. */
const HANDLED_STATUSES = [ReimbursementStatus.SUBMITTED, ReimbursementStatus.APPROVED, ReimbursementStatus.PAID]

/**
 * The columns of the reimbursements to pay out: when filed, by whom, what for, how much, on which account,
 * and where it stands.
 *
 * The day of filing is the day at the station, so the column shows and filters the same day the station had.
 *
 * @param t           translates the labels
 * @param accountName the name of an account by its id
 * @param timezone    the station's time zone, the reader's own where it keeps none
 */
export function reimbursementColumns(t: Translate, accountName: (id: number) => string, timezone?: string | null): TableColumn<FinanceReimbursement>[] {
    return [
        {key: 'createdAt', label: t('finance.reimbursements.filed'), type: ColumnTypes.DATE, value: entry => stationDayOf(new Date(entry.createdAt), timezone)},
        {key: 'member', label: t('finance.reimbursements.member'), type: ColumnTypes.TEXT, value: entry => entry.memberName, pinned: true},
        {key: 'description', label: t('finance.reimbursements.description'), type: ColumnTypes.TEXT, value: entry => entry.description},
        {
            key: 'amount',
            label: t('finance.bookings.amount'),
            type: ColumnTypes.NUMBER,
            value: entry => entry.amountCents,
            display: entry => amountWithOpenRest(t, entry.amountCents, entry.status === ReimbursementStatus.APPROVED ? entry.paidCents : 0),
        },
        {key: 'account', label: t('finance.invoices.account'), type: ColumnTypes.TEXT, value: entry => entry.accountId === null ? '' : accountName(entry.accountId)},
        {
            key: 'status',
            label: t('finance.invoices.statusLabel'),
            type: ColumnTypes.ENUM,
            value: entry => entry.status,
            options: enumOptions(HANDLED_STATUSES, status => t(`finance.reimbursements.status.${status}`)),
        },
    ]
}
