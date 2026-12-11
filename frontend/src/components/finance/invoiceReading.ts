/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Counterparty, FinanceInvoice, InvoiceReading} from '@/api/generated/schema'

/** The values a reading can carry, in the order the panel lists them. */
export type ReadingField = 'invoiceNumber' | 'invoiceDate' | 'dueDate' | 'amountCents' | 'vatRatePermille' | 'vatCents' | 'partyName' | 'iban' | 'bic'

/** One value read from an invoice's file. */
export interface ReadingFact {
    field: ReadingField
    /** The value as read: a text, a day, or a number of cents or tenths of a percent. */
    value: string | number
    /** Whether the invoice still carries the value, false once somebody changed it. */
    kept: boolean
}

const ORDER: readonly ReadingField[] = ['partyName', 'invoiceNumber', 'invoiceDate', 'dueDate', 'amountCents', 'vatRatePermille', 'vatCents', 'iban', 'bic']

/**
 * The values read from an invoice's file, each with whether the invoice still carries it. The IBAN and BIC are
 * not fields of the invoice and count as kept, and so does the name read while the invoice names an address book
 * entry: an IBAN the address book knows picks that entry with its own name, which is no change somebody made.
 *
 * @param reading what was read
 * @param invoice the invoice as it stands
 */
export function readingFacts(reading: InvoiceReading, invoice: FinanceInvoice): ReadingFact[] {
    const carried: Record<ReadingField, string | number | null> = {
        partyName: invoice.counterpartyName,
        invoiceNumber: invoice.invoiceNumber,
        invoiceDate: invoice.invoiceDate,
        dueDate: invoice.dueDate,
        amountCents: invoice.amountCents,
        vatRatePermille: invoice.vatRatePermille,
        vatCents: invoice.vatCents,
        iban: reading.iban,
        bic: reading.bic,
    }
    return ORDER.flatMap(field => {
        const value = reading[field]
        if (value === null) return []
        const kept = carried[field] === value || (field === 'partyName' && invoice.counterpartyId !== null)
        return [{field, value, kept}]
    })
}

/**
 * An IBAN in blocks of four, the way it is printed.
 *
 * @param iban the IBAN in its electronic form
 */
export function groupedIban(iban: string): string {
    return iban.replace(/(.{4})(?=.)/g, '$1 ')
}

/**
 * Whether the reading carries an IBAN that no address book entry in use carries, which is what offers taking
 * it into the address book.
 *
 * @param reading what was read, or nothing
 * @param entries the station's address book
 */
export function offersAddressBookEntry(reading: InvoiceReading | null, entries: readonly Counterparty[]): boolean {
    const iban = reading?.iban
    return iban !== null && iban !== undefined && !entries.some(entry => !entry.archived && entry.iban === iban)
}

/**
 * What a new address book entry starts with when it is taken from a reading: the name, IBAN and BIC read.
 *
 * @param reading what was read
 */
export function readingEntry(reading: InvoiceReading): {name: string, iban: string, bic: string} {
    return {name: reading.partyName ?? '', iban: reading.iban ? groupedIban(reading.iban) : '', bic: reading.bic ?? ''}
}
