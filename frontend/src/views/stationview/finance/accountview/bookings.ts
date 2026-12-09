/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {CategoryDirection, type BookingLine, type BookingDraft, type FinanceCategory, type FinanceFund, type TransferDraft} from '@/api/generated/schema'
import {categoryTree} from '@/components/finance/categories'
import {centsAsInput, formatCents, parseEuro} from '@/components/finance/money'
import {payeeKindOf, payeeRequest, type PayeeDraft} from '@/components/finance/payee'
import {ColumnTypes, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/** Whether money comes into the account or goes out of it. */
export type BookingDirection = 'IN' | 'OUT'

/** A booking as its dialog edits it. The amount is typed without a sign, which the direction gives. */
export interface BookingFormDraft extends PayeeDraft {
    bookedOn: string
    direction: BookingDirection
    amount: string
    categoryId: number | null
    purpose: string
    /** The fund of its account the booking goes to, or null for the account's first fund. */
    fundId: number | null
}

/**
 * The draft a dialog opens with: the booking as it is, or money going out today, booked to a name
 * typed in.
 *
 * @param line  the booking to change, or nothing for a new one
 * @param today the station's day, as an ISO date
 */
export function bookingDraft(line: BookingLine | null, today: string, fundId: number | null = null): BookingFormDraft {
    const booking = line?.booking
    if (!booking) {
        return {bookedOn: today, direction: 'OUT', amount: '', categoryId: null, payeeKind: 'TEXT', memberId: null, counterpartyId: null, payeeName: '', purpose: '', fundId}
    }
    const payeeKind = payeeKindOf(booking)
    return {
        bookedOn: booking.bookedOn,
        direction: booking.amountCents < 0 ? 'OUT' : 'IN',
        amount: centsAsInput(Math.abs(booking.amountCents)),
        categoryId: booking.categoryId,
        payeeKind,
        memberId: booking.memberId,
        counterpartyId: booking.counterpartyId,
        payeeName: payeeKind === 'TEXT' ? booking.counterpartyName : '',
        purpose: booking.purpose,
        fundId: booking.fundId,
    }
}

/** What keeps a booking from being saved, the first thing found. */
export type BookingProblem = 'day' | 'amount' | 'category'

/**
 * What keeps a draft from being saved: a day, an amount above zero, and a category.
 *
 * @param draft the draft as the dialog holds it
 */
export function bookingProblem(draft: BookingFormDraft): BookingProblem | null {
    const cents = parseEuro(draft.amount)
    if (draft.bookedOn === '') return 'day'
    if (cents === null || cents <= 0) return 'amount'
    if (draft.categoryId === null) return 'category'
    return null
}

/**
 * What is sent for a draft that passed {@link bookingProblem}: the amount with the sign of its
 * direction, and the payee as the one kind chosen, never a member and an entry at once.
 *
 * @param draft the draft as the dialog holds it
 */
export function bookingRequest(draft: BookingFormDraft): BookingDraft {
    const cents = parseEuro(draft.amount) ?? 0
    return {
        bookedOn: draft.bookedOn,
        amountCents: draft.direction === 'OUT' ? -cents : cents,
        categoryId: draft.categoryId,
        ...payeeRequest(draft),
        purpose: draft.purpose.trim() || null,
        fundId: draft.fundId,
    }
}

/** A category as a booking can choose it, named with the category it sits below. */
export interface BookingCategory {
    id: number
    label: string
}

/**
 * The categories a booking in a direction can take, in tree order: those taking money that way or
 * both ways, archived ones left out unless the booking already has it.
 *
 * @param categories the station's categories
 * @param direction  which way the money goes
 * @param current    the category the booking has now, or nothing
 */
export function bookingCategories(categories: readonly FinanceCategory[], direction: BookingDirection, current: number | null): BookingCategory[] {
    const wanted = direction === 'IN' ? CategoryDirection.INCOME : CategoryDirection.EXPENSE
    const nameOf = (id: number | null) => categories.find(category => category.id === id)?.name ?? ''
    return categoryTree(categories)
        .filter(({category}) => category.id === current || !category.archived)
        .filter(({category}) => category.direction === wanted || category.direction === CategoryDirection.BOTH)
        .map(({category, depth}) => ({id: category.id, label: depth === 1 ? `${nameOf(category.parentId)} / ${category.name}` : category.name}))
}

/** A transfer as its dialog edits it. */
export interface TransferFormDraft {
    /** The other account: where the money goes for a new transfer. */
    otherAccountId: number | null
    bookedOn: string
    amount: string
    purpose: string
    /** The fund of this account the money leaves, or null for its first fund. */
    fromFundId: number | null
    /** The fund of the other account the money reaches, or null for its first fund. */
    toFundId: number | null
}

/**
 * The draft a transfer dialog opens with: the transfer as it is, or one leaving the account today.
 *
 * @param line  a booking of the transfer to change, or nothing for a new one
 * @param today the station's day, as an ISO date
 */
export function transferDraft(line: BookingLine | null, today: string): TransferFormDraft {
    if (!line) return {otherAccountId: null, bookedOn: today, amount: '', purpose: '', fromFundId: null, toFundId: null}
    return {
        otherAccountId: line.otherAccountId,
        bookedOn: line.booking.bookedOn,
        amount: centsAsInput(Math.abs(line.booking.amountCents)),
        purpose: line.booking.purpose,
        fromFundId: null,
        toFundId: null,
    }
}

/**
 * What is sent for a transfer. A new one leaves the account the dialog is open on; a changed one
 * keeps the way it already went, read off the sign of the booking on this account.
 *
 * @param draft     the draft as the dialog holds it
 * @param accountId the account the dialog is open on
 * @param line      a booking of the transfer being changed, or nothing
 */
export function transferRequest(draft: TransferFormDraft, accountId: number, line: BookingLine | null): TransferDraft {
    const outgoing = !line || line.booking.amountCents < 0
    const other = draft.otherAccountId ?? 0
    return {
        fromAccountId: outgoing ? accountId : other,
        toAccountId: outgoing ? other : accountId,
        bookedOn: draft.bookedOn,
        amountCents: parseEuro(draft.amount) ?? 0,
        purpose: draft.purpose.trim() || null,
        fromFundId: line ? null : draft.fromFundId,
        toFundId: line ? null : draft.toFundId,
    }
}

/**
 * Who a booking names in a list: the payee, or for a transfer the account it came from or went to,
 * which is named only where the reader reads it too.
 *
 * @param line the booking
 * @param t    the translator
 */
export function payeeText(line: BookingLine, t: Translate): string {
    if (!line.booking.transfer) return line.booking.counterpartyName
    const outgoing = line.booking.amountCents < 0
    const other = line.otherAccountName
    if (other === null) return outgoing ? t('finance.bookings.transferToHidden') : t('finance.bookings.transferFromHidden')
    return outgoing ? t('finance.bookings.transferTo', {account: other}) : t('finance.bookings.transferFrom', {account: other})
}

/**
 * The columns of an account's bookings: number, day, payee, category, purpose, and the amount with its
 * sign, led by the fund where the account has more than one.
 *
 * @param t          translates the labels
 * @param categories the station's categories, to name them
 * @param funds      the account's funds, whose column shows only with more than one
 */
export function bookingColumns(t: Translate, categories: readonly FinanceCategory[], funds: readonly FinanceFund[] = []): TableColumn<BookingLine>[] {
    const categoryName = (id: number | null) => id === null ? t('finance.bookings.transfer') : categories.find(category => category.id === id)?.name ?? `#${id}`
    const fundColumn: TableColumn<BookingLine>[] = funds.length <= 1 ? [] : [{
        key: 'fund',
        label: t('finance.funds.fund'),
        type: ColumnTypes.ENUM,
        value: line => String(line.booking.fundId ?? ''),
        options: funds.map(fund => ({value: String(fund.id), label: fund.name})),
    }]
    return [
        ...fundColumn,
        {key: 'number', label: t('finance.bookings.number'), type: ColumnTypes.NUMBER, value: line => line.booking.number, display: line => line.reference},
        {key: 'bookedOn', label: t('finance.bookings.bookedOn'), type: ColumnTypes.DATE, value: line => line.booking.bookedOn},
        {key: 'payee', label: t('finance.bookings.payee'), type: ColumnTypes.TEXT, value: line => payeeText(line, t), pinned: true},
        {key: 'category', label: t('finance.bookings.category'), type: ColumnTypes.TEXT, value: line => categoryName(line.booking.categoryId)},
        {key: 'purpose', label: t('finance.bookings.purpose'), type: ColumnTypes.TEXT, value: line => line.booking.purpose},
        {
            key: 'amount',
            label: t('finance.bookings.amount'),
            type: ColumnTypes.NUMBER,
            value: line => line.booking.amountCents,
            display: line => formatCents(line.booking.amountCents),
        },
    ]
}
