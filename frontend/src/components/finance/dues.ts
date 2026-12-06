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
} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction} from '@/components/input/restriction'
import {centsAsInput, parseEuro} from './money'

/** The order dues are filtered by: the open ones first. */
export const DUES_STATUS_ORDER: readonly DuesStatus[] = [DuesStatus.OPEN, DuesStatus.PAID, DuesStatus.WAIVED]

/** A lower amount for the members of a group, as the plan dialog edits it. */
export interface DuesRateDraft {
    groupId: number | null
    amount: string
}

/** A dues plan as the plan dialog edits it; the amounts are typed in euros. */
export interface DuesPlanDraft {
    accountId: number | null
    categoryId: number | null
    name: string
    year: number
    amount: string
    dueOn: string
    rates: DuesRateDraft[]
    payers: RestrictionSelection
    /** Whether a member may set their own dues higher than the plan asks of them. */
    membersRaise: boolean
    /** The fund of its account the dues are paid into, or null for the account's first fund and on a partner's account. */
    fundId: number | null
    /** The account of a partner station the dues are collected on instead of an own account, or null. */
    partnerAccountId: number | null
}

/** What keeps a plan from being saved, one problem at a time. */
export type DuesPlanProblem = 'name' | 'account' | 'category' | 'amount' | 'dueOn' | 'rate'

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
            amount: centsAsInput(plan.amountCents),
            dueOn: plan.dueOn,
            rates: plan.rates.map(rate => ({groupId: rate.groupId, amount: centsAsInput(rate.amountCents)})),
            payers: emptyRestriction(),
            fundId: plan.fundId ?? null,
            membersRaise: plan.membersRaise,
            partnerAccountId: plan.partnerAccountId,
        }
    }
    const year = Number(today.slice(0, 4))
    return {
        accountId: null,
        categoryId: null,
        name: '',
        year,
        amount: '',
        dueOn: `${year}-03-31`,
        rates: [],
        payers: emptyRestriction(),
        membersRaise: false,
        fundId: null,
        partnerAccountId: null,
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
    if (!positive(draft.amount)) return 'amount'
    if (draft.dueOn === '') return 'dueOn'
    if (draft.rates.some(rate => rate.groupId === null || !positive(rate.amount))) return 'rate'
    return null
}

/**
 * A new plan as the server takes it.
 *
 * @param draft the plan as edited, without a problem
 */
export function duesPlanRequest(draft: DuesPlanDraft): FinanceDuesPlanRequest {
    return {...duesPlanChange(draft), ...duesTargetOf(draft), payers: draft.payers}
}

/**
 * Where a new plan's dues are paid, as the server takes it: an own account with its fund, or a partner's account.
 *
 * @param draft the plan as edited
 */
export function duesTargetOf(draft: DuesPlanDraft): {accountId?: number; fundId: number | null; partnerAccountId: number | null} {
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
        amountCents: parseEuro(draft.amount) ?? 0,
        dueOn: draft.dueOn,
        rates: draft.rates.map(rate => ({groupId: rate.groupId ?? 0, tagId: null, amountCents: parseEuro(rate.amount) ?? 0})),
        membersRaise: draft.membersRaise,
    }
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

function positive(amount: string): boolean {
    const cents = parseEuro(amount)
    return cents !== null && cents > 0
}
