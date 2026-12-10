/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {withReadableRefusal} from './finance'
import type {
    BudgetDraft,
    Counterparty,
    FederatedFinanceAccount,
    FinanceReachedPartnerAccount,
    FederatedFinanceBudgets,
    FederatedOverviewAccount,
    FinanceAccountShare,
    FinanceDocument,
    FinanceDuesEntry,
    FinanceDuesPlan,
    FinanceBudget,
    FinanceFund,
    FinanceGivenBudgetSetup,
    FinanceShareLevel,
    FinanceSharedAccountSetup,
    FinanceSharePartner,
    MemberBankDetails,
    MemberCompletion,
    RemoteFinanceSettings,
    RestrictionAudience,
} from './generated/schema'

/**
 * The finances shared between partner stations: what this station shares with its partners and gives to
 * them, and the accounts and budgets partners share with it, read and kept from here.
 */

/** The partner stations the finances can be shared with: active pairs with the finances switched on. */
export async function listSharePartners(): Promise<FinanceSharePartner[]> {
    const res = await client.get<FinanceSharePartner[]>('/finance/share-partners')
    return res.data
}

/** The partner stations an account is shared with. */
export async function listAccountShares(accountId: number): Promise<FinanceAccountShare[]> {
    const res = await client.get<FinanceAccountShare[]>(`/finance/accounts/${accountId}/shares`)
    return res.data
}

/** Shares an account with a partner station, or changes how far. */
export async function shareAccount(accountId: number, partnerId: number, level: FinanceShareLevel): Promise<FinanceAccountShare[]> {
    const res = await client.put<FinanceAccountShare[]>(`/finance/accounts/${accountId}/shares/${partnerId}`, {level})
    return res.data
}

/** Stops sharing an account with a partner station. */
export async function unshareAccount(accountId: number, partnerId: number): Promise<FinanceAccountShare[]> {
    const res = await client.delete<FinanceAccountShare[]>(`/finance/accounts/${accountId}/shares/${partnerId}`)
    return res.data
}

/** The partner stations a fund is shared with on its own. */
export async function listFundShares(fundId: number): Promise<FinanceAccountShare[]> {
    const res = await client.get<FinanceAccountShare[]>(`/finance/setup/funds/${fundId}/shares`)
    return res.data
}

/** Shares one fund of a split account with a partner station, or changes how far. */
export async function shareFund(fundId: number, partnerId: number, level: FinanceShareLevel): Promise<FinanceAccountShare[]> {
    const res = await client.put<FinanceAccountShare[]>(`/finance/setup/funds/${fundId}/shares/${partnerId}`, {level})
    return res.data
}

/** Stops sharing a fund with a partner station. */
export async function unshareFund(fundId: number, partnerId: number): Promise<FinanceAccountShare[]> {
    const res = await client.delete<FinanceAccountShare[]>(`/finance/setup/funds/${fundId}/shares/${partnerId}`)
    return res.data
}

/** The partner stations a budget is given to, by their partner rows. */
export async function listBudgetPartners(budgetId: number): Promise<number[]> {
    const res = await client.get<number[]>(`/finance/budgets/${budgetId}/partners`)
    return res.data
}

/** Gives a budget to the partner stations named and takes it from every other. */
export async function giveBudget(budgetId: number, partnerIds: number[]): Promise<number[]> {
    const res = await client.put<number[]>(`/finance/budgets/${budgetId}/partners`, {partnerIds})
    return res.data
}

/** The accounts partner stations share with this station, with who of it reaches them. */
export async function listSharedAccountSetups(): Promise<FinanceSharedAccountSetup[]> {
    const res = await client.get<FinanceSharedAccountSetup[]>('/federated/finance/shared-accounts')
    return res.data
}

/** Names who of this station keeps the books of a shared account and who reads it. */
export async function setSharedAccountRoles(id: number, bookkeepers: RestrictionAudience, viewers: RestrictionAudience): Promise<void> {
    await client.put(`/federated/finance/shared-accounts/${id}`, {bookkeepers, viewers})
}

/** The budgets partner stations give to this station, with who of it owns them. */
export async function listGivenBudgetSetups(): Promise<FinanceGivenBudgetSetup[]> {
    const res = await client.get<FinanceGivenBudgetSetup[]>('/federated/finance/given-budgets')
    return res.data
}

/** Names who of this station owns a budget a partner station gives to it. */
export async function setGivenBudgetOwners(id: number, owners: RestrictionAudience): Promise<void> {
    await client.put(`/federated/finance/given-budgets/${id}`, {owners})
}

/** The accounts partner stations share that the reader reaches, as this station knows them, without asking the partners. */
export async function listReachedPartnerAccounts(): Promise<FinanceReachedPartnerAccount[]> {
    const res = await client.get<FinanceReachedPartnerAccount[]>('/federated/finance/reached-accounts')
    return res.data
}

/** The accounts partner stations share that the reader reaches, as their stations name them now. */
export async function listFederatedAccounts(): Promise<FederatedFinanceAccount[]> {
    const res = await client.get<FederatedFinanceAccount[]>('/federated/finance/accounts')
    return res.data
}

/** The shared accounts the reader reaches, at a glance. */
export async function getFederatedOverview(): Promise<FederatedOverviewAccount[]> {
    const res = await client.get<FederatedOverviewAccount[]>('/federated/finance/overview')
    return res.data
}

/** The budgets of partner stations the reader sees. */
export async function listFederatedBudgets(): Promise<FederatedFinanceBudgets[]> {
    const res = await client.get<FederatedFinanceBudgets[]>('/federated/finance/budgets')
    return res.data
}

/** Splits a part off a budget a partner station gives to this station. */
export async function createFederatedBudget(stationUid: string, request: BudgetDraft): Promise<FinanceBudget> {
    const res = await client.post<FinanceBudget>(`/federated/finance/${stationUid}/budgets`, request)
    return res.data
}

/** Changes a part of a budget a partner station gives to this station. */
export async function updateFederatedBudget(stationUid: string, budgetId: number, request: BudgetDraft): Promise<FinanceBudget> {
    const res = await client.put<FinanceBudget>(`/federated/finance/${stationUid}/budgets/${budgetId}`, request)
    return res.data
}

/** Removes a part of a budget a partner station gives to this station. */
export async function removeFederatedBudget(stationUid: string, budgetId: number): Promise<void> {
    await client.delete(`/federated/finance/${stationUid}/budgets/${budgetId}`)
}

/** Where a shared account is addressed. */
export function federatedAccountPath(stationUid: string, accountUid: string): string {
    return `/federated/finance/${stationUid}/accounts/${accountUid}`
}

/** One shared account the reader reaches. */
export async function getFederatedAccount(stationUid: string, accountUid: string): Promise<FederatedFinanceAccount> {
    const res = await client.get<FederatedFinanceAccount>(federatedAccountPath(stationUid, accountUid))
    return res.data
}

/** How the station keeping a shared account keeps its finances, with its categories. */
export async function getFederatedSettings(stationUid: string, accountUid: string): Promise<RemoteFinanceSettings> {
    const res = await client.get<RemoteFinanceSettings>(`${federatedAccountPath(stationUid, accountUid)}/settings`)
    return res.data
}

/** The address book of the station keeping a shared account, for its bookkeepers. */
export async function listFederatedCounterparties(stationUid: string, accountUid: string): Promise<Counterparty[]> {
    const res = await client.get<Counterparty[]>(`${federatedAccountPath(stationUid, accountUid)}/counterparties`)
    return res.data
}

/** The members of the station keeping a shared account by name, for its bookkeepers. */
export async function listFederatedMembers(stationUid: string, accountUid: string): Promise<MemberCompletion[]> {
    const res = await client.get<MemberCompletion[]>(`${federatedAccountPath(stationUid, accountUid)}/members`)
    return res.data
}

/**
 * A fund as far as choosing it takes: what the station keeping a shared account sends of its funds, and what of an own
 * fund a booking's fund choice reads.
 */
export type FundChoice = Pick<FinanceFund, 'id' | 'name' | 'archived'>

/**
 * The funds a bookkeeper of a shared account books on or sends a reimbursement to: every fund of an account shared
 * whole, archived ones included, or the one fund shared.
 */
export async function listFederatedFunds(stationUid: string, accountUid: string): Promise<FundChoice[]> {
    const res = await client.get<FundChoice[]>(`${federatedAccountPath(stationUid, accountUid)}/funds`)
    return res.data
}

/** The members' bank details of the station keeping a shared account, for its bookkeepers. */
export async function listFederatedMemberBanks(stationUid: string, accountUid: string): Promise<MemberBankDetails[]> {
    const res = await client.get<MemberBankDetails[]>(`${federatedAccountPath(stationUid, accountUid)}/member-banks`)
    return res.data
}

/** Where the payment code of an open incoming invoice on a shared account or fund is drawn. */
export function federatedInvoicePaymentCodePath(stationUid: string, accountUid: string, invoiceId: number): string {
    return `${federatedAccountPath(stationUid, accountUid)}/invoices/${invoiceId}/payment-code`
}

/** Where the payment code for an entry or a member of the station keeping a shared account is drawn. */
export function federatedPaymentCodePath(stationUid: string, accountUid: string, payee: {counterpartyId?: number, memberId?: number}): string {
    const query = payee.counterpartyId !== undefined ? `counterpartyId=${payee.counterpartyId}` : `memberId=${payee.memberId ?? ''}`
    return `${federatedAccountPath(stationUid, accountUid)}/payment-code?${query}`
}

/** The dues plans paid into a shared account, for whoever keeps its books. */
export async function listFederatedDuesPlans(stationUid: string, accountUid: string): Promise<FinanceDuesPlan[]> {
    const res = await client.get<FinanceDuesPlan[]>(`${federatedAccountPath(stationUid, accountUid)}/dues/plans`)
    return res.data
}

/** What each member owes under a dues plan of a shared account. */
export async function listFederatedDuesEntries(stationUid: string, accountUid: string, planId: number): Promise<FinanceDuesEntry[]> {
    const res = await client.get<FinanceDuesEntry[]>(`${federatedAccountPath(stationUid, accountUid)}/dues/plans/${planId}/entries`)
    return res.data
}

/** The invoices and donation receipts the keeping station issued on a shared account, for whoever keeps its books. */
export async function listFederatedDocuments(stationUid: string, accountUid: string): Promise<FinanceDocument[]> {
    const res = await client.get<FinanceDocument[]>(`${federatedAccountPath(stationUid, accountUid)}/documents`)
    return res.data
}

/** The PDF of a document issued on a shared account. */
export async function getFederatedDocumentFile(stationUid: string, accountUid: string, documentId: number): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`${federatedAccountPath(stationUid, accountUid)}/documents/${documentId}/file`, {responseType: 'blob'}))
    return res.data
}
