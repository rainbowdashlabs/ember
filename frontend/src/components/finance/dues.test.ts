/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {DuesStatus} from '@/api/generated/schema'
import {createFinanceDuesPlan} from '@/test/mocks/factories'
import {duesLeft, duesMissing, duesOverdue, duesPlanChange, duesPlanDraft, duesPlanProblem, duesPlanRequest, duesRateDraft} from './dues'

/** Dues plans as the dialog edits them, and how far dues are paid. */
describe('dues', () => {
    it('opens a new plan on the year of the day, due at the end of March', () => {
        const draft = duesPlanDraft(null, '2027-01-15')

        expect(draft.year).toBe(2027)
        expect(draft.dueOn).toBe('2027-03-31')
        expect(duesPlanProblem(draft)).toBe('name')
    })

    it('sends the amounts with the rates and the payers', () => {
        const draft = {
            ...duesPlanDraft(null, '2027-01-15'),
            name: ' Beitrag 2027 ',
            accountId: 3,
            categoryId: 8,
            amountCents: 6000,
            rates: [duesRateDraft(1, {groupId: 4, tagId: null, amountCents: 2450}), duesRateDraft(2, {groupId: null, tagId: 7, amountCents: 1200})],
        }

        expect(duesPlanProblem(draft)).toBeNull()
        expect(duesPlanRequest(draft)).toMatchObject({
            accountId: 3,
            categoryId: 8,
            name: 'Beitrag 2027',
            amountCents: 6000,
            rates: [{groupId: 4, tagId: null, amountCents: 2450}, {groupId: null, tagId: 7, amountCents: 1200}],
            payers: {memberIds: []},
        })
        expect(duesPlanRequest(draft)).not.toHaveProperty('requestedFrom')
        expect(duesPlanRequest(draft).rates).toEqual([{groupId: 4, tagId: null, amountCents: 2450}, {groupId: null, tagId: 7, amountCents: 1200}])
    })

    it('keeps whether members set their own dues, off for a new plan', () => {
        const plan = createFinanceDuesPlan({membersRaise: true})

        expect(duesPlanDraft(null, '2027-01-15').membersRaise).toBe(false)
        expect(duesPlanDraft(plan, '2027-01-15').membersRaise).toBe(true)
        expect(duesPlanChange(duesPlanDraft(plan, '2027-01-15')).membersRaise).toBe(true)
    })

    it('keeps a rate of a tag as it is through the dialog', () => {
        const plan = createFinanceDuesPlan({rates: [{groupId: null, tagId: 7, amountCents: 1200}, {groupId: 4, tagId: null, amountCents: 2400}]})

        expect(duesPlanChange(duesPlanDraft(plan, '2027-01-15')).rates).toEqual(plan.rates)
    })

    it('holds back a rate without a group or tag', () => {
        const draft = {...duesPlanDraft(null, '2027-01-15'), name: 'B', accountId: 3, categoryId: 8, amountCents: 6000, rates: [duesRateDraft(3, {amountCents: 1000})]}

        expect(duesPlanProblem(draft)).toBe('rate')
    })

    it('counts what is left and what is overdue on open dues only', () => {
        const open = {status: DuesStatus.OPEN, amountCents: 6000, paidCents: 2000, dueOn: '2027-03-31'}
        const waived = {...open, status: DuesStatus.WAIVED}

        expect(duesLeft(open)).toBe(4000)
        expect(duesLeft(waived)).toBe(0)
        expect(duesOverdue(open, '2027-04-01')).toBe(true)
        expect(duesOverdue(open, '2027-03-31')).toBe(false)
        expect(duesOverdue(waived, '2027-04-01')).toBe(false)
    })

    it('counts as missing only what is left of the least owed, not what a member chose above it', () => {
        const chosen = {status: DuesStatus.OPEN, amountCents: 2500, minimumCents: 1000, paidCents: 400}

        expect(duesMissing(chosen)).toBe(600)
        expect(duesLeft(chosen)).toBe(2100)
        expect(duesMissing({...chosen, paidCents: 1000})).toBe(0)
        expect(duesMissing({...chosen, status: DuesStatus.WAIVED})).toBe(0)
    })
})
