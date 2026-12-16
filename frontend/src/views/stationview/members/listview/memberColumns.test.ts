/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import type {ProfileField} from '@/api/generated/schema'
import {cellFields, memberColumns} from './memberColumns'

function field(id: number, fieldType: string): ProfileField {
    return {id, name: `Frage ${id}`, fieldType, config: {}} as unknown as ProfileField
}

const sources = {
    t: (key: string) => key,
    groupsOf: () => [],
    tagsOf: () => [],
    answerOf: () => null,
    stationLocalColumns: false,
    registerColumns: true,
}

describe('memberColumns', () => {
    it('makes a column of every question that takes an answer and none of headings or spacers', () => {
        const keys = memberColumns([field(1, 'TEXT'), field(2, 'SECTION'), field(3, 'SPACER'), field(4, 'AGE')], sources)
            .map(column => column.key)

        expect(keys).toEqual(['name', 'userType', 'email', 'joinDate', '1', '4'])
    })

    it('offers the day a member joined as a date column, hidden until chosen', () => {
        const joined = memberColumns([], sources).find(column => column.key === 'joinDate')

        expect(joined?.type).toBe('date')
        expect(joined?.defaultVisible).toBe(false)
    })

    it('leaves the address and the day of joining to readers of the register', () => {
        const keys = memberColumns([field(1, 'TEXT')], {...sources, registerColumns: false}).map(column => column.key)

        expect(keys).toEqual(['name', 'userType', '1'])
    })

    it('gives a lister a cell wherever an answer was sent, and a register reader wherever the question is asked', () => {
        const questions = [{id: 1}, {id: 2}, {id: 3}]
        const asked = (id: number) => id !== 3
        const answered = (id: number) => id === 3

        expect(cellFields(questions, false, asked, answered).map(q => q.id)).toEqual([1, 2])
        expect(cellFields(questions, true, asked, answered).map(q => q.id)).toEqual([3])
    })
})
