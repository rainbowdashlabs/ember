/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {readSpreadsheet} from '@/api/util'
import {readCsvText} from './csvText'

/** The spreadsheet kinds every import reads besides CSV, as a file picker's `accept` takes them. */
export const SPREADSHEET_ACCEPT = '.xlsx,.xls,.ods'

/** What separates the cells of a spreadsheet's sheets once the server has read them. */
export const SPREADSHEET_SEPARATOR = ';'

/** The largest spreadsheet the server reads. */
export const MAX_SPREADSHEET_BYTES = 10 * 1024 * 1024

const SPREADSHEET_EXTENSIONS = SPREADSHEET_ACCEPT.split(',')

/** One sheet of a picked file, as CSV text. A CSV file is a single sheet without a name. */
export interface TableSheet {
    name: string
    csv: string
}

/** Whether a file is a spreadsheet rather than CSV or text, by its name. */
export function isSpreadsheet(fileName: string): boolean {
    const lower = fileName.toLowerCase()
    return SPREADSHEET_EXTENSIONS.some(extension => lower.endsWith(extension))
}

/**
 * Every sheet of a picked file as CSV text.
 *
 * A spreadsheet is read by the server, which returns each sheet holding a filled cell in the order of
 * the workbook, its cells separated by {@link SPREADSHEET_SEPARATOR}. A CSV or text file is read here,
 * in the encoding it was written in, as one sheet.
 */
export async function readTableFile(file: File): Promise<TableSheet[]> {
    if (!isSpreadsheet(file.name)) return [{name: '', csv: await readCsvText(file)}]
    return (await readSpreadsheet(file)).sheets
}

/**
 * One sheet as a CSV file of its own, for an import that hands the server the file rather than its
 * text. Named after the picked file, so what the server records still reads as what was picked.
 */
export function sheetAsFile(picked: File, csv: string): File {
    const base = picked.name.replace(/\.[^.]+$/, '')
    return new File([csv], `${base}.csv`, {type: 'text/csv'})
}
