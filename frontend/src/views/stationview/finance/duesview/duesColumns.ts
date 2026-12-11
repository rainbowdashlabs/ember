/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceDuesEntry, FinanceDuesFee, FinanceDuesPlan} from '@/api/generated/schema'
import {DUES_STATUS_ORDER, PLAN_KINDS, duesKindOf, duesLeft} from '@/components/finance/dues'
import {currentPeriod} from '@/components/finance/duesFees'
import {formatCents} from '@/components/finance/money'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

function money<T>(key: string, label: string, cents: (row: T) => number): TableColumn<T> {
    return {key, label, type: ColumnTypes.NUMBER, value: cents, display: row => formatCents(cents(row))}
}

/**
 * The columns of the dues plans: what each is called and what kind it is, for which year and account, when the dues
 * are due, how many members owe under it, how many are still open, and what is missing and paid.
 *
 * @param t           translates the labels
 * @param accountName the name of where a plan's dues are paid
 */
export function duesPlanColumns(t: Translate, accountName: (plan: FinanceDuesPlan) => string): TableColumn<FinanceDuesPlan>[] {
    return [
        {key: 'name', label: t('finance.dues.name'), type: ColumnTypes.TEXT, value: plan => plan.name, pinned: true},
        {
            key: 'kind',
            label: t('finance.dues.kindLabel'),
            type: ColumnTypes.ENUM,
            value: plan => duesKindOf(plan),
            options: enumOptions(PLAN_KINDS, kind => t(`finance.dues.kind.${kind}`)),
        },
        {key: 'year', label: t('finance.dues.year'), type: ColumnTypes.NUMBER, value: plan => plan.year},
        {key: 'account', label: t('finance.dues.account'), type: ColumnTypes.TEXT, value: plan => accountName(plan)},
        {key: 'dueOn', label: t('finance.dues.dueDate'), type: ColumnTypes.DATE, value: plan => plan.dueOn},
        {key: 'members', label: t('finance.dues.members'), type: ColumnTypes.NUMBER, value: plan => plan.entryCount},
        {key: 'open', label: t('finance.dues.openCount'), type: ColumnTypes.NUMBER, value: plan => plan.openCount},
        money('missing', t('finance.dues.missing'), plan => plan.missingCents),
        money('paid', t('finance.dues.paid'), plan => plan.paidCents),
    ]
}

/**
 * The columns of the standing fees: what each is called and asks in full, and where its current period stands: its
 * year, how many members owe under it, how many are still open, and what is missing and paid.
 *
 * @param t translates the labels
 */
export function duesFeeColumns(t: Translate): TableColumn<FinanceDuesFee>[] {
    const current = (fee: FinanceDuesFee) => currentPeriod(fee)
    return [
        {key: 'name', label: t('finance.dues.name'), type: ColumnTypes.TEXT, value: fee => fee.name, pinned: true},
        money('amount', t('finance.dues.amount'), fee => fee.amountCents),
        {key: 'year', label: t('finance.dues.fee.currentYear'), type: ColumnTypes.NUMBER, value: fee => current(fee)?.year ?? 0,
            display: fee => String(current(fee)?.year ?? '')},
        {key: 'members', label: t('finance.dues.members'), type: ColumnTypes.NUMBER, value: fee => current(fee)?.entryCount ?? 0},
        {key: 'open', label: t('finance.dues.openCount'), type: ColumnTypes.NUMBER, value: fee => current(fee)?.openCount ?? 0},
        money('missing', t('finance.dues.missing'), fee => current(fee)?.missingCents ?? 0),
        money('paid', t('finance.dues.paid'), fee => current(fee)?.paidCents ?? 0),
    ]
}

/**
 * The columns of the dues under one plan, or of the open dues of every plan: who owes, under which plan
 * where several are listed, what they owe, paid and still owe, and where it stands.
 *
 * @param t        translates the labels
 * @param withPlan whether the plan is a column, for a list across plans
 */
export function duesEntryColumns(t: Translate, withPlan: boolean): TableColumn<FinanceDuesEntry>[] {
    const plan: TableColumn<FinanceDuesEntry>[] = withPlan
        ? [
            {key: 'plan', label: t('finance.dues.plan'), type: ColumnTypes.TEXT, value: entry => entry.planName},
            {key: 'dueOn', label: t('finance.dues.dueDate'), type: ColumnTypes.DATE, value: entry => entry.dueOn},
        ]
        : []
    return [
        {key: 'member', label: t('finance.dues.member'), type: ColumnTypes.TEXT, value: entry => entry.memberName, pinned: true},
        {key: 'reference', label: t('finance.dues.reference'), type: ColumnTypes.TEXT, value: entry => entry.reference},
        ...plan,
        money('amount', t('finance.dues.amount'), entry => entry.amountCents),
        money('minimum', t('finance.dues.minimum'), entry => entry.minimumCents),
        money('paid', t('finance.dues.paid'), entry => entry.paidCents),
        money('left', t('finance.dues.left'), duesLeft),
        {
            key: 'status',
            label: t('finance.invoices.statusLabel'),
            type: ColumnTypes.ENUM,
            value: entry => entry.status,
            options: enumOptions(DUES_STATUS_ORDER, status => t(`finance.dues.status.${status}`)),
        },
    ]
}
