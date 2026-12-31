/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import type {ProfileField} from '@/api/generated/schema'
import {memberColumns} from './memberColumns'

function field(id: number, fieldType: string): ProfileField {
    return {id, name: `Frage ${id}`, fieldType, config: {}} as unknown as ProfileField
}

const sources = {
    t: (key: string) => key,
    groupsOf: () => [],
    tagsOf: () => [],
    answerOf: () => null,
    audienceOf: () => undefined,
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

    it('names beside a question whom it is asked of', () => {
        const columns = memberColumns([field(1, 'TEXT'), field(2, 'TEXT')], {
            ...sources, audienceOf: id => id === 1 ? 'Team' : undefined,
        })

        expect(columns.find(column => column.key === '1')?.hint).toBe('Team')
        expect(columns.find(column => column.key === '2')?.hint).toBeUndefined()
    })
})
