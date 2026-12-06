/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import * as local from '@/api/finance'
import * as partner from '@/api/financeFederation'
import {listCompletions} from '@/api/stationMembers'
import {INVOICE_MAX_BYTES, PARTNER_INVOICE_MAX_BYTES} from './uploads'
import {DuesStatus} from '@/api/generated/schema'
import type {
    AccountOpening,
    FinanceExpectedPayment,
    AccountSummary,
    BookingLine,
    BookingRequest,
    Counterparty,
    FinanceBooking,
    FinanceCsvFormat,
    FinanceCsvMapping,
    FinanceCsvPreset,
    FinanceDuesEntry,
    FinanceStatement,
    FinanceStatementDecision,
    FinanceStatementView,
    FinanceYearState,
    FinanceCategory,
    FinanceFund,
    FinanceInvoiceRequest,
    InvoiceDirection,
    InvoicePaymentRequest,
    InvoiceView,
    MemberBankDetails,
    MemberCompletion,
    OpeningRequest,
    ReadableAccount,
} from '@/api/generated/schema'

/**
 * Where the finances an account page and an invoice page show come from: the station's own, or an account a
 * partner station shares with it. The pages are the same for both; the source carries what differs, the calls
 * and the addresses. A shared account takes no transfers, because money moves between accounts of one station,
 * and its invoices are only those on it.
 */
export interface FinanceSource {
    /** The partner station keeping the account, or null for the station's own finances. */
    partner: {stationUid: string, accountUid: string} | null
    /** Where the account page is, for an account of the source. */
    accountHref(accountId: number): string
    /** Where an invoice page is. */
    invoiceHref(invoiceId: number): string
    /** Where the list of invoices is, which an invoice page leads back to. */
    invoicesHref: string
    /** The largest invoice file taken here. */
    maxInvoiceBytes: number
    /** Whether money can be moved to another account from here. */
    transfers: boolean
    /** The accounts the reader reaches through the source: the account itself for a shared one. */
    accounts(): Promise<ReadableAccount[]>
    /** The account, or for whoever reads one fund of it only, the account narrowed to that fund. */
    account(accountId: number, fundId?: number | null): Promise<ReadableAccount>
    /** The funds of a split account the reader reads as a whole; none for an account that is not split. */
    funds(accountId: number): Promise<FinanceFund[]>
    yearStartMonth(): Promise<number>
    categories(): Promise<FinanceCategory[]>
    counterparties(): Promise<Counterparty[]>
    members(): Promise<MemberCompletion[]>
    /** The bank details of the members, for whoever keeps the books. */
    memberBanks(): Promise<MemberBankDetails[]>
    summary(accountId: number, year?: number | null, fundId?: number | null): Promise<AccountSummary>
    bookings(accountId: number, year?: number | null, fundId?: number | null): Promise<BookingLine[]>
    createBooking(accountId: number, request: BookingRequest): Promise<FinanceBooking>
    updateBooking(bookingId: number, request: BookingRequest): Promise<FinanceBooking>
    removeBooking(bookingId: number): Promise<void>
    setOpening(accountId: number, request: OpeningRequest): Promise<AccountOpening>
    invoices(): Promise<InvoiceView[]>
    invoice(invoiceId: number): Promise<InvoiceView>
    invoiceFile(invoiceId: number, original?: boolean): Promise<Blob>
    /** Where the file of an invoice is served, for showing it inline. */
    invoiceFilePath(invoiceId: number, original?: boolean): string
    uploadInvoice(file: File, direction: InvoiceDirection): Promise<InvoiceView>
    updateInvoice(invoiceId: number, request: FinanceInvoiceRequest): Promise<InvoiceView>
    approveInvoice(invoiceId: number): Promise<InvoiceView>
    setInvoiceCancelled(invoiceId: number, cancelled: boolean): Promise<InvoiceView>
    removeInvoice(invoiceId: number): Promise<void>
    payInvoice(invoiceId: number, request: InvoicePaymentRequest): Promise<FinanceBooking>
    /** Takes a payment of dues back, which opens the statement line that paid them again. */
    undoDuesPayment(entryId: number, bookingId: number): Promise<void>
    undoInvoicePayment(invoiceId: number): Promise<void>
    /** Where the payment code for an address book entry or a member is drawn. */
    paymentCodePath(payee: {counterpartyId?: number, memberId?: number}): string
    /** Where a statement under review is. */
    statementHref(statementId: number): string
    yearState(accountId: number, year: number): Promise<FinanceYearState>
    /** Closes a year; missing for an account a partner station shares, whose years that station closes. */
    closeYear?: (accountId: number, year: number, countedCents: number) => Promise<FinanceYearState>
    /** The year report of an account, or of one fund of it. */
    yearReport(accountId: number, year: number, kind: 'report' | 'archive', fundId?: number | null): Promise<Blob>
    openStatements(accountId: number): Promise<FinanceStatement[]>
    statementFormat(accountId: number): Promise<FinanceCsvFormat>
    uploadStatement(accountId: number, file: File, layout: StatementLayout): Promise<FinanceStatementView>
    statement(statementId: number): Promise<FinanceStatementView>
    confirmStatement(statementId: number, decisions: FinanceStatementDecision[]): Promise<FinanceStatementView>
    removeStatement(statementId: number): Promise<void>
    /** The open dues paid into an account, which statement lines can pay. */
    openDues(accountId: number): Promise<FinanceDuesEntry[]>
    /** The open payments partner stations expect on an account, which this station books; none through a share. */
    expectedPayments(accountId: number): Promise<FinanceExpectedPayment[]>
}

/** How a statement file is read: a bank layout, the columns named, or the layout found afresh. */
export interface StatementLayout {
    preset?: FinanceCsvPreset | null
    mapping?: FinanceCsvMapping | null
    detect?: boolean
}

/**
 * An account for a reader who reads it whole, or narrowed to one fund: through the whole account when the reader reads
 * it, else through the funds the reader reaches without it.
 */
async function fundOnlyAccount(accountId: number, fundId: number): Promise<ReadableAccount> {
    const mine = await local.listMyFunds()
    const own = mine.find(entry => entry.account.id === accountId && entry.fund.id === fundId)
    if (own) return {account: own.account, access: own.access, fundId}
    const whole = await local.getReadableAccount(accountId)
    return {...whole, fundId}
}

/** The station's own finances. */
export function localFinanceSource(): FinanceSource {
    return {
        partner: null,
        accountHref: accountId => `/station/finance/accounts/${accountId}`,
        invoiceHref: invoiceId => `/station/finance/invoices/${invoiceId}`,
        invoicesHref: '/station/finance/invoices',
        maxInvoiceBytes: INVOICE_MAX_BYTES,
        transfers: true,
        accounts: () => local.listReadableAccounts(),
        account: (accountId, fundId) => fundId ? fundOnlyAccount(accountId, fundId) : local.getReadableAccount(accountId),
        funds: accountId => local.listFunds(accountId),
        yearStartMonth: async () => (await local.getFinanceSettings()).yearStartMonth,
        categories: () => local.listCategories(),
        counterparties: () => local.listCounterparties(),
        members: () => listCompletions(),
        memberBanks: () => local.listMemberBanks(),
        summary: (accountId, year, fundId) => local.getAccountSummary(accountId, year, fundId),
        bookings: (accountId, year, fundId) => local.listBookings(accountId, year, fundId),
        createBooking: (accountId, request) => local.createBooking(accountId, request),
        updateBooking: (bookingId, request) => local.updateBooking(bookingId, request),
        removeBooking: bookingId => local.removeBooking(bookingId),
        setOpening: (accountId, request) => local.setOpening(accountId, request),
        invoices: () => local.listInvoices(),
        invoice: invoiceId => local.getInvoice(invoiceId),
        invoiceFile: (invoiceId, original) => local.getInvoiceFile(invoiceId, original),
        invoiceFilePath: (invoiceId, original) => local.invoiceFilePath(invoiceId, original),
        uploadInvoice: (file, direction) => local.uploadInvoice(file, direction),
        updateInvoice: (invoiceId, request) => local.updateInvoice(invoiceId, request),
        approveInvoice: invoiceId => local.approveInvoice(invoiceId),
        setInvoiceCancelled: (invoiceId, cancelled) => local.setInvoiceCancelled(invoiceId, cancelled),
        removeInvoice: invoiceId => local.removeInvoice(invoiceId),
        payInvoice: (invoiceId, request) => local.payInvoice(invoiceId, request),
        undoDuesPayment: (entryId, bookingId) => local.undoDuesPayment(entryId, bookingId),
        undoInvoicePayment: invoiceId => local.undoInvoicePayment(invoiceId),
        paymentCodePath: payee => payee.counterpartyId !== undefined
            ? local.counterpartyPaymentCodePath(payee.counterpartyId)
            : local.memberPaymentCodePath(payee.memberId ?? 0),
        statementHref: statementId => `/station/finance/statements/${statementId}`,
        yearState: (accountId, year) => local.getYearState(accountId, year),
        closeYear: (accountId, year, countedCents) => local.closeYear(accountId, year, countedCents),
        yearReport: (accountId, year, kind, fundId) => local.getYearReport(accountId, year, kind, fundId),
        openStatements: accountId => local.listOpenStatements(accountId),
        statementFormat: accountId => local.getStatementFormat(accountId),
        uploadStatement: (accountId, file, layout) => local.uploadStatement(accountId, file, layout),
        statement: statementId => local.getStatement(statementId),
        confirmStatement: (statementId, decisions) => local.confirmStatement(statementId, decisions),
        removeStatement: statementId => local.removeStatement(statementId),
        openDues: async accountId => (await local.listMissingDues()).filter(entry => entry.accountId === accountId),
        expectedPayments: async accountId => (await local.listExpectedPayments(accountId)).filter(payment => payment.open && payment.paidCents < payment.amountCents),
    }
}

/**
 * An account a partner station shares with this station, addressed by the partner station and the account's
 * public identity. Its readable account carries the id the partner's bookings and invoices name.
 *
 * @param stationUid the partner station keeping the account
 * @param accountUid the account
 */
export function partnerFinanceSource(stationUid: string, accountUid: string): FinanceSource {
    const base = `/station/finance/partners/${stationUid}/accounts/${accountUid}`
    const account = async () => (await partner.getFederatedAccount(stationUid, accountUid)).readable
    return {
        partner: {stationUid, accountUid},
        accountHref: () => base,
        invoiceHref: invoiceId => `${base}/invoices/${invoiceId}`,
        invoicesHref: base,
        maxInvoiceBytes: PARTNER_INVOICE_MAX_BYTES,
        transfers: false,
        accounts: async () => [await account()],
        account: () => account(),
        funds: async () => [],
        yearStartMonth: async () => (await partner.getFederatedSettings(stationUid, accountUid)).yearStartMonth,
        categories: async () => (await partner.getFederatedSettings(stationUid, accountUid)).categories,
        counterparties: () => partner.listFederatedCounterparties(stationUid, accountUid),
        members: () => partner.listFederatedMembers(stationUid, accountUid),
        memberBanks: () => partner.listFederatedMemberBanks(stationUid, accountUid),
        summary: (_accountId, year) => partner.getFederatedSummary(stationUid, accountUid, year),
        bookings: (_accountId, year) => partner.listFederatedBookings(stationUid, accountUid, year),
        createBooking: (_accountId, request) => partner.createFederatedBooking(stationUid, accountUid, request),
        updateBooking: (bookingId, request) => partner.updateFederatedBooking(stationUid, accountUid, bookingId, request),
        removeBooking: bookingId => partner.removeFederatedBooking(stationUid, accountUid, bookingId),
        setOpening: (_accountId, request) => partner.setFederatedOpening(stationUid, accountUid, request),
        invoices: () => partner.listFederatedInvoices(stationUid, accountUid),
        invoice: invoiceId => partner.getFederatedInvoice(stationUid, accountUid, invoiceId),
        invoiceFile: (invoiceId, original) => partner.getFederatedInvoiceFile(stationUid, accountUid, invoiceId, original),
        invoiceFilePath: (invoiceId, original) => `${partner.federatedAccountPath(stationUid, accountUid)}/invoices/${invoiceId}/file${original ? '?original=true' : ''}`,
        uploadInvoice: (file, direction) => partner.uploadFederatedInvoice(stationUid, accountUid, file, direction),
        updateInvoice: (invoiceId, request) => partner.updateFederatedInvoice(stationUid, accountUid, invoiceId, request),
        approveInvoice: invoiceId => partner.approveFederatedInvoice(stationUid, accountUid, invoiceId),
        setInvoiceCancelled: (invoiceId, cancelled) => partner.setFederatedInvoiceCancelled(stationUid, accountUid, invoiceId, cancelled),
        removeInvoice: invoiceId => partner.removeFederatedInvoice(stationUid, accountUid, invoiceId),
        payInvoice: (invoiceId, request) => partner.payFederatedInvoice(stationUid, accountUid, invoiceId, request),
        undoDuesPayment: (entryId, bookingId) => partner.undoFederatedDuesPayment(stationUid, accountUid, entryId, bookingId),
        undoInvoicePayment: invoiceId => partner.undoFederatedInvoicePayment(stationUid, accountUid, invoiceId),
        paymentCodePath: payee => partner.federatedPaymentCodePath(stationUid, accountUid, payee),
        statementHref: statementId => `${base}/statements/${statementId}`,
        yearState: (_accountId, year) => partner.getFederatedYearState(stationUid, accountUid, year),
        yearReport: (_accountId, year, kind) => partner.getFederatedYearReport(stationUid, accountUid, year, kind),
        openStatements: () => partner.listFederatedStatements(stationUid, accountUid),
        statementFormat: () => partner.getFederatedStatementFormat(stationUid, accountUid),
        uploadStatement: (_accountId, file, layout) => partner.uploadFederatedStatement(stationUid, accountUid, file, layout),
        statement: statementId => partner.getFederatedStatement(stationUid, accountUid, statementId),
        confirmStatement: (statementId, decisions) => partner.confirmFederatedStatement(stationUid, accountUid, statementId, decisions),
        removeStatement: statementId => partner.removeFederatedStatement(stationUid, accountUid, statementId),
        openDues: () => openPartnerDues(stationUid, accountUid),
        expectedPayments: async () => [],
    }
}

/** The open dues of every plan paid into a shared account, asked plan by plan. */
async function openPartnerDues(stationUid: string, accountUid: string): Promise<FinanceDuesEntry[]> {
    const plans = await partner.listFederatedDuesPlans(stationUid, accountUid)
    const entries = await Promise.all(plans.map(plan => partner.listFederatedDuesEntries(stationUid, accountUid, plan.id)))
    return entries.flat().filter(entry => entry.status === DuesStatus.OPEN)
}
