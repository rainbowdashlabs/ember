/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AccountAccess, type FinanceAccount, type FinanceReachedPartnerAccount, type ReadableAccount, type ReadableFund} from '@/api/generated/schema'
import {listMyFunds, listReadableAccounts} from '@/api/finance'
import {listReachedPartnerAccounts} from '@/api/financeFederation'

/**
 * What a reader reaches of the station's finances: the accounts they read or keep the books of as a whole, the
 * funds they read or keep the books of on their own, and the accounts of partner stations dues may be collected on.
 */
export interface FinanceReachView {
    accounts: readonly ReadableAccount[]
    funds: readonly ReadableFund[]
    partners?: readonly FinanceReachedPartnerAccount[]
    /** Whether the reader sets up the station's finances, who alone keeps dues whose partner account is gone. */
    managesFinances?: boolean
}

/** Where a dues plan or its dues are paid: an own account and fund, or an account of a partner station. */
export interface DuesTargetRef {
    accountId: number | null
    fundId: number | null
    partnerAccountId: number | null
}

/** A reach of nothing, until it is loaded. */
export const NO_REACH: FinanceReachView = {accounts: [], funds: [], partners: []}

/** Loads what the reader reaches; whatever cannot be read counts as nothing. */
export async function loadReach(): Promise<FinanceReachView> {
    const [accounts, funds, partners] = await Promise.all([
        listReadableAccounts().catch(() => []), listMyFunds().catch(() => []), listReachedPartnerAccounts().catch(() => []),
    ])
    return {accounts, funds, partners}
}

/**
 * Whether the reader keeps the books of dues: of their own account or fund, or of the partner's account they are
 * collected on.
 *
 * @param reach  what the reader reaches
 * @param target where the dues are paid
 */
export function booksTarget(reach: FinanceReachView, target: DuesTargetRef): boolean {
    if (target.accountId !== null) return booksOn(reach, target.accountId, target.fundId)
    if (target.partnerAccountId === null) return reach.managesFinances === true
    return (reach.partners ?? []).some(entry => entry.id === target.partnerAccountId && entry.access === AccountAccess.BOOKKEEPER)
}

/**
 * The name of where dues are paid: an own account, or a partner's account with its station.
 *
 * @param reach  what the reader reaches
 * @param target where the dues are paid
 * @return the name, or nothing where the reader does not reach it or the partner account is gone
 */
export function targetNameIn(reach: FinanceReachView, target: DuesTargetRef): string | undefined {
    if (target.accountId !== null) return accountNameIn(reach, target.accountId)
    const partner = (reach.partners ?? []).find(entry => entry.id === target.partnerAccountId)
    return partner ? `${partner.name} (${partner.stationName})` : undefined
}

/**
 * Where the account dues are paid to opens, for a reader who reads it as a whole or reads the dues' fund: an account
 * of the station, or a partner's account shared with it.
 *
 * @param reach  what the reader reaches
 * @param target where the dues are paid
 * @return the address, or nothing where the reader does not read the account
 */
export function targetHrefIn(reach: FinanceReachView, target: DuesTargetRef): string | undefined {
    if (target.accountId !== null) {
        return readsOn(reach, target.accountId, target.fundId) ? `/station/finance/accounts/${target.accountId}` : undefined
    }
    const partner = (reach.partners ?? []).find(entry => entry.id === target.partnerAccountId)
    return partner ? `/station/finance/partners/${partner.stationUid}/accounts/${partner.accountUid}` : undefined
}

/**
 * The partners' accounts the reader keeps the books of, where dues may be collected.
 *
 * @param reach what the reader reaches
 */
export function bookablePartners(reach: FinanceReachView): FinanceReachedPartnerAccount[] {
    return (reach.partners ?? []).filter(entry => entry.access === AccountAccess.BOOKKEEPER)
}

/**
 * Whether the reader keeps the books of a record of an account, or of one of its funds: as a keeper of the whole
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
 * Whether the reader reads a record of an account: as a reader of the whole account, or of the record's fund.
 *
 * @param reach     what the reader reaches
 * @param accountId the record's account
 * @param fundId    the record's fund, or null
 */
export function readsOn(reach: FinanceReachView, accountId: number, fundId: number | null | undefined): boolean {
    if (reach.accounts.some(readable => readable.account.id === accountId)) return true
    return fundId !== null && fundId !== undefined && reach.funds.some(entry => entry.fund.id === fundId)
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
 * The accounts whose books the reader keeps as a whole. Only their keepers sort the invoice inbox, handle
 * reimbursements and issue donation receipts; a keeper of one fund issues invoices within that fund only.
 *
 * @param reach what the reader reaches
 */
export function wholeBookkeeping(reach: FinanceReachView): FinanceAccount[] {
    return reach.accounts.filter(readable => readable.access === AccountAccess.BOOKKEEPER).map(readable => readable.account)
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
