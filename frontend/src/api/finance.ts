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
    FinanceClosedYear,
    AccountOpening,
    AccountRequest,
    AccountSetup,
    AccountSummary,
    BookingLine,
    BookingRequest,
    BudgetRequest,
    BudgetMatchResponse,
    BudgetView,
    Counterparty,
    FinanceBooking,
    FinanceBudget,
    FinanceCategory,
    FinanceCategoryRequest,
    FinanceCollectiveReceiptIssue,
    FinanceCounterpartyRequest,
    FinanceDocument,
    FinanceDocumentKind,
    FinanceDocumentMail,
    FinanceDuesEntry,
    FinanceExpectedPayment,
    FinanceDuesPayment,
    FinanceDuesInvoiceIssue,
    FinanceDuesPaymentRequest,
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
    FinanceCsvFormat,
    FinanceCsvMapping,
    FinanceCsvPreset,
    FinanceInvoiceIssue,
    FinanceInvoiceRequest,
    FinanceOverview,
    FinanceOwnDues,
    FinanceReceiptDonor,
    FinanceReceiptHolder,
    FinanceReceiptIssue,
    FinanceReimbursement,
    FinanceReimbursementApproval,
    FinanceReimbursementPayment,
    FinanceReimbursementRequest,
    FinanceSettingsRequest,
    FinanceSettingsResponse,
    FinanceYearState,
    FinanceTemplateChoice,
    HolderRequest,
    InvoiceDirection,
    InvoicePaymentRequest,
    InvoiceView,
    MemberBankDetails,
    MemberBankRequest,
    OpeningRequest,
    ReadableAccount,
    RestrictionAudience,
    TransferRequest,
    FinanceStatement,
    FinanceStatementDecision,
    FinanceStatementView,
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
 */
export async function matchBudget(accountId: number, categoryId: number, day: string): Promise<BudgetMatchResponse> {
    const res = await client.get<BudgetMatchResponse>('/finance/budgets/match', {params: {accountId, categoryId, day}})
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

/** One account the reader reaches, with whether they keep its books or only read it. */
export async function getReadableAccount(id: number): Promise<ReadableAccount> {
    const res = await client.get<ReadableAccount>(`/finance/accounts/${id}`)
    return res.data
}

/** What an account, or one fund of it, held and took in a financial year; the current one where none is named. */
export async function getAccountSummary(id: number, year?: number | null, fundId?: number | null): Promise<AccountSummary> {
    const res = await client.get<AccountSummary>(`/finance/accounts/${id}/summary`, {params: queryParams({year, fundId})})
    return res.data
}

/** The bookings of an account, or of one fund of it, in a financial year, the earliest first. */
export async function listBookings(id: number, year?: number | null, fundId?: number | null): Promise<BookingLine[]> {
    const res = await client.get<BookingLine[]>(`/finance/accounts/${id}/bookings`, {params: queryParams({year, fundId})})
    return res.data
}

/** The funds of an account the reader reads as a whole, the first one first; none for an account that is not split. */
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

/** Splits an account into funds; its first fund takes every booking and the opening balance. */
export async function splitAccount(accountId: number): Promise<FundSetup> {
    const res = await client.post<FundSetup>(`/finance/setup/accounts/${accountId}/split`)
    return res.data
}

/** Adds a fund to a split account. */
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

/** Books money in or out of an account. */
export async function createBooking(accountId: number, request: BookingRequest): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`/finance/accounts/${accountId}/bookings`, request)
    return res.data
}

/** Changes a booking that is not part of a transfer. */
export async function updateBooking(id: number, request: BookingRequest): Promise<FinanceBooking> {
    const res = await client.put<FinanceBooking>(`/finance/bookings/${id}`, request)
    return res.data
}

/** Removes a booking, and the other half with it where it is part of a transfer. */
export async function removeBooking(id: number): Promise<void> {
    await client.delete(`/finance/bookings/${id}`)
}

/** Moves money from one account to another, booked on both. */
export async function createTransfer(request: TransferRequest): Promise<FinanceBooking[]> {
    const res = await client.post<FinanceBooking[]>('/finance/transfers', request)
    return res.data
}

/** Changes the day, the amount and the purpose of a transfer, named by either of its bookings. */
export async function updateTransfer(bookingId: number, request: TransferRequest): Promise<FinanceBooking[]> {
    const res = await client.put<FinanceBooking[]>(`/finance/transfers/${bookingId}`, request)
    return res.data
}

/** Sets the day an account's books start and the money it held then. */
export async function setOpening(accountId: number, request: OpeningRequest): Promise<AccountOpening> {
    const res = await client.put<AccountOpening>(`/finance/accounts/${accountId}/opening`, request)
    return res.data
}

/** The invoices the reader sees, the newest first. */
export async function listInvoices(): Promise<InvoiceView[]> {
    const res = await client.get<InvoiceView[]>('/finance/invoices')
    return res.data
}

/** One invoice the reader sees. */
export async function getInvoice(id: number): Promise<InvoiceView> {
    const res = await client.get<InvoiceView>(`/finance/invoices/${id}`)
    return res.data
}

/**
 * Where the file of an invoice is served: the stamped copy of a paid invoice, or with `original` the
 * file as it arrived.
 */
export function invoiceFilePath(id: number, original = false): string {
    return original ? `/finance/invoices/${id}/file?original=true` : `/finance/invoices/${id}/file`
}

/** The file of an invoice, for showing it or saving it; the stamped copy of a paid one unless the original is asked for. */
export async function getInvoiceFile(id: number, original = false): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(invoiceFilePath(id, original), {responseType: 'blob'}))
    return res.data
}

/** Puts a file into the invoice inbox, as an invoice received or one sent. */
export async function uploadInvoice(file: File, direction: InvoiceDirection, title?: string | null): Promise<InvoiceView> {
    return uploadFile<InvoiceView>('/finance/invoices', {file, direction, title: title || null})
}

/** Changes what is known about an invoice. */
export async function updateInvoice(id: number, request: FinanceInvoiceRequest): Promise<InvoiceView> {
    const res = await client.put<InvoiceView>(`/finance/invoices/${id}`, request)
    return res.data
}

/** Takes a checked invoice out of the inbox, so it waits for payment. */
export async function approveInvoice(id: number): Promise<InvoiceView> {
    const res = await client.post<InvoiceView>(`/finance/invoices/${id}/approve`)
    return res.data
}

/** Cancels an open invoice, or takes a cancelled one back. */
export async function setInvoiceCancelled(id: number, cancelled: boolean): Promise<InvoiceView> {
    const res = await client.put<InvoiceView>(`/finance/invoices/${id}/cancelled`, {cancelled})
    return res.data
}

/** Removes an invoice that is not paid, with its file. */
export async function removeInvoice(id: number): Promise<void> {
    await client.delete(`/finance/invoices/${id}`)
}

/** Pays an open invoice: books it on its account and keeps a stamped copy of a PDF. */
export async function payInvoice(id: number, request: InvoicePaymentRequest): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`/finance/invoices/${id}/payment`, request)
    return res.data
}

/** Undoes the payment of an invoice: its booking and stamped copy go, and it is open again. */
export async function undoInvoicePayment(id: number): Promise<void> {
    await client.delete(`/finance/invoices/${id}/payment`)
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

/** The reimbursements whose receipts the reader reads, for approving and paying them out. */
export async function listReimbursements(): Promise<FinanceReimbursement[]> {
    const res = await client.get<FinanceReimbursement[]>('/finance/reimbursements')
    return res.data
}

/** What a member files: what the money was laid out for, the amount, the receipt, and the account they think it is paid from. */
export interface ReimbursementUpload {
    file: File
    description: string
    amountCents: number
    accountId: number | null
}

/** Asks for money laid out back, with the receipt. */
export async function submitReimbursement(upload: ReimbursementUpload): Promise<FinanceReimbursement> {
    return uploadFile<FinanceReimbursement>('/finance/reimbursements', {
        file: upload.file,
        description: upload.description,
        amountCents: String(upload.amountCents),
        accountId: upload.accountId === null ? null : String(upload.accountId),
    })
}

/** Changes a submitted reimbursement the reader asked for. */
export async function updateReimbursement(id: number, request: FinanceReimbursementRequest): Promise<FinanceReimbursement> {
    const res = await client.put<FinanceReimbursement>(`/finance/reimbursements/${id}`, request)
    return res.data
}

/** Takes back a submitted reimbursement the reader asked for; its receipt goes with it. */
export async function withdrawReimbursement(id: number): Promise<void> {
    await client.post(`/finance/reimbursements/${id}/withdraw`)
}

/** Approves a submitted reimbursement on an account and under a category. */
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

/** The payment requests of one date of an appointment, paid into accounts the reader reads. */
export async function listEventFees(eventId: number, date: string): Promise<FinanceDuesPlan[]> {
    const res = await client.get<FinanceDuesPlan[]>('/finance/dues/plans/event', {params: {eventId, date}})
    return res.data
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

/** The payments partner stations expect on an account, open ones first. */
export async function listExpectedPayments(accountId: number): Promise<FinanceExpectedPayment[]> {
    const res = await client.get<FinanceExpectedPayment[]>(`/finance/accounts/${accountId}/expected`)
    return res.data
}

/** Takes back a booking that paid what a partner station expects; the partner is told. */
export async function undoExpectedPayment(accountId: number, expectedId: number, bookingId: number): Promise<void> {
    await client.delete(`/finance/accounts/${accountId}/expected/${expectedId}/payments/${bookingId}`)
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

/** Where the payment code for dues the reader owes is drawn, for the payment code dialog. */
export function ownDuesPaymentCodePath(entryId: number): string {
    return `/finance/dues/entries/${entryId}/payment-code`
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

/** The bookings that paid a member's dues. */
export async function listDuesPayments(entryId: number): Promise<FinanceDuesPayment[]> {
    const res = await client.get<FinanceDuesPayment[]>(`/finance/dues/entries/${entryId}/payments`)
    return res.data
}

/** Books a payment on open dues; payments add up. */
export async function payDues(entryId: number, request: FinanceDuesPaymentRequest): Promise<FinanceBooking> {
    const res = await client.post<FinanceBooking>(`/finance/dues/entries/${entryId}/payments`, request)
    return res.data
}

/** Undoes a payment of dues by removing its booking. */
export async function undoDuesPayment(entryId: number, bookingId: number): Promise<void> {
    await client.delete(`/finance/dues/entries/${entryId}/payments/${bookingId}`)
}

/** Where a financial year of an account stands with its close. */
export async function getYearState(accountId: number, year: number): Promise<FinanceYearState> {
    const res = await client.get<FinanceYearState>(`/finance/accounts/${accountId}/years/${year}`)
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

/** The year report of an account: the PDF, or the ZIP holding it with the bookings and the paid invoices. */
export async function getYearReport(accountId: number, year: number, kind: 'report' | 'archive', fundId?: number | null): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(`/finance/accounts/${accountId}/years/${year}/${kind}`,
        {responseType: 'blob', params: queryParams({fundId})}))
    return res.data
}

/** The statements of an account still waiting for review, the newest first. */
export async function listOpenStatements(accountId: number): Promise<FinanceStatement[]> {
    const res = await client.get<FinanceStatement[]>(`/finance/accounts/${accountId}/statements`)
    return res.data
}

/** How the CSV statements of an account are read, as last chosen for it. */
export async function getStatementFormat(accountId: number): Promise<FinanceCsvFormat> {
    const res = await client.get<FinanceCsvFormat>(`/finance/accounts/${accountId}/statement-format`)
    return res.data
}

/**
 * Reads a statement file for an account. A CSV file is read by the bank layout or the columns given, otherwise by
 * what the account keeps or the first bank layout that fits.
 */
export async function uploadStatement(
    accountId: number,
    file: File,
    layout: {preset?: FinanceCsvPreset | null, mapping?: FinanceCsvMapping | null, detect?: boolean} = {},
): Promise<FinanceStatementView> {
    return uploadFile<FinanceStatementView>(`/finance/accounts/${accountId}/statements`, {
        file,
        preset: layout.preset ?? null,
        mapping: layout.mapping ? JSON.stringify(layout.mapping) : null,
        detect: layout.detect ? 'true' : null,
    })
}

/** A statement with its lines, each open one with what it most likely is. */
export async function getStatement(id: number): Promise<FinanceStatementView> {
    const res = await client.get<FinanceStatementView>(`/finance/statements/${id}`)
    return res.data
}

/** Books, matches, pays with or leaves out lines of a statement, all of them together. */
export async function confirmStatement(id: number, decisions: FinanceStatementDecision[]): Promise<FinanceStatementView> {
    const res = await client.post<FinanceStatementView>(`/finance/statements/${id}/confirm`, {decisions})
    return res.data
}

/** Throws away a statement none of whose lines is confirmed. */
export async function removeStatement(id: number): Promise<void> {
    await client.delete(`/finance/statements/${id}`)
}

/** The invoices and donation receipts issued on accounts the reader reads, the newest first. */
export async function listFinanceDocuments(): Promise<FinanceDocument[]> {
    const res = await client.get<FinanceDocument[]>('/finance/documents')
    return res.data
}

/** The station's templates in use that draw a kind of finance document. */
export async function listFinanceTemplates(kind: FinanceDocumentKind): Promise<FinanceTemplateChoice[]> {
    const res = await client.get<FinanceTemplateChoice[]>('/finance/documents/templates', {params: {kind}})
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
