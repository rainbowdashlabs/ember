/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {createCrudResource} from './crud'
import type {
    AccountRequest,
    AccountSetup,
    BudgetRequest,
    BudgetView,
    FinanceBudget,
    FinanceCategory,
    FinanceCategoryRequest,
    FinanceHolder,
    FinanceSettingsRequest,
    FinanceSettingsResponse,
    HolderRequest,
    ReadableAccount,
} from './generated/schema'

const holders = createCrudResource<FinanceHolder, HolderRequest>('/finance/holders')

/** The parties the station's money belongs to. */
export const listHolders = holders.list
export const createHolder = holders.create
export const updateHolder = holders.update
/** Removes a holder; the server refuses while accounts still belong to it. */
export const removeHolder = holders.remove

const accountSetups = createCrudResource<AccountSetup, AccountRequest, AccountRequest, AccountSetup, AccountSetup, AccountSetup>(
    '/finance/setup/accounts',
)

/** Every account of the station with who keeps its books and who reads it, for setting them up. */
export const listAccountSetups = accountSetups.list
export const createAccount = accountSetups.create
export const updateAccount = accountSetups.update
/** Removes an account with everything recorded on it. */
export const removeAccount = accountSetups.remove

/** Archives an account, or takes an archived one back into use. */
export async function setAccountArchived(id: number, archived: boolean): Promise<AccountSetup> {
    const res = await client.put<AccountSetup>(`/finance/setup/accounts/${id}/archived`, {archived})
    return res.data
}

/** The accounts the reader keeps the books of or reads, each with which of the two it is. */
export async function listReadableAccounts(): Promise<ReadableAccount[]> {
    const res = await client.get<ReadableAccount[]>('/finance/accounts')
    return res.data
}

/** The station's financial year setting, with the current financial year it gives. */
export async function getFinanceSettings(): Promise<FinanceSettingsResponse> {
    const res = await client.get<FinanceSettingsResponse>('/finance/settings')
    return res.data
}

/** Sets the month the station's financial year starts in and who sees its budgets. */
export async function saveFinanceSettings(request: FinanceSettingsRequest): Promise<FinanceSettingsResponse> {
    const res = await client.put<FinanceSettingsResponse>('/finance/settings', request)
    return res.data
}

const categories = createCrudResource<FinanceCategory, FinanceCategoryRequest>('/finance/categories')

/** The station's categories, each top-level one followed by the ones below it. */
export const listCategories = categories.list
export const createCategory = categories.create
export const updateCategory = categories.update
/** Removes a category with its budgets; the server refuses while categories sit below it. */
export const removeCategory = categories.remove

/** Archives a category, or takes an archived one back into use. */
export async function setCategoryArchived(id: number, archived: boolean): Promise<FinanceCategory> {
    const res = await client.put<FinanceCategory>(`/finance/categories/${id}/archived`, {archived})
    return res.data
}

const budgets = createCrudResource<BudgetView, BudgetRequest, BudgetRequest, BudgetView, FinanceBudget, FinanceBudget>('/finance/budgets')

/** The budgets the reader sees, the earliest first, each with what it holds today. */
export const listBudgets = budgets.list
/** Sets a budget aside, on its own or as a part of another. */
export const createBudget = budgets.create
/** Changes a budget; its parent stays whatever is sent. */
export const updateBudget = budgets.update
/** Removes a budget together with its parts. */
export const removeBudget = budgets.remove
