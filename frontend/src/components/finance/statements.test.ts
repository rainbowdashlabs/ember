/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {StatementAction, StatementOutcome, type FinanceStatementLineView} from '@/api/generated/schema'
import {choiceComplete, choiceOf, csvHeadings, decisionsOf, decodeStatement, isCamt, type StatementChoice} from './statements'

function line(id: number, suggestion: Partial<NonNullable<FinanceStatementLineView['suggestion']>> | null, outcome: StatementOutcome | null = null): FinanceStatementLineView {
    return {
        line: {
            id, statementId: 1, accountId: 1, position: id, bookedOn: '2026-03-01', amountCents: -500, purpose: 'Porto', counterpartyName: 'Post',
            counterpartyIban: null, bankReference: '', fingerprint: '', outcome, bookingId: null, byReference: false,
        },
        suggestion: suggestion === null ? null : {
            action: StatementAction.BOOK, invoiceId: null, invoiceNumber: null, bookingId: null, bookingYear: null, bookingNumber: null,
            categoryId: null, counterpartyId: null, memberId: null, counterpartyName: 'Post', duesEntryId: null, duesPlanName: null, byReference: false, fundId: null, expectedId: null, ...suggestion,
        },
        duesEntryId: null,
        expectedId: null,
    }
}

/** What a line starts as, when its choice is complete, and which decisions go to the server. */
describe('statement choices', () => {
    it('start from the suggestion and are complete once their action has what it needs', () => {
        const paying = choiceOf(line(1, {action: StatementAction.PAY, invoiceId: 7}))
        const booking = choiceOf(line(2, {}))

        expect(paying).toMatchObject({action: StatementAction.PAY, invoiceId: 7})
        expect(choiceComplete(paying)).toBe(true)
        expect(choiceComplete(booking)).toBe(false)
        expect(choiceComplete({...booking, categoryId: 3})).toBe(true)
        expect(choiceComplete({...booking, action: StatementAction.IGNORE})).toBe(true)
        const dues = choiceOf(line(3, {action: StatementAction.DUES, duesEntryId: 12, expectedId: null}))
        expect(dues).toMatchObject({action: StatementAction.DUES, duesEntryId: 12, expectedId: null})
        expect(choiceComplete(dues)).toBe(true)
        expect(choiceComplete({...dues, duesEntryId: null, expectedId: null})).toBe(false)
    })

    it('send only the complete choices of open lines, with only what their action takes', () => {
        const lines = [line(1, {categoryId: 3, counterpartyId: 4}), line(2, {}), line(3, null, StatementOutcome.BOOKED), line(4, {})]
        const choices = new Map<number, StatementChoice>(lines.map(view => [view.line.id, choiceOf(view)]))
        choices.set(4, {...choiceOf(lines[3]!), action: StatementAction.IGNORE, categoryId: 9})

        expect(decisionsOf(lines, choices)).toEqual([
            {lineId: 1, action: StatementAction.BOOK, categoryId: 3, counterpartyId: 4, memberId: null, counterpartyName: 'Post', invoiceId: null, bookingId: null, duesEntryId: null, fundId: null, expectedId: null},
            {lineId: 4, action: StatementAction.IGNORE, categoryId: null, counterpartyId: null, memberId: null, counterpartyName: null, invoiceId: null, bookingId: null, duesEntryId: null, fundId: null, expectedId: null},
        ])
    })
})

/** The headings of a CSV file are found below the lines a bank puts above its table. */
describe('csvHeadings', () => {
    it('takes the line with the most values and its delimiter', () => {
        const text = '"Konto";"DE89"\n\n"Buchungstag";"Betrag";"Verwendungszweck"\n"01.03.2026";"-5,00";"Porto"\n'

        expect(csvHeadings(text)).toEqual({delimiter: ';', headings: ['Buchungstag', 'Betrag', 'Verwendungszweck']})
        expect(csvHeadings('Datum,Betrag\n2026-03-01,5\n').delimiter).toBe(',')
        expect(csvHeadings('nur eine Zeile').headings).toEqual([])
    })

    it('tells a CAMT.053 file from a table and reads the Windows code page', () => {
        expect(isCamt('\uFEFF  <?xml version="1.0"?>')).toBe(true)
        expect(isCamt('Datum;Betrag')).toBe(false)
        expect(decodeStatement(new Uint8Array([0x4d, 0xe4, 0x72, 0x7a]).buffer)).toBe('März')
    })

    it('pays what a partner station expects with a line, sending only the expected payment', () => {
        const view = line(7, {action: StatementAction.EXPECTED, expectedId: 12, categoryId: 3, byReference: true})
        const choice = choiceOf(view)
        expect(choice.expectedId).toBe(12)
        expect(choiceComplete(choice)).toBe(true)
        expect(choiceComplete({...choice, expectedId: null})).toBe(false)
        expect(decisionsOf([view], new Map([[7, choice]]))).toEqual([
            {lineId: 7, action: StatementAction.EXPECTED, categoryId: null, counterpartyId: null, memberId: null, counterpartyName: null, invoiceId: null, bookingId: null, duesEntryId: null, fundId: null, expectedId: 12},
        ])
    })
})
