/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {CategoryDirection, InvoiceDirection, InvoiceStatus} from '@/api/generated/schema'
import {createFinanceCategory, createFinanceInvoice, createInvoiceView} from '@/test/mocks/factories'
import {
    invoiceCategories,
    invoiceDraft,
    invoiceProblem,
    invoiceRequest,
    invoicesIn,
    isOverdue,
    mayHandle,
    parsePercent,
    percentAsInput,
    readyForApproval,
    vatSuggestion,
} from './invoices'

const TODAY = '2026-06-15'

describe('invoicesIn and isOverdue', () => {
    const inbox = createInvoiceView({status: InvoiceStatus.INBOX})
    const open = createInvoiceView({status: InvoiceStatus.OPEN, dueDate: '2026-06-14'})
    const paid = createInvoiceView({status: InvoiceStatus.PAID, dueDate: '2026-01-01'})

    it('shows a tab the invoices of its status, and every invoice under all', () => {
        expect(invoicesIn([inbox, open, paid], 'OPEN')).toEqual([open])
        expect(invoicesIn([inbox, open, paid], 'ALL')).toHaveLength(3)
    })

    it('marks an open invoice past its due date, and nothing else', () => {
        expect(isOverdue(open.invoice, TODAY)).toBe(true)
        expect(isOverdue({...open.invoice, dueDate: TODAY}, TODAY)).toBe(false)
        expect(isOverdue(paid.invoice, TODAY)).toBe(false)
        expect(isOverdue({...open.invoice, dueDate: null}, TODAY)).toBe(false)
    })
})

describe('vat', () => {
    it('suggests the VAT contained in a gross amount, rounded to the cent', () => {
        expect(vatSuggestion(11900, 190)).toBe(1900)
        expect(vatSuggestion(10700, 70)).toBe(700)
        expect(vatSuggestion(1000, 190)).toBe(160)
        expect(vatSuggestion(5000, 0)).toBe(0)
    })

    it('reads a rate in percent into thousandths and back', () => {
        expect(parsePercent('19')).toBe(190)
        expect(parsePercent('7,5 %')).toBe(75)
        expect(parsePercent('7,55')).toBeNull()
        expect(percentAsInput(190)).toBe('19')
        expect(percentAsInput(75)).toBe('7,5')
    })
})

describe('invoiceRequest', () => {
    it('sends cents, thousandths, the one payee chosen and empty fields as not given', () => {
        const draft = {...invoiceDraft(createFinanceInvoice()), amount: '119,00', vatRate: '19', vat: '19,00', invoiceNumber: ' R-17 ',
            payeeKind: 'COUNTERPARTY' as const, counterpartyId: 4, memberId: 9}

        expect(invoiceRequest(draft)).toMatchObject({
            amountCents: 11900, vatRatePermille: 190, vatCents: 1900, invoiceNumber: 'R-17', counterpartyId: 4, memberId: null,
            counterpartyName: null, dueDate: null, note: null,
        })
    })

    it('refuses an amount, a rate or a VAT that cannot be read, and VAT above the gross', () => {
        const draft = invoiceDraft(createFinanceInvoice())
        expect(invoiceProblem({...draft, amount: '0'})).toBe('amount')
        expect(invoiceProblem({...draft, vatRate: '120'})).toBe('vatRate')
        expect(invoiceProblem({...draft, amount: '10', vat: '11'})).toBe('vat')
        expect(invoiceProblem(draft)).toBeNull()
    })

    it('lets an invoice leave the inbox only with an account, an amount and a category', () => {
        const draft = {...invoiceDraft(createFinanceInvoice()), accountId: 1, categoryId: 2, amount: '10'}
        expect(readyForApproval(draft)).toBe(true)
        expect(readyForApproval({...draft, accountId: null})).toBe(false)
        expect(readyForApproval({...draft, amount: ''})).toBe(false)
        expect(readyForApproval({...draft, categoryId: null})).toBe(false)
    })
})

describe('invoiceCategories and mayHandle', () => {
    it('offers a received invoice spending categories and a sent one income categories, both ways for either', () => {
        const categories = [
            createFinanceCategory({id: 1, direction: CategoryDirection.INCOME}),
            createFinanceCategory({id: 2, direction: CategoryDirection.EXPENSE}),
            createFinanceCategory({id: 3, direction: CategoryDirection.BOTH}),
        ]
        expect(invoiceCategories(categories, InvoiceDirection.INCOMING, null).map(choice => choice.id)).toEqual([2, 3])
        expect(invoiceCategories(categories, InvoiceDirection.OUTGOING, null).map(choice => choice.id)).toEqual([1, 3])
    })

    it('lets the bookkeepers of the account of an invoice handle it, and anyone keeping books an inbox invoice', () => {
        expect(mayHandle({accountId: 5, status: InvoiceStatus.OPEN}, [5], false)).toBe(true)
        expect(mayHandle({accountId: 5, status: InvoiceStatus.OPEN}, [6], true)).toBe(false)
        expect(mayHandle({accountId: null, status: InvoiceStatus.INBOX}, [6], false)).toBe(true)
        expect(mayHandle({accountId: null, status: InvoiceStatus.INBOX}, [], true)).toBe(true)
        expect(mayHandle({accountId: null, status: InvoiceStatus.INBOX}, [], false)).toBe(false)
        expect(mayHandle({accountId: 5, status: InvoiceStatus.PAID}, [5], true)).toBe(false)
    })

    it('lets whoever keeps the books of an invoice\'s fund handle it, but not one of another fund', () => {
        const keepsSeven = (fundId: number) => fundId === 7
        expect(mayHandle({accountId: 5, status: InvoiceStatus.OPEN, fundId: 7}, [], false, keepsSeven)).toBe(true)
        expect(mayHandle({accountId: 5, status: InvoiceStatus.OPEN, fundId: 8}, [], false, keepsSeven)).toBe(false)
        expect(mayHandle({accountId: null, status: InvoiceStatus.INBOX, fundId: null}, [], false, keepsSeven)).toBe(false)
    })
})
