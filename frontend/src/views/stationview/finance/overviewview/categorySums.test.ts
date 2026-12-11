/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {createFinanceCategory} from '@/test/mocks/factories'
import {rollUpCategories} from './categorySums'

/** The sums per category are rolled up to their top-level categories, the children listed below. */
describe('rollUpCategories', () => {
    it('adds the children to their parent and lists them as its parts', () => {
        const sums = rollUpCategories([
            {categoryId: 2, parentId: null, name: 'Ausrüstung', incomeCents: 0, expenseCents: 10000},
            {categoryId: 3, parentId: 2, name: 'Stiefel', incomeCents: 0, expenseCents: 30000},
            {categoryId: 4, parentId: 2, name: 'Helme', incomeCents: 5000, expenseCents: 50000},
            {categoryId: 1, parentId: null, name: 'Beiträge', incomeCents: 20000, expenseCents: 0},
        ], [])

        expect(sums.map(sum => sum.name)).toEqual(['Ausrüstung', 'Beiträge'])
        expect(sums[0]).toMatchObject({incomeCents: 5000, expenseCents: 90000})
        expect(sums[0]?.parts.map(part => part.name)).toEqual(['Helme', 'Stiefel'])
        expect(sums[1]?.parts).toEqual([])
    })

    it('names a parent nothing was booked on directly from the station categories', () => {
        const sums = rollUpCategories(
            [{categoryId: 3, parentId: 2, name: 'Stiefel', incomeCents: 0, expenseCents: 30000}],
            [createFinanceCategory({id: 2, name: 'Ausrüstung'})],
        )

        expect(sums).toHaveLength(1)
        expect(sums[0]).toMatchObject({id: 2, name: 'Ausrüstung', expenseCents: 30000})
    })
})
