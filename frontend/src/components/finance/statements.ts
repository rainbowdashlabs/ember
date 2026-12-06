/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    StatementAction,
    type FinanceCsvMapping,
    type FinanceStatementDecision,
    type FinanceStatementLineView,
} from '@/api/generated/schema'

/**
 * Bank statements as the review shows them: what a bookkeeper decides for each line, starting from what the
 * server suggests, and which of those decisions are complete enough to confirm. Reading the headings of a CSV
 * file in the browser lets the upload offer its columns by name before anything is sent.
 */

/** What a bookkeeper decides for one line, as the review edits it. */
export interface StatementChoice {
    action: StatementAction | null
    categoryId: number | null
    counterpartyId: number | null
    memberId: number | null
    counterpartyName: string
    invoiceId: number | null
    bookingId: number | null
    duesEntryId: number | null
    /** The payment a partner station expects that the line pays. */
    expectedId: number | null
    /** The fund of a split account a new booking goes to, or null for the first fund and on an account that is not split. */
    fundId: number | null
}

/** The actions in the order the review offers them. */
export const STATEMENT_ACTIONS: readonly StatementAction[] = [
    StatementAction.PAY, StatementAction.DUES, StatementAction.EXPECTED, StatementAction.LINK, StatementAction.BOOK, StatementAction.IGNORE,
]

/**
 * The choice a line starts with: what the server suggests, or a booking without a category where it suggests
 * nothing.
 *
 * @param view the line with its suggestion
 */
export function choiceOf(view: FinanceStatementLineView): StatementChoice {
    const suggestion = view.suggestion
    return {
        action: suggestion?.action ?? StatementAction.BOOK,
        categoryId: suggestion?.categoryId ?? null,
        counterpartyId: suggestion?.counterpartyId ?? null,
        memberId: suggestion?.memberId ?? null,
        counterpartyName: suggestion?.counterpartyName ?? view.line.counterpartyName,
        invoiceId: suggestion?.invoiceId ?? null,
        bookingId: suggestion?.bookingId ?? null,
        duesEntryId: suggestion?.duesEntryId ?? null,
        expectedId: suggestion?.expectedId ?? null,
        fundId: suggestion?.fundId ?? null,
    }
}

/**
 * Whether a choice names what its action needs: a category to book, a booking to match, an invoice or dues to pay.
 *
 * @param choice the choice
 */
export function choiceComplete(choice: StatementChoice): boolean {
    switch (choice.action) {
        case StatementAction.BOOK: return choice.categoryId !== null
        case StatementAction.LINK: return choice.bookingId !== null
        case StatementAction.PAY: return choice.invoiceId !== null
        case StatementAction.DUES: return choice.duesEntryId !== null
        case StatementAction.EXPECTED: return choice.expectedId !== null
        case StatementAction.IGNORE: return true
        default: return false
    }
}

/**
 * The decisions to confirm: one for every open line whose choice is complete, in the order of the file.
 *
 * @param lines   the lines of the statement
 * @param choices the choice per line id
 */
export function decisionsOf(lines: readonly FinanceStatementLineView[], choices: ReadonlyMap<number, StatementChoice>): FinanceStatementDecision[] {
    const decisions: FinanceStatementDecision[] = []
    for (const view of lines) {
        if (view.line.outcome !== null) continue
        const choice = choices.get(view.line.id)
        if (!choice || !choiceComplete(choice) || choice.action === null) continue
        decisions.push({
            lineId: view.line.id,
            action: choice.action,
            categoryId: choice.action === StatementAction.BOOK ? choice.categoryId : null,
            counterpartyId: choice.action === StatementAction.BOOK ? choice.counterpartyId : null,
            memberId: choice.action === StatementAction.BOOK ? choice.memberId : null,
            counterpartyName: choice.action === StatementAction.BOOK ? choice.counterpartyName : null,
            invoiceId: choice.action === StatementAction.PAY ? choice.invoiceId : null,
            bookingId: choice.action === StatementAction.LINK ? choice.bookingId : null,
            duesEntryId: choice.action === StatementAction.DUES ? choice.duesEntryId : null,
            fundId: choice.action === StatementAction.BOOK ? choice.fundId : null,
            expectedId: choice.action === StatementAction.EXPECTED ? choice.expectedId : null,
        })
    }
    return decisions
}

/** The columns a mapping can name, in the order the upload offers them. */
export const MAPPING_FIELDS = [
    'dateColumn', 'amountColumn', 'directionColumn', 'purposeColumn', 'nameColumn', 'ibanColumn', 'referenceColumn',
] as const satisfies readonly (keyof FinanceCsvMapping)[]

/** One column a mapping can name. */
export type MappingField = (typeof MAPPING_FIELDS)[number]

/** The columns a mapping cannot do without. */
export const REQUIRED_MAPPING_FIELDS: readonly MappingField[] = ['dateColumn', 'amountColumn']

/** The headings of a CSV file and the character between them. */
export interface CsvHeadings {
    delimiter: string
    headings: string[]
}

const DELIMITERS: readonly string[] = [';', ',', '\t']
const HEADING_SEARCH = 40

/**
 * The headings of a CSV file: among its first lines, the one with the most named values, split by whichever
 * delimiter gives that line the most. Lines some banks put above the table hold fewer values and are passed over.
 *
 * @param text the text of the file
 * @return the headings, empty where the file holds no line with two values or more
 */
export function csvHeadings(text: string): CsvHeadings {
    const lines = text.replace(/^\uFEFF/, '').split(/\r?\n/).slice(0, HEADING_SEARCH)
    let best: CsvHeadings = {delimiter: ';', headings: []}
    for (const line of lines) {
        for (const delimiter of DELIMITERS) {
            const cells = splitCsvLine(line, delimiter).map(cell => cell.trim()).filter(cell => cell !== '')
            if (cells.length > best.headings.length) best = {delimiter, headings: cells}
        }
    }
    return best.headings.length >= 2 ? best : {delimiter: ';', headings: []}
}

function splitCsvLine(line: string, delimiter: string): string[] {
    const cells: string[] = []
    let value = ''
    let quoted = false
    for (let at = 0; at < line.length; at++) {
        const c = line[at]
        if (quoted) {
            if (c === '"' && line[at + 1] === '"') { value += '"'; at++ }
            else if (c === '"') quoted = false
            else value += c
        } else if (c === '"') {
            quoted = true
        } else if (c === delimiter) {
            cells.push(value)
            value = ''
        } else {
            value += c
        }
    }
    cells.push(value)
    return cells
}

/**
 * The text of a statement file: UTF-8 where it reads as such, otherwise the Windows code page most banks still
 * write their CSV files in.
 *
 * @param bytes the bytes of the file
 */
export function decodeStatement(bytes: ArrayBuffer): string {
    try {
        return new TextDecoder('utf-8', {fatal: true}).decode(bytes)
    } catch {
        return new TextDecoder('windows-1252').decode(bytes)
    }
}

/**
 * Whether a file is a CAMT.053 statement rather than a table, by its first character.
 *
 * @param text the text of the file
 */
export function isCamt(text: string): boolean {
    return text.replace(/^\uFEFF/, '').trimStart().startsWith('<')
}
