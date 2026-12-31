/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {downloadExport, type ExportColumn} from './useExport'

const present = vi.hoisted(() => vi.fn())
vi.mock('@/util/documentView', () => ({presentDocument: present}))

interface Person {
    name: string
}

const NAME: ExportColumn<Person> = {key: 'name', label: 'Name', value: p => p.name}

async function bytesOf(blob: Blob): Promise<number[]> {
    return [...new Uint8Array(await blob.arrayBuffer())]
}

describe('downloadExport', () => {
    beforeEach(() => present.mockReset())

    it('writes a spreadsheet as UTF-8 behind a byte order mark, so umlauts open intact', async () => {
        await downloadExport([{name: 'Jürgen'}], [NAME], 'Mitglieder')

        const [blob, name] = present.mock.calls[0] as [Blob, string]
        expect(name).toBe('Mitglieder.csv')
        expect(blob.type).toBe('text/csv;charset=utf-8')
        expect((await bytesOf(blob)).slice(0, 3)).toEqual([0xEF, 0xBB, 0xBF])
        expect(new TextDecoder().decode(await blob.arrayBuffer())).toBe('Name\nJürgen')
    })

    it('leaves a plain list of values without the mark', async () => {
        await downloadExport([{name: 'Jürgen'}], [NAME], 'Namen', 'values')

        const [blob] = present.mock.calls[0] as [Blob, string]
        expect((await bytesOf(blob))[0]).not.toBe(0xEF)
    })
})
