/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceReimbursement, ReimbursementBudgetHint} from '@/api/generated/schema'

/**
 * Whether money booked on an account and fund counts against the budget of a reimbursement's appointment: any of them
 * for a budget of the whole organisation, else only its own account and fund.
 *
 * @param hint      the budget
 * @param accountId the account
 * @param fundId    the fund of that account, or null
 */
export function budgetCounts(hint: ReimbursementBudgetHint, accountId: number, fundId: number | null): boolean {
    if (hint.accountId === null) return true
    return hint.accountId === accountId && (hint.fundId === null || hint.fundId === fundId)
}

/**
 * The category an approval of a reimbursement starts with: the category of its appointment's budget, where the
 * reimbursement is assigned to an own account and fund that budget counts. A reimbursement forwarded to a partner
 * organisation gets none, since its categories are the partner's.
 *
 * @param reimbursement the reimbursement
 * @param fundId        the fund it is paid from
 * @param offered       the categories the approval offers
 */
export function approvalCategoryOf(reimbursement: FinanceReimbursement, fundId: number | null, offered: readonly number[]): number | null {
    const hint = reimbursement.budgetHint
    const accountId = reimbursement.accountId
    if (!hint || accountId === null || reimbursement.partnerAccountId !== null) return null
    const categoryId = hint.categoryId
    if (categoryId === null || !budgetCounts(hint, accountId, fundId)) return null
    return offered.includes(categoryId) ? categoryId : null
}
