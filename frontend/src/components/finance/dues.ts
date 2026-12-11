/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    DuesStatus,
    type FinanceDuesEntry,
    type FinanceDuesPlan,
    type FinanceDuesPlanChange,
    type FinanceDuesPlanRequest,
    type FinanceDuesRate,
    type FinanceEventDuesRequest,
} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction} from '@/components/input/restriction'
import {formatCents} from '@/components/finance/money'

/** The order dues are filtered by: the open ones first. */
export const DUES_STATUS_ORDER: readonly DuesStatus[] = [DuesStatus.OPEN, DuesStatus.PAID, DuesStatus.WAIVED]

/** What a list of dues is: a year of a membership fee, a collection asked once, or the fee of an event. */
export type DuesKind = 'MEMBERSHIP_FEE' | 'COLLECTION' | 'PARTICIPATION_FEE'

/** The kinds a list of plans of their own holds, in the order it offers them; membership fees have their own list. */
export const PLAN_KINDS: readonly DuesKind[] = ['COLLECTION', 'PARTICIPATION_FEE']

/**
 * The kind of a dues plan: a year of a membership fee where a fee opened it, the fee of an event where an event asks
 * it, and a collection otherwise.
 */
export function duesKindOf(plan: {feeId: number | null, sourceEventId: number | null}): DuesKind {
    if (plan.feeId !== null) return 'MEMBERSHIP_FEE'
    if (plan.sourceEventId !== null) return 'PARTICIPATION_FEE'
    return 'COLLECTION'
}

/** A different amount for the members of a group or the carriers of a tag, as the dues dialogs edit it; the amount is held in cents. */
export interface DuesRateDraft {
    /** Distinguishes the row from the others of its list while it is edited, so a removed row takes its field with it; never sent. */
    key: number
    groupId: number | null
    tagId: number | null
    amountCents: number | null
}

/**
 * One rate as the dues dialogs edit it: empty for a new row, or the values of a stored rate.
 *
 * @param key  what distinguishes the row from the other rows of its list
 * @param rate the group, tag and amount it starts with
 */
export function duesRateDraft(key: number, rate: Partial<FinanceDuesRate> = {}): DuesRateDraft {
    return {key, groupId: rate.groupId ?? null, tagId: rate.tagId ?? null, amountCents: rate.amountCents ?? null}
}

/**
 * A new, empty rate for a list, keyed after every row it already holds.
 *
 * @param rates the rates of the list as edited
 */
export function newDuesRateDraft(rates: readonly DuesRateDraft[]): DuesRateDraft {
    return duesRateDraft(Math.max(0, ...rates.map(rate => rate.key)) + 1)
}

/**
 * The rates of a plan or fee as the dues dialogs edit them.
 *
 * @param rates the rates as the server sends them
 */
export function duesRateDrafts(rates: readonly FinanceDuesRate[]): DuesRateDraft[] {
    return rates.map((rate, index) => duesRateDraft(index + 1, rate))
}

/**
 * The rates as the server takes them, each for its group or its tag.
 *
 * @param rates the rates as edited, each for one group or tag
 */
export function duesRates(rates: readonly DuesRateDraft[]): FinanceDuesRate[] {
    return rates.map(rate => ({groupId: rate.groupId, tagId: rate.tagId, amountCents: rate.amountCents ?? 0}))
}

/**
 * Whether a rate as edited is missing its group or tag, or an amount above zero.
 *
 * @param rate the rate
 */
export function duesRateIncomplete(rate: DuesRateDraft): boolean {
    return (rate.groupId === null && rate.tagId === null) || !positive(rate.amountCents)
}

/** A dues plan as the plan dialog edits it; the amounts are held in cents. */
export interface DuesPlanDraft {
    accountId: number | null
    categoryId: number | null
    name: string
    year: number
    amountCents: number | null
    dueOn: string
    rates: DuesRateDraft[]
    payers: RestrictionSelection
    /** Whether a member may set their own dues higher than the plan asks of them. */
    membersRaise: boolean
    /** The fund of its account the dues are paid into, or null for the account's first fund and on a partner's account. */
    fundId: number | null
    /** The account of a partner station the dues are collected on instead of an own account, or null. */
    partnerAccountId: number | null
    /** For a fee of an appointment, the day from which it is asked of its payers; empty for asked at once. */
    requestedFrom: string
}

/** Where the dues of a plan or fee as edited go: an own account and fund with a category, or a partner's account. */
export type DuesTargetDraft = Pick<DuesPlanDraft, 'accountId' | 'categoryId' | 'fundId' | 'partnerAccountId'>

/** A stored plan or fee as far as its target goes, whose account stays once it exists. */
export type DuesTargetOwner = Pick<FinanceDuesPlan, 'accountId' | 'categoryId' | 'partnerCategoryId'>

/** What keeps a plan from being saved, one problem at a time. */
export type DuesPlanProblem = 'name' | 'account' | 'category' | 'amount' | 'dueOn' | 'requestedFrom' | 'rate'

/**
 * The draft a plan dialog opens with: the plan's own values, or for a new one the year of the day and
 * the end of March of it as due date, every member as payers.
 *
 * @param plan  the plan to change, or nothing for a new one
 * @param today the station's day
 */
export function duesPlanDraft(plan: FinanceDuesPlan | null, today: string): DuesPlanDraft {
    if (plan) {
        return {
            accountId: plan.accountId,
            categoryId: plan.partnerAccountId !== null ? plan.partnerCategoryId : plan.categoryId,
            name: plan.name,
            year: plan.year,
            amountCents: plan.amountCents,
            dueOn: plan.dueOn,
            rates: duesRateDrafts(plan.rates),
            payers: emptyRestriction(),
            fundId: plan.fundId ?? null,
            membersRaise: plan.membersRaise,
            partnerAccountId: plan.partnerAccountId,
            requestedFrom: plan.requestedFrom ?? '',
        }
    }
    const year = Number(today.slice(0, 4))
    return {
        accountId: null,
        categoryId: null,
        name: '',
        year,
        amountCents: null,
        dueOn: `${year}-03-31`,
        rates: [],
        payers: emptyRestriction(),
        membersRaise: false,
        fundId: null,
        partnerAccountId: null,
        requestedFrom: '',
    }
}

/**
 * The first thing that keeps a plan from being saved, or nothing when it can be.
 *
 * @param draft the plan as edited
 */
export function duesPlanProblem(draft: DuesPlanDraft): DuesPlanProblem | null {
    if (draft.name.trim() === '') return 'name'
    if (draft.accountId === null && draft.partnerAccountId === null) return 'account'
    if (draft.categoryId === null) return 'category'
    if (!positive(draft.amountCents)) return 'amount'
    if (draft.dueOn === '') return 'dueOn'
    if (draft.requestedFrom !== '' && draft.requestedFrom > draft.dueOn) return 'requestedFrom'
    if (draft.rates.some(duesRateIncomplete)) return 'rate'
    return null
}

/**
 * A new plan of its own as the server takes it. The day from which a fee is asked belongs to the fees of
 * appointments, which are asked elsewhere, so it is left out.
 *
 * @param draft the plan as edited, without a problem
 */
export function duesPlanRequest(draft: DuesPlanDraft): FinanceDuesPlanRequest {
    const {requestedFrom: _askedOnlyForAppointments, ...change} = duesPlanChange(draft)
    return {...change, ...duesTargetOf(draft), payers: draft.payers}
}

/**
 * Where a new plan's or fee's dues are paid, as the server takes it: an own account with its fund, or a partner's
 * account.
 *
 * @param draft the plan or fee as edited
 */
export function duesTargetOf(draft: DuesTargetDraft): {accountId?: number; fundId: number | null; partnerAccountId: number | null} {
    if (draft.partnerAccountId !== null) return {fundId: null, partnerAccountId: draft.partnerAccountId}
    return {accountId: draft.accountId ?? undefined, fundId: draft.fundId, partnerAccountId: null}
}

/**
 * A changed plan as the server takes it; the account and the payers stay as they are.
 *
 * @param draft the plan as edited, without a problem
 */
export function duesPlanChange(draft: DuesPlanDraft): FinanceDuesPlanChange {
    return {
        categoryId: draft.categoryId,
        name: draft.name.trim(),
        year: draft.year,
        amountCents: draft.amountCents ?? 0,
        dueOn: draft.dueOn,
        rates: duesRates(draft.rates),
        membersRaise: draft.membersRaise,
        requestedFrom: draft.requestedFrom || null,
    }
}

/** The sign-ups a fee follows: those of one date of an appointment, or those of an event group. */
export type FeeAnchor = {eventId: number; eventDate: string} | {eventGroupId: number}

/**
 * The request asking a fee from a drafted plan, whose payers are whoever is accepted on the appointment date or in the
 * event group it follows.
 *
 * @param draft  the plan as the dialog drafted it
 * @param anchor the sign-ups it follows
 */
export function eventFeeRequest(draft: DuesPlanDraft, anchor: FeeAnchor): FinanceEventDuesRequest {
    return {...duesPlanChange(draft), ...duesTargetOf(draft), ...anchor}
}

/**
 * A drafted fee in one line, as a wizard's summary shows it: its name and amount.
 *
 * @param draft the drafted fee
 */
export function draftedFeeSummary(draft: DuesPlanDraft): string {
    return `${draft.name}: ${formatCents(draft.amountCents ?? 0)}`
}

/**
 * What is still missing of the least a member owes, which the planning counts: nothing on waived or paid dues.
 *
 * @param entry the dues
 */
export function duesMissing(entry: Pick<FinanceDuesEntry, 'status' | 'minimumCents' | 'paidCents'>): number {
    if (entry.status !== DuesStatus.OPEN) return 0
    return Math.max(0, entry.minimumCents - entry.paidCents)
}

/**
 * What is still owed on dues: nothing on waived or paid ones.
 *
 * @param entry the dues
 */
export function duesLeft(entry: Pick<FinanceDuesEntry, 'status' | 'amountCents' | 'paidCents'>): number {
    if (entry.status !== DuesStatus.OPEN) return 0
    return Math.max(0, entry.amountCents - entry.paidCents)
}

/**
 * Whether open dues are past their due date.
 *
 * @param entry the dues
 * @param today the station's day
 */
export function duesOverdue(entry: Pick<FinanceDuesEntry, 'status' | 'dueOn'>, today: string): boolean {
    return entry.status === DuesStatus.OPEN && entry.dueOn < today
}

function positive(cents: number | null): boolean {
    return cents !== null && cents > 0
}
