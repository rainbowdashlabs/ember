/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AccountAccess, type FinanceAccount, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import {listMyFunds, listReadableAccounts} from '@/api/finance'

/**
 * What a reader reaches of the station's finances: the accounts they read or keep the books of as a whole, and the
 * funds they read or keep the books of on their own.
 */
export interface FinanceReachView {
    accounts: readonly ReadableAccount[]
    funds: readonly ReadableFund[]
}

/** A reach of nothing, until it is loaded. */
export const NO_REACH: FinanceReachView = {accounts: [], funds: []}

/** Loads what the reader reaches; whatever cannot be read counts as nothing. */
export async function loadReach(): Promise<FinanceReachView> {
    const [accounts, funds] = await Promise.all([listReadableAccounts().catch(() => []), listMyFunds().catch(() => [])])
    return {accounts, funds}
}

/**
 * Whether the reader keeps the books of a record of an account, kept for a fund or for none: as a keeper of the whole
 * account, or of that fund.
 *
 * @param reach     what the reader reaches
 * @param accountId the record's account
 * @param fundId    the record's fund, or null
 */
export function booksOn(reach: FinanceReachView, accountId: number, fundId: number | null | undefined): boolean {
    if (reach.accounts.some(readable => readable.account.id === accountId && readable.access === AccountAccess.BOOKKEEPER)) return true
    return fundId !== null && fundId !== undefined
        && reach.funds.some(entry => entry.fund.id === fundId && entry.access === AccountAccess.BOOKKEEPER)
}

/**
 * The accounts the reader books on, as a whole or through a fund of them, each once, by name.
 *
 * @param reach what the reader reaches
 */
export function bookableAccounts(reach: FinanceReachView): FinanceAccount[] {
    const accounts = new Map<number, FinanceAccount>()
    reach.accounts.filter(readable => readable.access === AccountAccess.BOOKKEEPER).forEach(readable => accounts.set(readable.account.id, readable.account))
    reach.funds.filter(entry => entry.access === AccountAccess.BOOKKEEPER).forEach(entry => accounts.set(entry.account.id, entry.account))
    return [...accounts.values()]
}

/**
 * The ids of the accounts whose books the reader keeps as a whole, who alone sort the invoice inbox.
 *
 * @param reach what the reader reaches
 */
export function wholeBookkeeping(reach: FinanceReachView): number[] {
    return reach.accounts.filter(readable => readable.access === AccountAccess.BOOKKEEPER).map(readable => readable.account.id)
}

/**
 * The name of an account the reader reaches as a whole or through a fund of it.
 *
 * @param reach     what the reader reaches
 * @param accountId the account
 * @return its name, or nothing for an account the reader does not reach
 */
export function accountNameIn(reach: FinanceReachView, accountId: number | null | undefined): string | undefined {
    if (accountId === null || accountId === undefined) return undefined
    return reach.accounts.find(readable => readable.account.id === accountId)?.account.name
        ?? reach.funds.find(entry => entry.account.id === accountId)?.account.name
}
