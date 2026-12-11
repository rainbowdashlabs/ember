/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {GearReimbursement, ProcurementBudget} from '@/api/generated/schema'
import {formatCents} from '@/components/finance/money'
import {formatDate} from '@/util/format'

/** The slice of vue-i18n's translate the labels need. */
type Translate = (key: string, named?: Record<string, unknown>) => string

/**
 * How the budget an order is ordered against is named: its own name with its category, or its category alone, for a
 * reader of the budget; anybody else learns only that one is chosen.
 *
 * @param budget the budget as the reader sees it
 * @param t      the translator
 */
export function procurementBudgetLabel(budget: ProcurementBudget, t: Translate): string {
    if (!budget.readable) return t('procurement.budgetChosen')
    const name = budget.name?.trim() ?? ''
    const category = budget.categoryName ?? ''
    return name === '' ? category : `${name} (${category})`
}

/**
 * How a paid reimbursement is offered for the gear of an order: who laid the money out, for what, its amount and the
 * day it was paid.
 *
 * @param reimbursement the reimbursement
 */
export function gearReimbursementLabel(reimbursement: GearReimbursement): string {
    const parts = [reimbursement.memberName, reimbursement.description, formatCents(reimbursement.amountCents)]
    if (reimbursement.paidOn) parts.push(formatDate(reimbursement.paidOn))
    return parts.filter(part => !!part).join(' · ')
}
