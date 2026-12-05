/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {DuesStatus} from '@/api/generated/schema'
import {createFinanceDuesPlan} from '@/test/mocks/factories'
import {duesLeft, duesOverdue, duesPlanChange, duesPlanDraft, duesPlanProblem, duesPlanRequest} from './dues'

/** Dues plans as the dialog edits them, and how far dues are paid. */
describe('dues', () => {
    it('opens a new plan on the year of the day, due at the end of March', () => {
        const draft = duesPlanDraft(null, '2027-01-15')

        expect(draft.year).toBe(2027)
        expect(draft.dueOn).toBe('2027-03-31')
        expect(duesPlanProblem(draft)).toBe('name')
    })

    it('sends the amounts in cents with the rates and the payers', () => {
        const draft = {
            ...duesPlanDraft(null, '2027-01-15'),
            name: ' Beitrag 2027 ',
            accountId: 3,
            categoryId: 8,
            amount: '60',
            rates: [{groupId: 4, amount: '24,50'}],
        }

        expect(duesPlanProblem(draft)).toBeNull()
        expect(duesPlanRequest(draft)).toMatchObject({
            accountId: 3,
            categoryId: 8,
            name: 'Beitrag 2027',
            amountCents: 6000,
            rates: [{groupId: 4, amountCents: 2450}],
            payers: {memberIds: []},
        })
    })

    it('keeps whether members set their own dues, off for a new plan', () => {
        const plan = createFinanceDuesPlan({membersRaise: true})

        expect(duesPlanDraft(null, '2027-01-15').membersRaise).toBe(false)
        expect(duesPlanDraft(plan, '2027-01-15').membersRaise).toBe(true)
        expect(duesPlanChange(duesPlanDraft(plan, '2027-01-15')).membersRaise).toBe(true)
    })

    it('holds back a rate without a group', () => {
        const draft = {...duesPlanDraft(null, '2027-01-15'), name: 'B', accountId: 3, categoryId: 8, amount: '60', rates: [{groupId: null, amount: '10'}]}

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
})
