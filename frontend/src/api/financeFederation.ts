/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {queryParams} from './crud'
import {uploadFile} from './upload'
import {withReadableRefusal} from './finance'
import type {
    AccountOpening,
    AccountSummary,
    BookingLine,
    BookingRequest,
    BudgetRequest,
    Counterparty,
    FederatedFinanceAccount,
    FinanceReachedPartnerAccount,
    FederatedFinanceBudgets,
    FederatedOverviewAccount,
    FinanceAccountShare,
    FinanceCsvFormat,
    FinanceDocument,
    FinanceCsvMapping,
    FinanceCsvPreset,
    FinanceDuesEntry,
    FinanceDuesPaymentRequest,
    FinanceDuesPayment,
    FinanceDuesPlan,
    FinanceStatement,
    FinanceStatementDecision,
    FinanceStatementView,
    FinanceYearState,
    FinanceBooking,
    FinanceBudget,
    FinanceGivenBudgetSetup,
    FinanceInvoiceRequest,
    FinancePartnerActivity,
    FinanceShareLevel,
    FinanceSharedAccountSetup,
    FinanceSharePartner,
    InvoiceDirection,
    InvoicePaymentRequest,
    InvoiceView,
    MemberBankDetails,
    MemberCompletion,
    OpeningRequest,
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

/** What the people of partner stations changed on an account, the latest first. */
export async function listPartnerActivity(accountId: number): Promise<FinancePartnerActivity[]> {
    const res = await client.get<FinancePartnerActivity[]>(`/finance/accounts/${accountId}/partner-activity`)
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
export async function createFederatedBudget(stationUid: string, request: BudgetRequest): Promise<FinanceBudget> {
    const res = await client.post<FinanceBudget>(`/federated/finance/${stationUid}/budgets`, request)
    return res.data
}

/** Changes a part of a budget a partner station gives to this station. */
export async function updateFederatedBudget(stationUid: string, budgetId: number, request: BudgetRequest): Promise<FinanceBudget> {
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

/** What a shared account held and moved in a financial year. */
export async function getFederatedSummary(stationUid: string, accountUid: string, year?: number | null): Promise<AccountSummary> {
    const res = await client.get<AccountSummary>(`${federatedAccountPath(stationUid, accountUid)}/summary`, {params: queryParams({year})})
    return res.data
}

/** The bookings of a shared account in a financial year. */
export async function listFederatedBookings(stationUid: string, accountUid: string, year?: number | null): Promise<BookingLine[]> {
    const res = await client.get<BookingLine[]>(`${federatedAccountPath(stationUid, accountUid)}/bookings`, {params: queryParams({year})})
    return res.data
}

/** Books money on a shared account. */
export async function createFederatedBooking(stationUid: string, accountUid: string, request: BookingRequest): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`${federatedAccountPath(stationUid, accountUid)}/bookings`, request)
    return res.data
}

/** Changes a booking on a shared account. */
export async function updateFederatedBooking(stationUid: string, accountUid: string, bookingId: number, request: BookingRequest): Promise<FinanceBooking> {
    const res = await client.put<FinanceBooking>(`${federatedAccountPath(stationUid, accountUid)}/bookings/${bookingId}`, request)
    return res.data
}

/** Removes a booking from a shared account. */
export async function removeFederatedBooking(stationUid: string, accountUid: string, bookingId: number): Promise<void> {
    await client.delete(`${federatedAccountPath(stationUid, accountUid)}/bookings/${bookingId}`)
}

/** Sets the day a shared account's books start. */
export async function setFederatedOpening(stationUid: string, accountUid: string, request: OpeningRequest): Promise<AccountOpening> {
    const res = await client.put<AccountOpening>(`${federatedAccountPath(stationUid, accountUid)}/opening`, request)
    return res.data
}

/** The invoices on a shared account. */
export async function listFederatedInvoices(stationUid: string, accountUid: string): Promise<InvoiceView[]> {
    const res = await client.get<InvoiceView[]>(`${federatedAccountPath(stationUid, accountUid)}/invoices`)
    return res.data
}

/** One invoice on a shared account. */
export async function getFederatedInvoice(stationUid: string, accountUid: string, id: number): Promise<InvoiceView> {
    const res = await client.get<InvoiceView>(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}`)
    return res.data
}

/** The file of an invoice on a shared account. */
export async function getFederatedInvoiceFile(stationUid: string, accountUid: string, id: number, original = false): Promise<Blob> {
    const path = `${federatedAccountPath(stationUid, accountUid)}/invoices/${id}/file`
    const res = await withReadableRefusal(client.get<Blob>(path, {params: queryParams({original: original || null}), responseType: 'blob'}))
    return res.data
}

/** Puts a file in as an invoice on a shared account; at most 10 MB travel to the partner station. */
export async function uploadFederatedInvoice(stationUid: string, accountUid: string, file: File, direction: InvoiceDirection): Promise<InvoiceView> {
    return uploadFile<InvoiceView>(`${federatedAccountPath(stationUid, accountUid)}/invoices`, {file, direction})
}

/** Changes what is known about an invoice on a shared account. */
export async function updateFederatedInvoice(stationUid: string, accountUid: string, id: number, request: FinanceInvoiceRequest): Promise<InvoiceView> {
    const res = await client.put<InvoiceView>(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}`, request)
    return res.data
}

/** Takes a checked invoice on a shared account out of the inbox. */
export async function approveFederatedInvoice(stationUid: string, accountUid: string, id: number): Promise<InvoiceView> {
    const res = await client.post<InvoiceView>(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}/approve`)
    return res.data
}

/** Cancels an invoice on a shared account, or takes a cancelled one back. */
export async function setFederatedInvoiceCancelled(stationUid: string, accountUid: string, id: number, cancelled: boolean): Promise<InvoiceView> {
    const res = await client.put<InvoiceView>(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}/cancelled`, {cancelled})
    return res.data
}

/** Removes an invoice on a shared account. */
export async function removeFederatedInvoice(stationUid: string, accountUid: string, id: number): Promise<void> {
    await client.delete(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}`)
}

/** Pays an open invoice on a shared account. */
export async function payFederatedInvoice(stationUid: string, accountUid: string, id: number, request: InvoicePaymentRequest): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}/payment`, request)
    return res.data
}

/** Undoes the payment of an invoice on a shared account. */
export async function undoFederatedInvoicePayment(stationUid: string, accountUid: string, id: number): Promise<void> {
    await client.delete(`${federatedAccountPath(stationUid, accountUid)}/invoices/${id}/payment`)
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

/** The members' bank details of the station keeping a shared account, for its bookkeepers. */
export async function listFederatedMemberBanks(stationUid: string, accountUid: string): Promise<MemberBankDetails[]> {
    const res = await client.get<MemberBankDetails[]>(`${federatedAccountPath(stationUid, accountUid)}/member-banks`)
    return res.data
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

/** The payments of dues on a shared account. */
export async function listFederatedDuesPayments(stationUid: string, accountUid: string, entryId: number): Promise<FinanceDuesPayment[]> {
    const res = await client.get<FinanceDuesPayment[]>(`${federatedAccountPath(stationUid, accountUid)}/dues/entries/${entryId}/payments`)
    return res.data
}

/** Books a payment of dues on a shared account. */
export async function payFederatedDues(stationUid: string, accountUid: string, entryId: number, request: FinanceDuesPaymentRequest): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`${federatedAccountPath(stationUid, accountUid)}/dues/entries/${entryId}/payments`, request)
    return res.data
}

/** Undoes a payment of dues on a shared account. */
export async function undoFederatedDuesPayment(stationUid: string, accountUid: string, entryId: number, bookingId: number): Promise<void> {
    await client.delete(`${federatedAccountPath(stationUid, accountUid)}/dues/entries/${entryId}/payments/${bookingId}`)
}

/** The statements of a shared account still waiting for review. */
export async function listFederatedStatements(stationUid: string, accountUid: string): Promise<FinanceStatement[]> {
    const res = await client.get<FinanceStatement[]>(`${federatedAccountPath(stationUid, accountUid)}/statements`)
    return res.data
}

/** How the CSV statements of a shared account are read. */
export async function getFederatedStatementFormat(stationUid: string, accountUid: string): Promise<FinanceCsvFormat> {
    const res = await client.get<FinanceCsvFormat>(`${federatedAccountPath(stationUid, accountUid)}/statement-format`)
    return res.data
}

/** Reads a statement file for a shared account at the station keeping it; a file crosses up to 10 MB. */
export async function uploadFederatedStatement(
    stationUid: string,
    accountUid: string,
    file: File,
    layout: {preset?: FinanceCsvPreset | null, mapping?: FinanceCsvMapping | null, detect?: boolean} = {},
): Promise<FinanceStatementView> {
    return uploadFile<FinanceStatementView>(`${federatedAccountPath(stationUid, accountUid)}/statements`, {
        file,
        preset: layout.preset ?? null,
        mapping: layout.mapping ? JSON.stringify(layout.mapping) : null,
        detect: layout.detect ? 'true' : null,
    })
}

/** A statement of a shared account with its lines. */
export async function getFederatedStatement(stationUid: string, accountUid: string, statementId: number): Promise<FinanceStatementView> {
    const res = await client.get<FinanceStatementView>(`${federatedAccountPath(stationUid, accountUid)}/statements/${statementId}`)
    return res.data
}

/** Confirms lines of a statement of a shared account, all together or none. */
export async function confirmFederatedStatement(
    stationUid: string, accountUid: string, statementId: number, decisions: FinanceStatementDecision[],
): Promise<FinanceStatementView> {
    const res = await client.post<FinanceStatementView>(`${federatedAccountPath(stationUid, accountUid)}/statements/${statementId}/confirm`, {decisions})
    return res.data
}

/** Throws away a statement of a shared account none of whose lines is confirmed. */
export async function removeFederatedStatement(stationUid: string, accountUid: string, statementId: number): Promise<void> {
    await client.delete(`${federatedAccountPath(stationUid, accountUid)}/statements/${statementId}`)
}

/** Where a financial year of a shared account stands with its close. */
export async function getFederatedYearState(stationUid: string, accountUid: string, year: number): Promise<FinanceYearState> {
    const res = await client.get<FinanceYearState>(`${federatedAccountPath(stationUid, accountUid)}/years/${year}`)
    return res.data
}


/** The year report of a shared account, the PDF or the ZIP with everything behind it. */
export async function getFederatedYearReport(stationUid: string, accountUid: string, year: number, kind: 'report' | 'archive'): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`${federatedAccountPath(stationUid, accountUid)}/years/${year}/${kind}`, {responseType: 'blob'}))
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
