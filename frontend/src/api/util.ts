/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {uploadFile} from './upload'
import type {CsvResponse, SpreadsheetResponse} from './generated/schema'

export async function parseCsv(file: File, separator: string): Promise<CsvResponse> {
    return uploadFile<CsvResponse>('/util/csv/parse', {file, separator})
}

/** Every sheet of a spreadsheet holding a filled cell, as CSV separated by `;`, in the order of the workbook. */
export async function readSpreadsheet(file: File): Promise<SpreadsheetResponse> {
    return uploadFile<SpreadsheetResponse>('/util/spreadsheet/sheets', {file})
}
