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
import {DuesStatus} from '@/api/generated/schema'
import type {
    FinanceExpectedPayment,
    Counterparty,
    FinanceDuesEntry,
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
    /** The funds of a split account the reader reads as a whole; none for an account that is not split. */
    funds(accountId: number): Promise<FinanceFund[]>
    yearStartMonth(): Promise<number>
    categories(): Promise<FinanceCategory[]>
    counterparties(): Promise<Counterparty[]>
    members(): Promise<MemberCompletion[]>
    /** The bank details of the members, for whoever keeps the books. */
    memberBanks(): Promise<MemberBankDetails[]>
    /** Where the payment code for an address book entry or a member is drawn. */
    paymentCodePath(payee: {counterpartyId?: number, memberId?: number}): string
    /** Where a statement under review is. */
    statementHref(statementId: number): string
    /** Closes a year; missing for an account a partner station shares, whose years that station closes. */
    closeYear?: (accountId: number, year: number, countedCents: number) => Promise<FinanceYearState>
    /** The open dues paid into an account, which statement lines can pay. */
    openDues(accountId: number): Promise<FinanceDuesEntry[]>
    /** The open payments partner stations expect on an account, which this station books; none through a share. */
    expectedPayments(accountId: number): Promise<FinanceExpectedPayment[]>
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
        ...ledgerEndpoints(OWN_LEDGER),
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
        paymentCodePath: payee => payee.counterpartyId !== undefined
            ? local.counterpartyPaymentCodePath(payee.counterpartyId)
            : local.memberPaymentCodePath(payee.memberId ?? 0),
        statementHref: statementId => `/station/finance/statements/${statementId}`,
        closeYear: (accountId, year, countedCents) => local.closeYear(accountId, year, countedCents),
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
        yearStartMonth: async () => (await partner.getFederatedSettings(stationUid, accountUid)).yearStartMonth,
        categories: async () => (await partner.getFederatedSettings(stationUid, accountUid)).categories,
        counterparties: () => partner.listFederatedCounterparties(stationUid, accountUid),
        members: () => partner.listFederatedMembers(stationUid, accountUid),
        memberBanks: () => partner.listFederatedMemberBanks(stationUid, accountUid),
        paymentCodePath: payee => partner.federatedPaymentCodePath(stationUid, accountUid, payee),
        statementHref: statementId => `${base}/statements/${statementId}`,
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
