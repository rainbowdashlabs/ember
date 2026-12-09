/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {CategoryDirection} from '@/api/generated/schema'
import {createFinanceCategory} from '@/test/mocks/factories'
import {categoryChoices, categoryTree, labelledCategoryTree, parentChoices} from './categories'

const DUES = createFinanceCategory({id: 1, name: 'Beiträge'})
const YOUTH_DUES = createFinanceCategory({id: 2, name: 'Jugend', parentId: 1})
const GEAR = createFinanceCategory({id: 3, name: 'Ausrüstung'})
const BOOTS = createFinanceCategory({id: 4, name: 'Stiefel', parentId: 3})

describe('categoryTree', () => {
    it('puts each child right after its parent, whatever order they came in', () => {
        const tree = categoryTree([BOOTS, DUES, GEAR, YOUTH_DUES])

        expect(tree.map(node => [node.category.id, node.depth])).toEqual([[1, 0], [2, 1], [3, 0], [4, 1]])
        expect(tree.map(node => node.hasChildren)).toEqual([true, false, true, false])
    })

    it('keeps the children of an archived parent nested below it', () => {
        const tree = categoryTree([{...DUES, archived: true}, YOUTH_DUES])

        expect(tree.map(node => [node.category.id, node.depth])).toEqual([[1, 0], [2, 1]])
    })

    it('keeps a child whose parent is missing at the top', () => {
        expect(categoryTree([YOUTH_DUES]).map(node => node.depth)).toEqual([0])
    })
})

describe('parentChoices', () => {
    it('offers the top-level categories in use, never the category itself', () => {
        const archived = createFinanceCategory({id: 5, archived: true})

        expect(parentChoices([DUES, YOUTH_DUES, GEAR, archived], DUES).map(category => category.id)).toEqual([3])
        expect(parentChoices([DUES, YOUTH_DUES, GEAR]).map(category => category.id)).toEqual([1, 3])
    })

    it('keeps the current parent of a category even once it is archived', () => {
        const archivedDues = {...DUES, archived: true}

        expect(parentChoices([archivedDues, YOUTH_DUES, GEAR], YOUTH_DUES).map(category => category.id)).toEqual([1, 3])
        expect(parentChoices([archivedDues, YOUTH_DUES, GEAR], GEAR).map(category => category.id)).toEqual([])
    })
})

describe('labelledCategoryTree', () => {
    it('names a child after its parent and leaves archived ones out unless current', () => {
        const old = createFinanceCategory({id: 5, name: 'Alt', archived: true})

        expect(labelledCategoryTree([BOOTS, DUES, GEAR, old], null)).toEqual([
            {id: 1, label: 'Beiträge'},
            {id: 3, label: 'Ausrüstung'},
            {id: 4, label: 'Ausrüstung / Stiefel'},
        ])
        expect(labelledCategoryTree([DUES, old], 5).map(choice => choice.id)).toEqual([1, 5])
    })

    it('offers only the categories kept, still named after their parent', () => {
        expect(labelledCategoryTree([DUES, GEAR, BOOTS], null, category => category.id === 4)).toEqual([{id: 4, label: 'Ausrüstung / Stiefel'}])
    })
})

describe('categoryChoices', () => {
    it('offers the categories taking money the wanted way or both ways', () => {
        const income = createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})
        const expense = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
        const both = createFinanceCategory({id: 3, name: 'Fest', direction: CategoryDirection.BOTH})

        expect(categoryChoices([income, expense, both], CategoryDirection.INCOME, null).map(choice => choice.id)).toEqual([1, 3])
        expect(categoryChoices([income, expense, both], CategoryDirection.EXPENSE, null).map(choice => choice.id)).toEqual([2, 3])
    })
})
