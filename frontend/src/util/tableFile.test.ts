/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {isSpreadsheet, readTableFile, sheetAsFile} from './tableFile'

const readSpreadsheet = vi.hoisted(() => vi.fn())
vi.mock('@/api/util', () => ({readSpreadsheet}))

describe('tableFile', () => {
    beforeEach(() => readSpreadsheet.mockReset())

    it('distinguishes spreadsheets from CSV by their name', () => {
        expect(isSpreadsheet('Liste.XLSX')).toBe(true)
        expect(isSpreadsheet('liste.ods')).toBe(true)
        expect(isSpreadsheet('alt.xls')).toBe(true)
        expect(isSpreadsheet('liste.csv')).toBe(false)
        expect(isSpreadsheet('xlsx.txt')).toBe(false)
    })

    it('reads a CSV file here as one sheet without a name', async () => {
        const sheets = await readTableFile(new File(['Name;Größe\nHans;43\n'], 'liste.csv'))

        expect(sheets).toEqual([{name: '', csv: 'Name;Größe\nHans;43\n'}])
        expect(readSpreadsheet).not.toHaveBeenCalled()
    })

    it('has the server read a spreadsheet and keeps the order of its sheets', async () => {
        readSpreadsheet.mockResolvedValue({sheets: [{name: 'B', csv: 'x\n'}, {name: 'A', csv: 'y\n'}]})
        const picked = new File(['binary'], 'liste.xlsx')

        expect(await readTableFile(picked)).toEqual([{name: 'B', csv: 'x\n'}, {name: 'A', csv: 'y\n'}])
        expect(readSpreadsheet).toHaveBeenCalledWith(picked)
    })

    it('turns a sheet into a CSV file named after the picked one', async () => {
        const file = sheetAsFile(new File(['binary'], 'Kontoauszug 2026.xlsx'), 'Datum;Betrag\n')

        expect(file.name).toBe('Kontoauszug 2026.csv')
        expect(await file.text()).toBe('Datum;Betrag\n')
    })
})
