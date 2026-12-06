/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    DuesJoinRule,
    type FinanceDuesFee,
    type FinanceDuesFeeChange,
    type FinanceDuesFeeRequest,
    type FinanceDuesPeriod,
} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction, toRestriction} from '@/components/input/restriction'
import {duesRateDrafts, duesRateIncomplete, duesRates, type DuesRateDraft} from './dues'

/** A standing fee as the fee dialog edits it; the amount is held in cents. */
export interface DuesFeeDraft {
    accountId: number | null
    categoryId: number | null
    /** The fund of its account the dues are paid into, or null for the account's first fund and on a partner's account. */
    fundId: number | null
    /** The account of a partner station the dues are collected on instead of an own account, or null. */
    partnerAccountId: number | null
    name: string
    amountCents: number | null
    requestMonth: number
    requestDay: number
    dueMonth: number
    dueDay: number
    /** The first year the fee opens a period for, or null while it follows the request date. */
    firstYear: number | null
    rates: DuesRateDraft[]
    payers: RestrictionSelection
    joinRule: DuesJoinRule
    membersRaise: boolean
}

/** What keeps a fee from being saved, one problem at a time. */
export type DuesFeeProblem = 'name' | 'account' | 'category' | 'amount' | 'dates' | 'rate'

/** The days each month has in every year, February with its 28. */
const DAYS_IN_MONTH: readonly number[] = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]

/** The longest name of a fee, leaving room for the year its periods add. */
export const FEE_NAME_LIMIT = 95

/**
 * The days a month has in every year, so the 29th of February is never offered.
 *
 * @param month the month, 1 to 12
 */
export function daysOf(month: number): number {
    return DAYS_IN_MONTH[month - 1] ?? 31
}

/**
 * The draft a fee dialog opens with: the fee's own values, or for a new one a request in the middle of January due
 * at the end of March, every member as payers, the due date cutting off later joiners.
 *
 * @param fee the fee to change, or nothing for a new one
 */
export function duesFeeDraft(fee: FinanceDuesFee | null): DuesFeeDraft {
    if (fee) {
        return {
            accountId: fee.accountId,
            categoryId: fee.partnerAccountId !== null ? fee.partnerCategoryId : fee.categoryId,
            fundId: fee.fundId,
            partnerAccountId: fee.partnerAccountId,
            name: fee.name,
            amountCents: fee.amountCents,
            requestMonth: fee.requestMonth,
            requestDay: fee.requestDay,
            dueMonth: fee.dueMonth,
            dueDay: fee.dueDay,
            firstYear: fee.firstYear,
            rates: duesRateDrafts(fee.rates),
            payers: toRestriction(fee.payers),
            joinRule: fee.joinRule,
            membersRaise: fee.membersRaise,
        }
    }
    return {
        accountId: null,
        categoryId: null,
        fundId: null,
        partnerAccountId: null,
        name: '',
        amountCents: null,
        requestMonth: 1,
        requestDay: 15,
        dueMonth: 3,
        dueDay: 31,
        firstYear: null,
        rates: [],
        payers: emptyRestriction(),
        joinRule: DuesJoinRule.DUE_DATE_CUTS_OFF,
        membersRaise: false,
    }
}

/**
 * The first year a new fee opens a period for when none is chosen: this year while its request date has not
 * passed, else the next.
 *
 * @param today        the station's day
 * @param requestMonth the month of the request date
 * @param requestDay   its day
 */
export function defaultFirstYear(today: string, requestMonth: number, requestDay: number): number {
    const year = Number(today.slice(0, 4))
    const requested = `${year}-${String(requestMonth).padStart(2, '0')}-${String(requestDay).padStart(2, '0')}`
    return today > requested ? year + 1 : year
}

/**
 * The first thing that keeps a fee from being saved, or nothing when it can be.
 *
 * @param draft the fee as edited
 */
export function duesFeeProblem(draft: DuesFeeDraft): DuesFeeProblem | null {
    if (draft.name.trim() === '' || draft.name.trim().length > FEE_NAME_LIMIT) return 'name'
    if (draft.accountId === null && draft.partnerAccountId === null) return 'account'
    if (draft.categoryId === null) return 'category'
    if (draft.amountCents === null || draft.amountCents <= 0) return 'amount'
    const due = draft.dueMonth * 100 + draft.dueDay
    const requested = draft.requestMonth * 100 + draft.requestDay
    if (draft.requestDay > daysOf(draft.requestMonth) || draft.dueDay > daysOf(draft.dueMonth) || due < requested) return 'dates'
    if (draft.rates.some(duesRateIncomplete)) return 'rate'
    return null
}

/**
 * A changed fee as the server takes it; the account stays.
 *
 * @param draft the fee as edited, without a problem
 */
export function duesFeeChange(draft: DuesFeeDraft): FinanceDuesFeeChange {
    return {
        categoryId: draft.categoryId,
        name: draft.name.trim(),
        amountCents: draft.amountCents ?? 0,
        requestMonth: draft.requestMonth,
        requestDay: draft.requestDay,
        dueMonth: draft.dueMonth,
        dueDay: draft.dueDay,
        rates: duesRates(draft.rates),
        payers: draft.payers,
        joinRule: draft.joinRule,
        membersRaise: draft.membersRaise,
        firstYear: draft.firstYear,
    }
}

/**
 * A new fee as the server takes it, paid into an own account with its fund or collected on a partner's.
 *
 * @param draft the fee as edited, without a problem
 */
export function duesFeeRequest(draft: DuesFeeDraft): FinanceDuesFeeRequest {
    const target = draft.partnerAccountId !== null
        ? {fundId: null, partnerAccountId: draft.partnerAccountId}
        : {accountId: draft.accountId ?? undefined, fundId: draft.fundId, partnerAccountId: null}
    return {...duesFeeChange(draft), ...target}
}

/**
 * The period a fee page opens on: the latest year's, or nothing while the fee opened none.
 *
 * @param fee the fee
 */
export function currentPeriod(fee: Pick<FinanceDuesFee, 'periods'>): FinanceDuesPeriod | null {
    return fee.periods[0] ?? null
}
