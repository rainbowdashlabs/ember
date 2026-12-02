/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {isAxiosError} from 'axios'
import client from './client'
import {createCrudResource, queryParams} from './crud'
import type {
    AccountRequest,
    AccountSetup,
    BudgetRequest,
    BudgetView,
    Counterparty,
    FinanceBudget,
    FinanceCategory,
    FinanceCategoryRequest,
    FinanceCounterpartyRequest,
    FinanceHolder,
    FinanceSettingsRequest,
    FinanceSettingsResponse,
    HolderRequest,
    MemberBankDetails,
    MemberBankRequest,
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

/**
 * Makes a refusal of a request that asked for a picture readable. Such a request takes its answer as
 * a blob, the refusal included, so its code would stay hidden in the blob and the reader would see a
 * generic failure instead of the sentence for it.
 */
async function withReadableRefusal<T>(request: Promise<T>): Promise<T> {
    try {
        return await request
    } catch (e) {
        if (isAxiosError(e) && e.response?.data instanceof Blob) {
            const text = await e.response.data.text()
            try {
                e.response.data = JSON.parse(text)
            } catch {
                e.response.data = text
            }
        }
        throw e
    }
}

/** What a payment code is drawn for: an amount in cents and a purpose, both optional. */
export interface PaymentCodeQuery {
    amountCents?: number | null
    text?: string | null
}

/**
 * Draws a payment code from an address, the picture a banking app scans to fill in a transfer.
 *
 * @param path  where the code is drawn, below the API prefix
 * @param query the amount and the purpose to fill in
 */
export async function getPaymentCode(path: string, query: PaymentCodeQuery): Promise<Blob> {
    const params = queryParams({amountCents: query.amountCents, text: query.text || null})
    const res = await withReadableRefusal(client.get<Blob>(path, {params, responseType: 'blob'}))
    return res.data
}

/** Where the payment code of an entry of the address book is drawn. */
export function counterpartyPaymentCodePath(id: number): string {
    return `/finance/counterparties/${id}/payment-code`
}

/** Where the payment code to pay a member is drawn. */
export function memberPaymentCodePath(memberId: number): string {
    return `/finance/members/${memberId}/payment-code`
}

const counterparties = createCrudResource<Counterparty, FinanceCounterpartyRequest>('/finance/counterparties')

/** The address book of the station's finances, archived entries last. */
export const listCounterparties = counterparties.list
export const createCounterparty = counterparties.create
export const updateCounterparty = counterparties.update
export const removeCounterparty = counterparties.remove

/** Archives an entry of the address book, or takes it back into use. */
export async function setCounterpartyArchived(id: number, archived: boolean): Promise<Counterparty> {
    const res = await client.put<Counterparty>(`/finance/counterparties/${id}/archived`, {archived})
    return res.data
}

/** The reader's own bank details for being paid back, or null where none are stored. */
export async function getOwnBank(): Promise<MemberBankDetails | null> {
    const res = await client.get<MemberBankDetails>('/finance/me/bank')
    return res.status === 204 ? null : res.data
}

/** Stores the reader's own bank details, in place of those before. */
export async function saveOwnBank(request: MemberBankRequest): Promise<MemberBankDetails> {
    const res = await client.put<MemberBankDetails>('/finance/me/bank', request)
    return res.data
}

/** Removes the reader's own bank details. */
export async function removeOwnBank(): Promise<void> {
    await client.delete('/finance/me/bank')
}

/** A member's bank details, for whoever keeps the books paying them, or null where none are stored. */
export async function getMemberBank(memberId: number): Promise<MemberBankDetails | null> {
    const res = await client.get<MemberBankDetails>(`/finance/members/${memberId}/bank`)
    return res.status === 204 ? null : res.data
}

/** The bank details of every member of the station that has stored some, for whoever keeps the books. */
export async function listMemberBanks(): Promise<MemberBankDetails[]> {
    const res = await client.get<MemberBankDetails[]>('/finance/members/bank')
    return res.data
}

/** Stores a member's bank details on their behalf, in place of those before. */
export async function saveMemberBank(memberId: number, request: MemberBankRequest): Promise<MemberBankDetails> {
    const res = await client.put<MemberBankDetails>(`/finance/members/${memberId}/bank`, request)
    return res.data
}

/** Removes a member's bank details. */
export async function removeMemberBank(memberId: number): Promise<void> {
    await client.delete(`/finance/members/${memberId}/bank`)
}
