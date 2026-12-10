/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import * as local from '@/api/finance'
import * as partner from '@/api/financeFederation'
import {ledgerEndpoints, OWN_LEDGER, partnerLedger, type LedgerEndpoints} from '@/api/ledger'
import {listCompletions} from '@/api/stationMembers'
import {INVOICE_MAX_BYTES, PARTNER_INVOICE_MAX_BYTES} from './uploads'
import type {
    Counterparty,
    FinanceYearState,
    FinanceCategory,
    FinanceFund,
    MemberBankDetails,
    MemberCompletion,
    ReadableAccount,
} from '@/api/generated/schema'

/**
 * Where the finances an account page and an invoice page show come from: the station's own, or an account a
 * partner station shares with it. The pages are the same for both; the source carries what differs, the calls
 * and the addresses. A shared account takes no transfers, because money moves between accounts of one station,
 * and its invoices are only those on it.
 */
export interface FinanceSource extends LedgerEndpoints {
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
    /** The funds of an account the reader reads as a whole, the first one first. */
    funds(accountId: number): Promise<FinanceFund[]>
    /**
     * The funds of a shared account its bookkeepers choose from when booking; missing for the station's own finances,
     * whose funds come with the account.
     */
    bookingFunds?: () => Promise<partner.FundChoice[]>
    yearStartMonth(): Promise<number>
    categories(): Promise<FinanceCategory[]>
    counterparties(): Promise<Counterparty[]>
    members(): Promise<MemberCompletion[]>
    /** The bank details of the members, for whoever keeps the books. */
    memberBanks(): Promise<MemberBankDetails[]>
    /** Where the payment code for an address book entry or a member is drawn. */
    paymentCodePath(payee: {counterpartyId?: number, memberId?: number}): string
    /** Where the payment code of an open incoming invoice is drawn. */
    invoicePaymentCodePath(invoiceId: number): string
    /** Where a statement is, under review or done. */
    statementHref(statementId: number): string
    /** Where one line of a statement is: the statement's page, scrolled to the line. */
    statementLineHref(statementId: number, lineId: number): string
    /** Where a booking is: its account page opened at the booking's financial year, with the booking marked. */
    bookingHref(accountId: number, year: number, bookingId: number): string
    /** Where the page of a dues plan is, or null where the source has none, as for an account a partner shares. */
    duesPlanHref(planId: number): string | null
    /** Closes a year; missing for an account a partner station shares, whose years that station closes. */
    closeYear?: (accountId: number, year: number, countedCents: number) => Promise<FinanceYearState>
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
    const accountHref = (accountId: number) => `/station/finance/accounts/${accountId}`
    const statementHref = (statementId: number) => `/station/finance/statements/${statementId}`
    return {
        ...ledgerEndpoints(OWN_LEDGER),
        partner: null,
        accountHref,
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
        paymentCodePath: payee => payee.counterpartyId !== undefined
            ? local.counterpartyPaymentCodePath(payee.counterpartyId)
            : local.memberPaymentCodePath(payee.memberId ?? 0),
        invoicePaymentCodePath: invoiceId => local.invoicePaymentCodePath(invoiceId),
        statementHref,
        statementLineHref: (statementId, lineId) => `${statementHref(statementId)}#statement-line-${lineId}`,
        bookingHref: (accountId, year, bookingId) => `${accountHref(accountId)}?year=${year}&booking=${bookingId}`,
        duesPlanHref: planId => `/station/finance/dues/${planId}`,
        closeYear: (accountId, year, countedCents) => local.closeYear(accountId, year, countedCents),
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
        ...ledgerEndpoints(partnerLedger(stationUid, accountUid)),
        partner: {stationUid, accountUid},
        accountHref: () => base,
        invoiceHref: invoiceId => `${base}/invoices/${invoiceId}`,
        invoicesHref: base,
        maxInvoiceBytes: PARTNER_INVOICE_MAX_BYTES,
        transfers: false,
        accounts: async () => [await account()],
        account: () => account(),
        funds: async () => [],
        bookingFunds: () => partner.listFederatedFunds(stationUid, accountUid),
        yearStartMonth: async () => (await partner.getFederatedSettings(stationUid, accountUid)).yearStartMonth,
        categories: async () => (await partner.getFederatedSettings(stationUid, accountUid)).categories,
        counterparties: () => partner.listFederatedCounterparties(stationUid, accountUid),
        members: () => partner.listFederatedMembers(stationUid, accountUid),
        memberBanks: () => partner.listFederatedMemberBanks(stationUid, accountUid),
        paymentCodePath: payee => partner.federatedPaymentCodePath(stationUid, accountUid, payee),
        invoicePaymentCodePath: invoiceId => partner.federatedInvoicePaymentCodePath(stationUid, accountUid, invoiceId),
        statementHref: statementId => `${base}/statements/${statementId}`,
        statementLineHref: (statementId, lineId) => `${base}/statements/${statementId}#statement-line-${lineId}`,
        bookingHref: (_accountId, year, bookingId) => `${base}?year=${year}&booking=${bookingId}`,
        duesPlanHref: () => null,
    }
}
