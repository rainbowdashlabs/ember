/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment node */
import {describe, expect, it} from 'vitest'
import {ReadingSource, type InvoiceReading} from '@/api/generated/schema'
import {createCounterparty, createFinanceInvoice} from '@/test/mocks/factories'
import {groupedIban, offersAddressBookEntry, readingEntry, readingFacts} from './invoiceReading'

const READING: InvoiceReading = {
    source: ReadingSource.E_INVOICE, invoiceNumber: 'RE-1', invoiceDate: '2026-11-15', dueDate: null, amountCents: 11900,
    vatCents: 1900, vatRatePermille: 190, partyName: 'Müller GmbH', iban: 'DE89370400440532013000', bic: null, lines: [],
}

/** The values read from an invoice's file, and which of them the invoice still carries. */
describe('invoiceReading', () => {
    it('lists what was read, leaving out what was not, and marks what somebody changed', () => {
        const invoice = createFinanceInvoice({counterpartyName: 'Müller GmbH', invoiceNumber: 'RE-1', invoiceDate: '2026-11-15', amountCents: 5000, vatCents: 1900, vatRatePermille: 190})

        expect(readingFacts(READING, invoice)).toEqual([
            {field: 'partyName', value: 'Müller GmbH', kept: true},
            {field: 'invoiceNumber', value: 'RE-1', kept: true},
            {field: 'invoiceDate', value: '2026-11-15', kept: true},
            {field: 'amountCents', value: 11900, kept: false},
            {field: 'vatRatePermille', value: 190, kept: true},
            {field: 'vatCents', value: 1900, kept: true},
            {field: 'iban', value: 'DE89370400440532013000', kept: true},
        ])
    })

    it('counts the name read as kept while the invoice names an address book entry', () => {
        const matched = createFinanceInvoice({counterpartyId: 12, counterpartyName: 'Müller Lieferant'})
        const typed = createFinanceInvoice({counterpartyName: 'Jemand anderes'})

        expect(readingFacts(READING, matched).find(fact => fact.field === 'partyName')?.kept).toBe(true)
        expect(readingFacts(READING, typed).find(fact => fact.field === 'partyName')?.kept).toBe(false)
    })

    it('prints an IBAN in blocks of four', () => {
        expect(groupedIban('DE89370400440532013000')).toBe('DE89 3704 0044 0532 0130 00')
    })

    it('offers taking an IBAN into the address book only while no entry in use carries it', () => {
        expect(offersAddressBookEntry(READING, [])).toBe(true)
        expect(offersAddressBookEntry(READING, [createCounterparty({iban: READING.iban})])).toBe(false)
        expect(offersAddressBookEntry(READING, [createCounterparty({iban: READING.iban, archived: true})])).toBe(true)
        expect(offersAddressBookEntry({...READING, iban: null}, [])).toBe(false)
        expect(offersAddressBookEntry(null, [])).toBe(false)
        expect(readingEntry(READING)).toEqual({name: 'Müller GmbH', iban: 'DE89 3704 0044 0532 0130 00', bic: ''})
    })
})
