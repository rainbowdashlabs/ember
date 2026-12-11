/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {createBudgetSide, createBudgetView} from '@/test/mocks/factories'
import {budgetTree} from './budgets'
import {deviationRows, deviationTotals, sideDeviation} from './budgetDeviation'

describe('sideDeviation', () => {
    it('counts less spending and more income as going better than planned', () => {
        expect(sideDeviation(createBudgetSide(120000, {usedCents: 135000}), 'spending')).toEqual({planned: 120000, actual: 135000, deviation: -15000})
        expect(sideDeviation(createBudgetSide(50000, {usedCents: 80000}), 'income')).toEqual({planned: 50000, actual: 80000, deviation: 30000})
    })

    it('leaves Ist and deviation open where the use is withheld', () => {
        expect(sideDeviation(createBudgetSide(100, {usedCents: null}), 'spending')).toEqual({planned: 100, actual: null, deviation: null})
    })
})

describe('deviationRows and deviationTotals', () => {
    const frame = createBudgetView({id: 1, spendingCents: 240000, incomeCents: 80000}, {
        spending: createBudgetSide(240000, {usedCents: 210000}), income: createBudgetSide(80000, {usedCents: 70000}),
    })
    const camp = createBudgetView({id: 2, parentId: 1, spendingCents: 120000, incomeCents: 80000}, {
        spending: createBudgetSide(120000, {usedCents: 135000}), income: createBudgetSide(80000, {usedCents: 70000}),
    })
    const donations = createBudgetView({id: 3, spendingCents: 0, incomeCents: 50000}, {
        spending: createBudgetSide(0), income: createBudgetSide(50000, {usedCents: 80000}),
    })

    it('lists every budget followed by its parts, with its depth', () => {
        expect(deviationRows(budgetTree([frame, camp, donations])).map(row => [row.node.view.budget.id, row.depth])).toEqual([[1, 0], [2, 1], [3, 0]])
    })

    it('sums the top-level budgets only, since their use includes their parts', () => {
        const totals = deviationTotals(deviationRows(budgetTree([frame, camp, donations])))

        expect(totals.spending).toEqual({planned: 240000, actual: 210000, deviation: 30000})
        expect(totals.income).toEqual({planned: 130000, actual: 150000, deviation: 20000})
    })

    it('never counts a part whose budget the reader does not see, as the plan does', () => {
        const totals = deviationTotals(deviationRows(budgetTree([camp, donations])))

        expect(totals.spending.planned).toBe(0)
        expect(totals.income.planned).toBe(50000)
    })

    it('leaves the sum open where a use is withheld', () => {
        const hidden = createBudgetView({id: 4}, {spending: createBudgetSide(100, {usedCents: null})})

        expect(deviationTotals(deviationRows(budgetTree([frame, hidden]))).spending.actual).toBeNull()
    })
})
