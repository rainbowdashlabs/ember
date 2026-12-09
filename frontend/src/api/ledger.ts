/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {queryParams} from './crud'
import {withReadableRefusal} from './finance'
import {federatedAccountPath} from './financeFederation'
import {uploadFile} from './upload'
import type {
    AccountOpening,
    AccountSummary,
    BookingDraft,
    BookingLine,
    ClaimPaymentRequest,
    ClaimView,
    FinanceBooking,
    FinanceCsvFormat,
    FinanceCsvMapping,
    FinanceCsvPreset,
    FinanceDuesPayment,
    FinanceDuesPaymentRequest,
    FinanceStatement,
    FinanceStatementDecision,
    FinanceStatementView,
    FinanceYearState,
    InvoiceDirection,
    InvoiceDraft,
    InvoiceView,
    OpeningRequest,
} from './generated/schema'

/**
 * Where the books of a station are addressed: below one account for what belongs to it, and below the books for
 * invoices, bookings, statements and dues named by their own id. For the station's own finances these are
 * `/finance/accounts/{id}` and `/finance`; for an account a partner station shares, both are the shared account's
 * address, under which every call of the same name is forwarded to the station keeping it.
 */
export interface LedgerBases {
    /** The address below which the calls naming a record by its own id are. */
    ledger: string
    /** The address of an account, below which the calls on that account are. */
    account(accountId: number): string
}

/** How a statement file is read: a bank layout, the columns named, or the layout found afresh. */
export interface StatementLayout {
    preset?: FinanceCsvPreset | null
    mapping?: FinanceCsvMapping | null
    detect?: boolean
}

async function read<T>(path: string, params?: Record<string, string | number | boolean | null | undefined>): Promise<T> {
    const res = await client.get<T>(path, params ? {params: queryParams(params)} : undefined)
    return res.data
}

async function readFile(path: string, params: Record<string, string | number | boolean | null | undefined> = {}): Promise<Blob> {
    const res = await withReadableRefusal(client.get<Blob>(path, {params: queryParams(params), responseType: 'blob'}))
    return res.data
}

/** The calls on the bookings of an account: what it moved, single bookings and where its books start. */
function bookingCalls({ledger, account}: LedgerBases) {
    return {
        /** What an account, or one fund of it, held and moved in a financial year. */
        summary: (accountId: number, year?: number | null, fundId?: number | null) =>
            read<AccountSummary>(`${account(accountId)}/summary`, {year, fundId}),
        /** The bookings of an account, or of one fund of it, in a financial year, the earliest first. */
        bookings: (accountId: number, year?: number | null, fundId?: number | null) =>
            read<BookingLine[]>(`${account(accountId)}/bookings`, {year, fundId}),
        /** Books money in or out of an account. */
        createBooking: async (accountId: number, request: BookingDraft) =>
            (await client.post<FinanceBooking>(`${account(accountId)}/bookings`, request)).data,
        /** Changes a booking that is not part of a transfer. */
        updateBooking: async (bookingId: number, request: BookingDraft) =>
            (await client.put<FinanceBooking>(`${ledger}/bookings/${bookingId}`, request)).data,
        /** Removes a booking, and the other half with it where it is part of a transfer. */
        removeBooking: async (bookingId: number) => {
            await client.delete(`${ledger}/bookings/${bookingId}`)
        },
        /** Sets the day an account's books start and the money it held then. */
        setOpening: async (accountId: number, request: OpeningRequest) =>
            (await client.put<AccountOpening>(`${account(accountId)}/opening`, request)).data,
    }
}

/** The calls on invoices: reading, changing, approving and paying them, and their files. */
function invoiceCalls({ledger}: LedgerBases) {
    const invoiceFilePath = (invoiceId: number, original = false) =>
        `${ledger}/invoices/${invoiceId}/file${original ? '?original=true' : ''}`
    return {
        /** The invoices the reader sees, the newest first. */
        invoices: () => read<InvoiceView[]>(`${ledger}/invoices`),
        /** One invoice the reader sees. */
        invoice: (invoiceId: number) => read<InvoiceView>(`${ledger}/invoices/${invoiceId}`),
        /** Where the file of an invoice is served: the stamped copy of a paid one, or the file as it arrived. */
        invoiceFilePath,
        /** The file of an invoice, the stamped copy of a paid one unless the original is asked for. */
        invoiceFile: (invoiceId: number, original = false) => readFile(invoiceFilePath(invoiceId, original)),
        /** Puts a file in as an invoice received or one sent. */
        uploadInvoice: (file: File, direction: InvoiceDirection, title?: string | null) =>
            uploadFile<InvoiceView>(`${ledger}/invoices`, {file, direction, title: title || null}),
        /** Changes what is known about an invoice. */
        updateInvoice: async (invoiceId: number, request: InvoiceDraft) =>
            (await client.put<InvoiceView>(`${ledger}/invoices/${invoiceId}`, request)).data,
        /** Takes a checked invoice out of the inbox, so it waits for payment. */
        approveInvoice: async (invoiceId: number) =>
            (await client.post<InvoiceView>(`${ledger}/invoices/${invoiceId}/approve`)).data,
        /** Cancels an open invoice, or takes a cancelled one back. */
        setInvoiceCancelled: async (invoiceId: number, cancelled: boolean) =>
            (await client.put<InvoiceView>(`${ledger}/invoices/${invoiceId}/cancelled`, {cancelled})).data,
        /** Removes an invoice that is not paid, with its file. */
        removeInvoice: async (invoiceId: number) => {
            await client.delete(`${ledger}/invoices/${invoiceId}`)
        },
    }
}

/** The calls on payments of dues, the financial years of an account and its bank statements. */
function duesYearAndStatementCalls({ledger, account}: LedgerBases) {
    return {
        /** The bookings that paid a member's dues. */
        duesPayments: (entryId: number) => read<FinanceDuesPayment[]>(`${ledger}/dues/entries/${entryId}/payments`),
        /** Books a payment on open dues; payments add up. */
        payDues: async (entryId: number, request: FinanceDuesPaymentRequest) =>
            (await client.post<FinanceBooking>(`${ledger}/dues/entries/${entryId}/payments`, request)).data,
        /** Takes a payment of dues back, which opens the statement line that paid them again. */
        undoDuesPayment: async (entryId: number, bookingId: number) => {
            await client.delete(`${ledger}/dues/entries/${entryId}/payments/${bookingId}`)
        },
        /** The open items of an account the reader may pay, invoices, dues and partner stations' dues, with their payments. */
        claims: (accountId: number, fundId?: number | null) => read<ClaimView[]>(`${account(accountId)}/claims`, {fundId}),
        /** Pays on an open item through its owner, in part or what is still owed. */
        payClaim: async (accountId: number, claimId: number, request: ClaimPaymentRequest) =>
            (await client.post<FinanceBooking>(`${account(accountId)}/claims/${claimId}/payments`, request)).data,
        /** Takes one payment of an item back through its owner. */
        undoClaimPayment: async (accountId: number, claimId: number, bookingId: number) => {
            await client.delete(`${account(accountId)}/claims/${claimId}/payments/${bookingId}`)
        },
        /** Where a financial year of an account stands with its close. */
        yearState: (accountId: number, year: number) => read<FinanceYearState>(`${account(accountId)}/years/${year}`),
        /** The year report of an account, or of one fund of it: the PDF, or the ZIP with everything behind it. */
        yearReport: (accountId: number, year: number, kind: 'report' | 'archive', fundId?: number | null) =>
            readFile(`${account(accountId)}/years/${year}/${kind}`, {fundId}),
        /** The statements of an account still waiting for review, the newest first. */
        openStatements: (accountId: number) => read<FinanceStatement[]>(`${account(accountId)}/statements`),
        /** A page of the statements of an account whose lines are all confirmed, the latest done first. */
        doneStatements: (accountId: number, limit: number, offset: number) =>
            read<FinanceStatement[]>(`${account(accountId)}/statements`, {done: true, limit, offset}),
        /** How the CSV statements of an account are read, as last chosen for it. */
        statementFormat: (accountId: number) => read<FinanceCsvFormat>(`${account(accountId)}/statement-format`),
        /** Reads a statement file for an account, by the layout given or the one the account keeps. */
        uploadStatement: (accountId: number, file: File, layout: StatementLayout = {}) =>
            uploadFile<FinanceStatementView>(`${account(accountId)}/statements`, {
                file,
                preset: layout.preset ?? null,
                mapping: layout.mapping ? JSON.stringify(layout.mapping) : null,
                detect: layout.detect ? 'true' : null,
            }),
        /** A statement with its lines, each open one with what it most likely is. */
        statement: (statementId: number) => read<FinanceStatementView>(`${ledger}/statements/${statementId}`),
        /** Books, matches, pays with or leaves out lines of a statement, all of them together. */
        confirmStatement: async (statementId: number, decisions: FinanceStatementDecision[]) =>
            (await client.post<FinanceStatementView>(`${ledger}/statements/${statementId}/confirm`, {decisions})).data,
        /**
         * Undoes what a confirmed line became, so it waits for review again: a payment is taken back, a booking made
         * from it removed, a match to a booking let go and a line left out taken back.
         */
        unmatchStatementLine: async (statementId: number, lineId: number) =>
            (await client.post<FinanceStatementView>(`${ledger}/statements/${statementId}/lines/${lineId}/unmatch`)).data,
        /** Throws away a statement none of whose lines is confirmed. */
        removeStatement: async (statementId: number) => {
            await client.delete(`${ledger}/statements/${statementId}`)
        },
    }
}

/**
 * The calls on the books an account page, an invoice page and a statement page make, addressed below the bases
 * given. The station's own finances and a partner's shared account offer the same calls under the same names.
 *
 * @param bases where the calls are addressed
 */
export function ledgerEndpoints(bases: LedgerBases) {
    return {...bookingCalls(bases), ...invoiceCalls(bases), ...duesYearAndStatementCalls(bases)}
}

/** The calls on the books of one station or one shared account. */
export type LedgerEndpoints = ReturnType<typeof ledgerEndpoints>

/** The station's own books. */
export const OWN_LEDGER: LedgerBases = {ledger: '/finance', account: accountId => `/finance/accounts/${accountId}`}

/** The calls on the station's own books, for a page that reads no shared account. */
export const ownLedger = ledgerEndpoints(OWN_LEDGER)

/**
 * The books of an account a partner station shares, all addressed below the shared account.
 *
 * @param stationUid the partner station keeping the account
 * @param accountUid the account
 */
export function partnerLedger(stationUid: string, accountUid: string): LedgerBases {
    const path = federatedAccountPath(stationUid, accountUid)
    return {ledger: path, account: () => path}
}
