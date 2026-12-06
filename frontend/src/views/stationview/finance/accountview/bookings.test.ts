/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {CategoryDirection} from '@/api/generated/schema'
import {createBookingLine, createFinanceCategory} from '@/test/mocks/factories'
import {bookingCategories, bookingDraft, bookingProblem, bookingRequest, payeeText, transferRequest, transferDraft} from './bookings'

const TODAY = '2026-06-15'
const t = (key: string, named?: Record<string, unknown>) => `${key}:${String(named?.account ?? '')}`

describe('bookingRequest', () => {
    const draft = {...bookingDraft(null, TODAY), amount: '12,50', categoryId: 3}

    it('takes the sign from the direction, the amount always typed above zero', () => {
        expect(bookingRequest({...draft, direction: 'OUT'}).amountCents).toBe(-1250)
        expect(bookingRequest({...draft, direction: 'IN'}).amountCents).toBe(1250)
    })

    it('sends only the payee of the kind chosen', () => {
        const all = {...draft, memberId: 7, counterpartyId: 9, payeeName: 'Bäckerei'}

        expect(bookingRequest({...all, payeeKind: 'MEMBER'})).toMatchObject({memberId: 7, counterpartyId: null, counterpartyName: null})
        expect(bookingRequest({...all, payeeKind: 'COUNTERPARTY'})).toMatchObject({memberId: null, counterpartyId: 9, counterpartyName: null})
        expect(bookingRequest({...all, payeeKind: 'TEXT'})).toMatchObject({memberId: null, counterpartyId: null, counterpartyName: 'Bäckerei'})
    })

    it('needs a day, an amount above zero and a category', () => {
        expect(bookingProblem(draft)).toBeNull()
        expect(bookingProblem({...draft, amount: '0'})).toBe('amount')
        expect(bookingProblem({...draft, amount: '-5'})).toBe('amount')
        expect(bookingProblem({...draft, categoryId: null})).toBe('category')
        expect(bookingProblem({...draft, bookedOn: ''})).toBe('day')
    })
})

describe('bookingDraft', () => {
    it('opens a booking with its direction, its unsigned amount and the kind of its payee', () => {
        const line = createBookingLine({amountCents: -4590, memberId: 7, counterpartyName: 'Paul Becker'})

        expect(bookingDraft(line, TODAY)).toMatchObject({direction: 'OUT', amount: '45,90', payeeKind: 'MEMBER', memberId: 7, payeeName: ''})
    })
})

describe('bookingCategories', () => {
    const dues = createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})
    const gear = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
    const festival = createFinanceCategory({id: 3, name: 'Fest', direction: CategoryDirection.BOTH})
    const old = createFinanceCategory({id: 4, name: 'Alt', direction: CategoryDirection.EXPENSE, archived: true})

    it('offers the categories taking money the way it goes, or both ways', () => {
        expect(bookingCategories([dues, gear, festival, old], 'IN', null).map(choice => choice.id)).toEqual([1, 3])
        expect(bookingCategories([dues, gear, festival, old], 'OUT', null).map(choice => choice.id)).toEqual([2, 3])
        expect(bookingCategories([dues, gear, festival, old], 'OUT', 4).map(choice => choice.id)).toEqual([2, 3, 4])
    })
})

describe('transfers', () => {
    it('names the other account of a transfer the way the money went', () => {
        expect(payeeText(createBookingLine({amountCents: -100, transfer: true}, {otherAccountName: 'Kasse'}), t)).toBe('finance.bookings.transferTo:Kasse')
        expect(payeeText(createBookingLine({amountCents: 100, transfer: true}, {otherAccountName: 'Kasse'}), t)).toBe('finance.bookings.transferFrom:Kasse')
        expect(payeeText(createBookingLine({amountCents: -100, transfer: true}, {otherAccountName: null}), t)).toBe('finance.bookings.transferToHidden:')
        expect(payeeText(createBookingLine({amountCents: 100, transfer: true}, {otherAccountName: null}), t)).toBe('finance.bookings.transferFromHidden:')
    })

    it('keeps the way a changed transfer went', () => {
        const incoming = createBookingLine({amountCents: 5000, transfer: true, accountId: 1}, {otherAccountId: 2})

        expect(transferRequest({...transferDraft(incoming, TODAY), amount: '60'}, 1, incoming)).toMatchObject({fromAccountId: 2, toAccountId: 1, amountCents: 6000})
        expect(transferRequest({...transferDraft(null, TODAY), otherAccountId: 2, amount: '60'}, 1, null)).toMatchObject({fromAccountId: 1, toAccountId: 2})
    })
})
