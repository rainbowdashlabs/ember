/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {CategoryDirection, type EventBudget, type EventBudgetChoice, type FinanceAccount, type FinanceCategory, type FinanceFund} from '@/api/generated/schema'
import type {DuesTargetDraft} from './dues'

/** The slice of vue-i18n's translate the labels need. */
type Translate = (key: string, named?: Record<string, unknown>) => string

/**
 * How a budget an appointment may spend is offered: its own name, else its category's, with the account it is kept
 * for, or the whole organisation.
 *
 * @param choice the budget
 * @param t      the translator
 */
export function eventBudgetLabel(choice: EventBudgetChoice, t: Translate): string {
    const name = choice.name.trim() === '' ? choice.categoryName : `${choice.name} (${choice.categoryName})`
    return `${name} · ${choice.accountName ?? t('finance.budgets.event.stationWide')}`
}

/**
 * What a fee asked on an appointment starts with, taken from the budget the appointment spends: the budget's account
 * where the reader keeps its books and it is not archived, its fund where the reader keeps that fund and it is not
 * archived, and its category where it takes income and is not archived. Anything else is left to the dialog. A budget
 * the reader does not see, or one of no account, leaves the fee as it is.
 *
 * @param budget     the appointment's budget as the reader sees it
 * @param accounts   the accounts the reader may ask a fee on
 * @param keptFunds  the funds of the budget's account whose books the reader keeps
 * @param categories the station's categories
 */
export function feeDefaultsOf(
    budget: EventBudget | null,
    accounts: readonly FinanceAccount[],
    keptFunds: readonly FinanceFund[],
    categories: readonly FinanceCategory[],
): Partial<DuesTargetDraft> {
    const planned = budget?.budget?.budget
    if (!planned || planned.accountId === null) return {}
    const accountId = planned.accountId
    if (!accounts.some(account => account.id === accountId && !account.archived)) return {}
    const fund = keptFunds.find(candidate => candidate.id === planned.fundId && candidate.accountId === accountId && !candidate.archived)
    const category = categories.find(candidate => candidate.id === planned.categoryId)
    const takesIncome = category !== undefined && category.direction !== CategoryDirection.EXPENSE && !category.archived
    return {
        accountId,
        partnerAccountId: null,
        ...(fund ? {fundId: fund.id} : {}),
        ...(takesIncome ? {categoryId: planned.categoryId} : {}),
    }
}
