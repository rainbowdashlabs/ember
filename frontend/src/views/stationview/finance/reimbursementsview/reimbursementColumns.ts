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

/** The statuses the people sorting and handling reimbursements work through, in the order they come. */
const HANDLED_STATUSES = [ReimbursementStatus.SUBMITTED, ReimbursementStatus.ASSIGNED, ReimbursementStatus.APPROVED, ReimbursementStatus.PAID]

/**
 * The columns of the reimbursements to sort and to pay out: when filed, by whom, what for, the appointment it was
 * spent for, how much, where it is assigned, and where it stands.
 *
 * The day of filing is the day at the station, so the column shows and filters the same day the station had.
 *
 * @param t         translates the labels
 * @param placeName the name of the account and fund a reimbursement is assigned to, empty while it is not
 * @param timezone  the station's time zone, the reader's own where it keeps none
 */
export function reimbursementColumns(t: Translate, placeName: (entry: FinanceReimbursement) => string, timezone?: string | null): TableColumn<FinanceReimbursement>[] {
    return [
        {key: 'createdAt', label: t('finance.reimbursements.filed'), type: ColumnTypes.DATE, value: entry => stationDayOf(new Date(entry.createdAt), timezone)},
        {key: 'member', label: t('finance.reimbursements.member'), type: ColumnTypes.TEXT, value: entry => entry.memberName, pinned: true},
        {key: 'description', label: t('finance.reimbursements.description'), type: ColumnTypes.TEXT, value: entry => entry.description},
        {key: 'event', label: t('finance.reimbursements.event'), type: ColumnTypes.TEXT, value: entry => entry.eventName ?? ''},
        {
            key: 'amount',
            label: t('finance.bookings.amount'),
            type: ColumnTypes.NUMBER,
            value: entry => entry.amountCents,
            display: entry => amountWithOpenRest(t, entry.amountCents, entry.status === ReimbursementStatus.APPROVED ? entry.paidCents : 0),
        },
        {key: 'account', label: t('finance.reimbursements.assignedTo'), type: ColumnTypes.TEXT, value: placeName},
        {
            key: 'status',
            label: t('finance.invoices.statusLabel'),
            type: ColumnTypes.ENUM,
            value: entry => entry.status,
            options: enumOptions(HANDLED_STATUSES, status => t(`finance.reimbursements.status.${status}`)),
        },
    ]
}
