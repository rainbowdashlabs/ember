/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {isAxiosError} from 'axios'
import client from './client'
import {createCrudResource, queryParams} from './crud'
import {uploadFile} from './upload'
import type {
    FinanceOwnIssuedInvoice,
    EventBudget,
    EventBudgetChoice,
    ReimbursementEvent,
    FinanceChecklist,
    FinanceClosedYear,
    ReportableHolder,
    AccountRequest,
    AccountSetup,
    BudgetDraft,
    BudgetMatchResponse,
    BudgetView,
    Counterparty,
    FinanceBooking,
    FinanceBudget,
    FinanceCategory,
    CategoryDraft,
    FinanceCollectiveReceiptIssue,
    CounterpartyDraft,
    FinanceDocument,
    FinanceDocumentMail,
    InvoiceFeatureMark,
    FinanceDuesEntry,
    FinanceDuesFee,
    FinanceDuesFeeChange,
    FinanceDuesFeeRequest,
    FinanceDuesInvoiceIssue,
    FinanceDuesPlan,
    FinanceDuesPlanChange,
    FinanceDuesPlanRequest,
    FinanceEventDuesRequest,
    FundRequest,
    FundSetup,
    FundMoveResponse,
    ReadableFund,
    FinanceFund,
    FinanceHolder,
    FinanceInvoiceHolder,
    FinanceInvoiceIssue,
    FinanceInvoicePosition,
    FinanceOverview,
    FinanceOwnDonations,
    FinanceOwnDues,
    FinanceOwnReceipt,
    FinancePartyPanel,
    FinanceOwnReceiptRequest,
    FinanceReceiptDonor,
    FinanceReceiptHolder,
    FinanceReceiptIssue,
    FinanceReimbursement,
    FinanceReimbursementApproval,
    FinanceReimbursementAssignment,
    FinanceReimbursementPayment,
    FinanceReimbursementRequest,
    FinanceSettingsRequest,
    FinanceSettingsResponse,
    FinanceYearState,
    HolderDraft,
    MemberBankDetails,
    MemberBankRequest,
    PartnerPayee,
    ReadableAccount,
    ReimbursementTargets,
    RestrictionAudience,
    TransferDraft,
    SignUpPayments,
    PartnerBilling,
    CollectiveInvoiceRequest,
} from './generated/schema'

const holders = createCrudResource<FinanceHolder, HolderDraft>('/finance/holders')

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

/** The marks of the outgoing invoices other features issued that the reader reads, each with its label and link. */
export async function listInvoiceFeatureMarks(): Promise<InvoiceFeatureMark[]> {
    const res = await client.get<InvoiceFeatureMark[]>('/finance/invoice-feature-marks')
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

const categories = createCrudResource<FinanceCategory, CategoryDraft>('/finance/categories')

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

const budgets = createCrudResource<BudgetView, BudgetDraft, BudgetDraft, BudgetView, FinanceBudget, FinanceBudget>('/finance/budgets')

/**
 * The budgets the reader sees in a financial year, each with what it holds and used on either side.
 *
 * @param year the financial year, every year when left out
 */
export async function listBudgets(year?: number): Promise<BudgetView[]> {
    const res = await client.get<BudgetView[]>('/finance/budgets', {params: year === undefined ? {} : {year}})
    return res.data
}

/**
 * Starts a financial year's plan as a copy of the previous year's budgets, for whoever sets up the finances.
 *
 * @param year the financial year to fill, which has no budgets yet
 */
export async function copyPreviousBudgetYear(year: number): Promise<FinanceBudget[]> {
    const res = await client.post<FinanceBudget[]>(`/finance/budgets/years/${year}/copy`)
    return res.data
}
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
export async function withReadableRefusal<T>(request: Promise<T>): Promise<T> {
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

/** The holders whose year report the reader may draw, as they read every account and fund the holder holds. */
export async function listReportableHolders(): Promise<ReportableHolder[]> {
    const res = await client.get<ReportableHolder[]>('/finance/holder-reports')
    return res.data
}

/**
 * The year report of a holder over every account and fund it holds, as a PDF.
 *
 * @param holderId the holder
 * @param year     the financial year
 */
export async function getHolderReport(holderId: number, year: number): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`/finance/holders/${holderId}/year/${year}/report`, {responseType: 'blob'}))
    return res.data
}

/** Where the payment code of an open incoming invoice is drawn. */
export function invoicePaymentCodePath(id: number): string {
    return `/finance/invoices/${id}/payment-code`
}

/**
 * The budget money on a category and an account on a day counts against, where the reader may read it.
 *
 * @param accountId  the account
 * @param categoryId the category
 * @param day        the day as an ISO date, which decides the financial year
 * @param fundId     the fund of the account the money is booked on, its first fund when left out
 */
export async function matchBudget(accountId: number, categoryId: number, day: string, fundId?: number | null): Promise<BudgetMatchResponse> {
    const res = await client.get<BudgetMatchResponse>('/finance/budgets/match', {params: {accountId, categoryId, day, fundId: fundId ?? undefined}})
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

const counterparties = createCrudResource<Counterparty, CounterpartyDraft>('/finance/counterparties')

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

/** One address book entry with its bank details; a fund's bookkeeper gets their payees only, and the read is recorded. */
export async function getCounterparty(id: number): Promise<Counterparty> {
    const res = await client.get<Counterparty>(`/finance/counterparties/${id}`)
    return res.data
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

/** One account the reader reaches, with whether they keep its books or only read it. */
export async function getReadableAccount(id: number): Promise<ReadableAccount> {
    const res = await client.get<ReadableAccount>(`/finance/accounts/${id}`)
    return res.data
}

/** The funds of an account the reader reads as a whole, the first one first. */
export async function listFunds(accountId: number): Promise<FinanceFund[]> {
    const res = await client.get<FinanceFund[]>(`/finance/accounts/${accountId}/funds`)
    return res.data
}

/** The funds the reader reads or keeps the books of without reading the whole account. */
export async function listMyFunds(): Promise<ReadableFund[]> {
    const res = await client.get<ReadableFund[]>('/finance/funds/mine')
    return res.data
}

/** Moves bookings of an account to one of its funds. */
export async function moveBookingsToFund(accountId: number, fundId: number, bookingIds: number[]): Promise<number> {
    const res = await client.put<FundMoveResponse>(`/finance/accounts/${accountId}/funds/${fundId}/bookings`, {bookingIds})
    return res.data.moved
}

/** The funds of an account with their people, for whoever sets up the finances. */
export async function listFundSetups(accountId: number): Promise<FundSetup[]> {
    const res = await client.get<FundSetup[]>(`/finance/setup/accounts/${accountId}/funds`)
    return res.data
}

/** Adds a fund to an account, next to the ones it has. */
export async function createFund(accountId: number, request: FundRequest): Promise<FundSetup> {
    const res = await client.post<FundSetup>(`/finance/setup/accounts/${accountId}/funds`, request)
    return res.data
}

/** Changes a fund's name, holder, opening share and people. */
export async function updateFund(fundId: number, request: FundRequest): Promise<FundSetup> {
    const res = await client.put<FundSetup>(`/finance/setup/funds/${fundId}`, request)
    return res.data
}

/** Archives a fund or takes it back into use. */
export async function setFundArchived(fundId: number, archived: boolean): Promise<FundSetup> {
    const res = await client.put<FundSetup>(`/finance/setup/funds/${fundId}/archived`, {archived})
    return res.data
}

/** Removes a fund no booking belongs to. */
export async function removeFund(fundId: number): Promise<void> {
    await client.delete(`/finance/setup/funds/${fundId}`)
}

/** Moves money from one account to another, booked on both. */
export async function createTransfer(request: TransferDraft): Promise<FinanceBooking[]> {
    const res = await client.post<FinanceBooking[]>('/finance/transfers', request)
    return res.data
}

/** Changes the day, the amount and the purpose of a transfer, named by either of its bookings. */
export async function updateTransfer(bookingId: number, request: TransferDraft): Promise<FinanceBooking[]> {
    const res = await client.put<FinanceBooking[]>(`/finance/transfers/${bookingId}`, request)
    return res.data
}

/** Which steps of the finance setup the organisation has done; for finance managers. */
export async function getFinanceChecklist(): Promise<FinanceChecklist> {
    const res = await client.get<FinanceChecklist>('/finance/setup/checklist')
    return res.data
}

/** The reader's overview of the station's finances: their accounts, waiting invoices, category sums and running budgets. */
export async function getFinanceOverview(): Promise<FinanceOverview> {
    const res = await client.get<FinanceOverview>('/finance/overview')
    return res.data
}

/** The reimbursements the reader asked for, the newest first. */
export async function listOwnReimbursements(): Promise<FinanceReimbursement[]> {
    const res = await client.get<FinanceReimbursement[]>('/finance/reimbursements/mine')
    return res.data
}

/** The reimbursements the reader sorts or handles, each marked with what the reader may do with it. */
export async function listReimbursements(): Promise<FinanceReimbursement[]> {
    const res = await client.get<FinanceReimbursement[]>('/finance/reimbursements')
    return res.data
}

/** The accounts and funds the reader may assign reimbursements to, and the partners' accounts to forward them to. */
export async function listReimbursementTargets(): Promise<ReimbursementTargets> {
    const res = await client.get<ReimbursementTargets>('/finance/reimbursements/targets')
    return res.data
}

/** Where the member of a reimbursement a partner forwarded here is paid to. */
export async function getReimbursementPayee(id: number): Promise<PartnerPayee> {
    const res = await client.get<PartnerPayee>(`/finance/reimbursements/${id}/payee`)
    return res.data
}

/** What a member files: what the money was laid out for, the amount, the receipt and the appointment it was for. */
export interface ReimbursementUpload {
    file: File
    description: string
    amountCents: number
    /** The appointment the money was laid out for, or null for none. */
    eventId: number | null
}

/** Asks the station for money laid out back, with the receipt. */
export async function submitReimbursement(upload: ReimbursementUpload): Promise<FinanceReimbursement> {
    return uploadFile<FinanceReimbursement>('/finance/reimbursements', {
        file: upload.file,
        description: upload.description,
        amountCents: String(upload.amountCents),
        eventId: upload.eventId === null ? null : String(upload.eventId),
    })
}

/** The appointments the reader sees whose name holds a text, to name one on a reimbursement, the latest first. */
export async function searchReimbursementEvents(text: string): Promise<ReimbursementEvent[]> {
    const res = await client.get<ReimbursementEvent[]>('/finance/reimbursements/events', {params: {q: text}})
    return res.data
}

/** Assigns a reimbursement not approved yet to an account and one of its funds, or forwards it to a partner's account. */
export async function assignReimbursement(id: number, request: FinanceReimbursementAssignment): Promise<FinanceReimbursement> {
    const res = await client.post<FinanceReimbursement>(`/finance/reimbursements/${id}/assignment`, request)
    return res.data
}

/** Takes an assigned reimbursement back to sorting; its receipt stays. */
export async function returnReimbursement(id: number): Promise<void> {
    await client.post(`/finance/reimbursements/${id}/return`)
}

/** Changes a reimbursement the reader asked for while it is not approved. */
export async function updateReimbursement(id: number, request: FinanceReimbursementRequest): Promise<FinanceReimbursement> {
    const res = await client.put<FinanceReimbursement>(`/finance/reimbursements/${id}`, request)
    return res.data
}

/** Takes back a reimbursement the reader asked for while it is not approved; its receipt goes with it. */
export async function withdrawReimbursement(id: number): Promise<void> {
    await client.post(`/finance/reimbursements/${id}/withdraw`)
}

/** Approves an assigned reimbursement on its account, on its fund or another one of the account, under a category. */
export async function approveReimbursement(id: number, request: FinanceReimbursementApproval): Promise<FinanceReimbursement> {
    const res = await client.post<FinanceReimbursement>(`/finance/reimbursements/${id}/approve`, request)
    return res.data
}

/** Turns down a reimbursement with a reason the member sees. */
export async function rejectReimbursement(id: number, reason: string): Promise<void> {
    await client.post(`/finance/reimbursements/${id}/reject`, {reason})
}

/** Pays an approved reimbursement by paying its receipt. */
export async function payReimbursement(id: number, request: FinanceReimbursementPayment): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`/finance/reimbursements/${id}/payment`, request)
    return res.data
}

/** The receipt of a reimbursement the reader reads. */
export async function getReimbursementReceipt(id: number): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`/finance/reimbursements/${id}/file`, {responseType: 'blob'}))
    return res.data
}

/** The dues plans paid into the accounts the reader reads, the latest year first. */
export async function listDuesPlans(): Promise<FinanceDuesPlan[]> {
    const res = await client.get<FinanceDuesPlan[]>('/finance/dues/plans')
    return res.data
}

/** The payment requests of one date of an appointment, paid into accounts the reader reads; with the group's own fee for a part of an event group where asked. */
export async function listEventFees(eventId: number, date: string, withGroup = false): Promise<FinanceDuesPlan[]> {
    const params = withGroup ? {eventId, date, withGroup} : {eventId, date}
    const res = await client.get<FinanceDuesPlan[]>('/finance/dues/plans/event', {params})
    return res.data
}

/** The fees following the sign-ups of an event group, paid into accounts the reader reads. */
export async function listGroupFees(eventGroupId: number): Promise<FinanceDuesPlan[]> {
    const res = await client.get<FinanceDuesPlan[]>('/finance/dues/plans/event', {params: {eventGroupId}})
    return res.data
}

/** How far each accepted sign-up of an event group paid the group's fees, without amounts. */
export async function listGroupSignUpPayments(eventGroupId: number): Promise<SignUpPayments> {
    const res = await client.get<SignUpPayments>(`/event-groups/${eventGroupId}/payments`)
    return res.data
}

/** Keeps a member's fees of an event group owed after their group sign-up was turned down. */
export async function keepGroupFee(eventGroupId: number, memberId: number): Promise<void> {
    await client.post('/finance/dues/plans/event/keep', {eventGroupId, memberId})
}

/** Where the budget of an appointment or of an event group is read and chosen. */
export type EventBudgetOwner = {kind: 'event' | 'group'; id: number}

function eventBudgetPath(owner: EventBudgetOwner): string {
    return owner.kind === 'event' ? `/events/${owner.id}/budget` : `/events/groups/${owner.id}/budget`
}

/** The budget an appointment or event group spends, as far as the reader sees it. */
export async function getEventBudget(owner: EventBudgetOwner): Promise<EventBudget> {
    const res = await client.get<EventBudget>(eventBudgetPath(owner))
    return res.data
}

/** The budgets of the financial year of an appointment or event group the reader may choose for it. */
export async function listEventBudgetChoices(owner: EventBudgetOwner): Promise<EventBudgetChoice[]> {
    const res = await client.get<EventBudgetChoice[]>(`${eventBudgetPath(owner)}/choices`)
    return res.data
}

/** Chooses the budget an appointment or event group spends, or removes it with null. */
export async function chooseEventBudget(owner: EventBudgetOwner, budgetId: number | null): Promise<EventBudget> {
    const res = await client.put<EventBudget>(eventBudgetPath(owner), {budgetId})
    return res.data
}

/**
 * How far each sign-up of one date of an appointment paid its fees, for whoever handles its registrations: a state
 * per member, and per sign-up of a partner station's member the state of its collective invoice, without amounts.
 */
export async function listSignUpPayments(eventId: number, date: string): Promise<SignUpPayments> {
    const res = await client.get<SignUpPayments>(`/events/${eventId}/dates/${date}/payments`)
    return res.data
}

/** The sign-ups of partner stations' members per fee of one appointment date, and where their billing stands. */
export async function listPartnerBillings(eventId: number, date: string): Promise<PartnerBilling[]> {
    const res = await client.get<PartnerBilling[]>(`/events/${eventId}/dates/${date}/partner-billings`)
    return res.data
}

/** Issues a collective invoice to a partner station over sign-ups of its members to one appointment date. */
export async function issueCollectiveInvoice(eventId: number, date: string, request: CollectiveInvoiceRequest): Promise<FinanceDocument> {
    const res = await client.post<FinanceDocument>(`/events/${eventId}/dates/${date}/collective-invoices`, request)
    return res.data
}

/** Keeps a member's fee for an appointment date owed after whoever handles its sign-ups took the member off it. */
export async function keepEventFee(eventId: number, date: string, memberId: number): Promise<void> {
    await client.post('/finance/dues/plans/event/keep', {eventId, date, memberId})
}

/** Asks a fee of everyone signed up for one date of an appointment; the dues follow the sign-ups. */
export async function createEventFee(request: FinanceEventDuesRequest): Promise<FinanceDuesPlan> {
    const res = await client.post<FinanceDuesPlan>('/finance/dues/plans/event', request)
    return res.data
}

/** One dues plan the reader reads. */
export async function getDuesPlan(id: number): Promise<FinanceDuesPlan> {
    const res = await client.get<FinanceDuesPlan>(`/finance/dues/plans/${id}`)
    return res.data
}

/** Sets up a dues plan; every member its payers take in owes dues under it. */
export async function createDuesPlan(request: FinanceDuesPlanRequest): Promise<FinanceDuesPlan> {
    const res = await client.post<FinanceDuesPlan>('/finance/dues/plans', request)
    return res.data
}

/** Changes a dues plan; dues without payments take the new amount. */
export async function updateDuesPlan(id: number, request: FinanceDuesPlanChange): Promise<FinanceDuesPlan> {
    const res = await client.put<FinanceDuesPlan>(`/finance/dues/plans/${id}`, request)
    return res.data
}

/** Removes a dues plan nothing was paid under. */
export async function deleteDuesPlan(id: number): Promise<void> {
    await client.delete(`/finance/dues/plans/${id}`)
}

/** The standing fees paid into the accounts the reader reads, each with the periods it opened, the latest first. */
export async function listDuesFees(): Promise<FinanceDuesFee[]> {
    const res = await client.get<FinanceDuesFee[]>('/finance/dues/fees')
    return res.data
}

/** One standing fee the reader reads, with its periods. */
export async function getDuesFee(id: number): Promise<FinanceDuesFee> {
    const res = await client.get<FinanceDuesFee>(`/finance/dues/fees/${id}`)
    return res.data
}

/** Sets up a standing fee that opens one period a year. */
export async function createDuesFee(request: FinanceDuesFeeRequest): Promise<FinanceDuesFee> {
    const res = await client.post<FinanceDuesFee>('/finance/dues/fees', request)
    return res.data
}

/** Changes a standing fee; the change reaches the next period it opens. */
export async function updateDuesFee(id: number, change: FinanceDuesFeeChange): Promise<FinanceDuesFee> {
    const res = await client.put<FinanceDuesFee>(`/finance/dues/fees/${id}`, change)
    return res.data
}

/** Archives a standing fee, so it opens no more periods. */
export async function archiveDuesFee(id: number): Promise<FinanceDuesFee> {
    const res = await client.post<FinanceDuesFee>(`/finance/dues/fees/${id}/archive`)
    return res.data
}

/** Takes an archived standing fee back into use. */
export async function reactivateDuesFee(id: number): Promise<FinanceDuesFee> {
    const res = await client.delete<FinanceDuesFee>(`/finance/dues/fees/${id}/archive`)
    return res.data
}

/** Removes a standing fee that never opened a period. */
export async function deleteDuesFee(id: number): Promise<void> {
    await client.delete(`/finance/dues/fees/${id}`)
}

/** The dues each member owes under a plan. */
export async function listDuesEntries(planId: number): Promise<FinanceDuesEntry[]> {
    const res = await client.get<FinanceDuesEntry[]>(`/finance/dues/plans/${planId}/entries`)
    return res.data
}

/** Adds the members an audience takes in to a plan, each who owes nothing under it yet. */
export async function addDuesMembers(planId: number, audience: RestrictionAudience): Promise<FinanceDuesEntry[]> {
    const res = await client.post<FinanceDuesEntry[]>(`/finance/dues/plans/${planId}/entries`, audience)
    return res.data
}

/** The open dues of every plan the reader reads. */
export async function listMissingDues(): Promise<FinanceDuesEntry[]> {
    const res = await client.get<FinanceDuesEntry[]>('/finance/dues/missing')
    return res.data
}

/** The dues the reader owes or owed, with where to pay them. */
export async function listOwnDues(): Promise<FinanceOwnDues[]> {
    const res = await client.get<FinanceOwnDues[]>('/finance/dues/mine')
    return res.data
}

/**
 * Sets the amount of the reader's own open dues, where their plan lets members choose.
 *
 * @param entryId     the dues
 * @param amountCents what the member means to pay, never below what the plan asks of them
 */
export async function setOwnDuesAmount(entryId: number, amountCents: number): Promise<FinanceOwnDues> {
    const res = await client.put<FinanceOwnDues>(`/finance/dues/mine/${entryId}/amount`, {amountCents})
    return res.data
}

/** Reports a member's own open dues as paid, or takes the report back; the dues stay open until the payment is booked. */
export async function reportDuesPaid(entryId: number, reported: boolean): Promise<FinanceDuesEntry> {
    const res = reported
        ? await client.post<FinanceDuesEntry>(`/finance/dues/entries/${entryId}/reported-paid`)
        : await client.delete<FinanceDuesEntry>(`/finance/dues/entries/${entryId}/reported-paid`)
    return res.data
}

/** Where the payment code for dues the reader owes is drawn, for the payment code dialog. */
export function ownDuesPaymentCodePath(entryId: number): string {
    return `/finance/dues/entries/${entryId}/payment-code`
}

/** The invoices issued to the reader and the members in their care, open first and then the newest, without dues. */
export async function listOwnInvoices(): Promise<FinanceOwnIssuedInvoice[]> {
    const res = await client.get<FinanceOwnIssuedInvoice[]>('/finance/me/invoices')
    return res.data
}

/** Where the payment code for what is still open of one of the reader's invoices is read, behind the session. */
export function ownInvoicePaymentCodePath(documentId: number): string {
    return `/finance/me/invoices/${documentId}/payment-code`
}

/** Where the PDF of one of the reader's own documents is read, for a download with the session. */
export function ownDocumentFilePath(documentId: number): string {
    return `/finance/documents/mine/${documentId}/file`
}

/** Changes what a member owes. */
export async function changeDuesAmount(entryId: number, amountCents: number): Promise<FinanceDuesEntry> {
    const res = await client.put<FinanceDuesEntry>(`/finance/dues/entries/${entryId}`, {amountCents})
    return res.data
}

/** Removes a member's dues from their plan, as long as nothing was paid on them. */
export async function removeDuesEntry(entryId: number): Promise<void> {
    await client.delete(`/finance/dues/entries/${entryId}`)
}

/** Lets open dues go. */
export async function waiveDues(entryId: number, reason: string): Promise<FinanceDuesEntry> {
    const res = await client.post<FinanceDuesEntry>(`/finance/dues/entries/${entryId}/waive`, {reason})
    return res.data
}

/** Takes back that dues were let go. */
export async function unwaiveDues(entryId: number): Promise<FinanceDuesEntry> {
    const res = await client.delete<FinanceDuesEntry>(`/finance/dues/entries/${entryId}/waive`)
    return res.data
}

/** Closes a financial year of an account, given the balance counted at its end in cents. */
export async function closeYear(accountId: number, year: number, countedCents: number): Promise<FinanceYearState> {
    const res = await client.post<FinanceYearState>(`/finance/accounts/${accountId}/years/${year}/close`, {countedCents})
    return res.data
}

/** The closed financial years of an account, latest first, for whoever sets up the finances; no amounts. */
export async function listClosedYears(accountId: number): Promise<FinanceClosedYear[]> {
    const res = await client.get<FinanceClosedYear[]>(`/finance/accounts/${accountId}/closed-years`)
    return res.data
}

/** Opens a closed financial year of an account again, for the reason given. */
export async function reopenYear(accountId: number, year: number, reason: string): Promise<void> {
    await client.post(`/finance/accounts/${accountId}/years/${year}/reopen`, {reason})
}

/** The invoices and donation receipts issued on accounts the reader reads, the newest first. */
export async function listFinanceDocuments(): Promise<FinanceDocument[]> {
    const res = await client.get<FinanceDocument[]>('/finance/documents')
    return res.data
}

/** Issues an invoice, which stays open on its account until a booking settles it. */
export async function issueFinanceInvoice(request: FinanceInvoiceIssue): Promise<FinanceDocument> {
    const res = await client.post<FinanceDocument>('/finance/documents/invoices', request)
    return res.data
}

/** Issues an invoice for dues, which paying the dues settles. */
export async function issueDuesInvoice(entryId: number, request: FinanceDuesInvoiceIssue): Promise<FinanceDocument> {
    const res = await client.post<FinanceDocument>(`/finance/dues/entries/${entryId}/invoice`, request)
    return res.data
}

/** Issues a donation receipt for one donation. */
export async function issueDonationReceipt(bookingId: number, request: FinanceReceiptIssue): Promise<FinanceDocument> {
    const res = await client.post<FinanceDocument>(`/finance/bookings/${bookingId}/receipt`, request)
    return res.data
}

/** Issues a donation receipt for every donation of one donor in a year that none confirms yet. */
export async function issueCollectiveReceipt(request: FinanceCollectiveReceiptIssue): Promise<FinanceDocument> {
    const res = await client.post<FinanceDocument>('/finance/documents/collective-receipts', request)
    return res.data
}

/** One issued invoice or donation receipt, with its recipient and when it was last mailed. */
export async function getFinanceDocument(id: number): Promise<FinanceDocument> {
    const res = await client.get<FinanceDocument>(`/finance/documents/${id}`)
    return res.data
}

/** The PDF of an issued invoice or donation receipt. */
export async function getFinanceDocumentFile(id: number): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`/finance/documents/${id}/file`, {responseType: 'blob'}))
    return res.data
}

/** When an issued document was mailed, and to whom. */
export async function listFinanceDocumentMails(id: number): Promise<FinanceDocumentMail[]> {
    const res = await client.get<FinanceDocumentMail[]>(`/finance/documents/${id}/mails`)
    return res.data
}

/** Mails an issued document with its PDF, to the address given or the recipient's known one. */
export async function sendFinanceDocument(id: number, email: string | null): Promise<FinanceDocument> {
    const res = await client.post<FinanceDocument>(`/finance/documents/${id}/send`, {email})
    return res.data
}

/** The guardians a donation receipt for a member can name as donor in the member's place. */
export async function listReceiptGuardians(memberId: number): Promise<FinanceReceiptDonor[]> {
    const res = await client.get<FinanceReceiptDonor[]>(`/finance/documents/donors/${memberId}/guardians`)
    return res.data
}

/** The holders that issue donation receipts and have an account the reader keeps the books of. */
export async function listReceiptHolders(): Promise<FinanceReceiptHolder[]> {
    const res = await client.get<FinanceReceiptHolder[]>('/finance/documents/holders')
    return res.data
}

/** What the reader and the children they look after donated, per holder and year, with the receipts issued. */
export async function getOwnDonations(): Promise<FinanceOwnDonations> {
    const res = await client.get<FinanceOwnDonations>('/finance/donations/mine')
    return res.data
}

/** Issues the collective receipt for the unconfirmed donations of one holder and year, the reader named as donor. */
export async function issueOwnReceipt(request: FinanceOwnReceiptRequest): Promise<FinanceOwnReceipt> {
    const res = await client.post<FinanceOwnReceipt>('/finance/donations/mine/receipts', request)
    return res.data
}

/** The PDF of a donation receipt addressed to the reader or a child they look after. */
export async function getOwnReceiptFile(id: number): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`/finance/donations/mine/receipts/${id}/file`, {responseType: 'blob'}))
    return res.data
}

/** The PDF of a donation receipt or of an invoice that is not cancelled, addressed to the reader or a child they look after. */
export async function getOwnDocumentFile(id: number): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`/finance/documents/mine/${id}/file`, {responseType: 'blob'}))
    return res.data
}

/** What the reader may see of one member's finances, by their reach and without the IBAN. */
export async function getMemberFinance(memberId: number): Promise<FinancePartyPanel> {
    const res = await client.get<FinancePartyPanel>(`/finance/parties/members/${memberId}`)
    return res.data
}

/** What the reader may see of one address book entry's finances, by their reach and without the IBAN. */
export async function getCounterpartyFinance(counterpartyId: number): Promise<FinancePartyPanel> {
    const res = await client.get<FinancePartyPanel>(`/finance/parties/counterparties/${counterpartyId}`)
    return res.data
}

/** The holders of the accounts and funds the reader keeps the books of, and whether each is liable to VAT. */
export async function listInvoiceHolders(): Promise<FinanceInvoiceHolder[]> {
    const res = await client.get<FinanceInvoiceHolder[]>('/finance/documents/invoice-holders')
    return res.data
}

/** The positions an invoice the reader reads charges, empty for an invoice that came in. */
export async function listInvoicePositions(invoiceId: number): Promise<FinanceInvoicePosition[]> {
    const res = await client.get<FinanceInvoicePosition[]>(`/finance/invoices/${invoiceId}/positions`)
    return res.data
}
