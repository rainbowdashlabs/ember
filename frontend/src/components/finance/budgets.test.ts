/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {createBudgetSide, createBudgetView} from '@/test/mocks/factories'
import {balanceOf, budgetTree, budgetUsage, ownedTrees, partsExceedFrame, planTotals} from './budgets'

const t = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}}).global.t

describe('budgetTree and planTotals', () => {
    const frame = createBudgetView({id: 1, categoryId: 2, spendingCents: 250000, incomeCents: 80000})
    const boots = createBudgetView({id: 2, categoryId: 2, parentId: 1, spendingCents: 60000})
    const socks = createBudgetView({id: 3, categoryId: 2, parentId: 2, spendingCents: 5000})
    const dues = createBudgetView({id: 4, categoryId: 1, spendingCents: 0, incomeCents: 300000})

    it('puts every part below its budget, to any depth', () => {
        const tree = budgetTree([frame, boots, socks, dues])

        expect(tree.map(node => node.view.budget.id)).toEqual([1, 4])
        expect(tree[0]!.parts[0]!.view.budget.id).toBe(2)
        expect(tree[0]!.parts[0]!.parts[0]!.view.budget.id).toBe(3)
    })

    it('keeps a part whose budget is not seen at the top', () => {
        expect(budgetTree([boots]).map(node => node.view.budget.id)).toEqual([2])
    })

    it('never counts a part whose budget the reader does not see', () => {
        expect(planTotals(budgetTree([boots, dues]))).toEqual({spending: 0, income: 300000})
    })

    it('sums the top-level budgets per side and never their parts', () => {
        expect(planTotals(budgetTree([frame, boots, socks, dues]))).toEqual({spending: 250000, income: 380000})
    })
})

describe('balanceOf', () => {
    it('leaves the station to carry what its income does not cover', () => {
        expect(balanceOf({spending: 120000, income: 80000})).toBe(-40000)
        expect(balanceOf({spending: 0, income: 30000})).toBe(30000)
    })
})

describe('ownedTrees', () => {
    it('finds the topmost budgets the reader may split, at any depth, with what lies below', () => {
        const frame = createBudgetView({id: 1}, {maySplit: false})
        const owned = createBudgetView({id: 2, parentId: 1}, {maySplit: true})
        const ownedBelow = createBudgetView({id: 3, parentId: 2}, {maySplit: true})
        const other = createBudgetView({id: 4}, {maySplit: false})

        const trees = ownedTrees(budgetTree([frame, owned, ownedBelow, other]))

        expect(trees.map(node => node.view.budget.id)).toEqual([2])
        expect(trees[0]!.parts.map(node => node.view.budget.id)).toEqual([3])
    })
})

describe('partsExceedFrame', () => {
    const frame = {spendingCents: 120000, incomeCents: 80000}

    it('lets parts through that fit the budget on both sides', () => {
        expect(partsExceedFrame(frame, [{spendingCents: 70000, incomeCents: 80000}, {spendingCents: 50000, incomeCents: 0}])).toBe(false)
    })

    it('finds a side the parts take more of than the budget plans', () => {
        expect(partsExceedFrame(frame, [{spendingCents: 10000, incomeCents: 90000}])).toBe(true)
        expect(partsExceedFrame(frame, [{spendingCents: 130000, incomeCents: 0}])).toBe(true)
    })
})

describe('budgetUsage', () => {
    it('writes what was spent of the spending and warns once it is overspent', () => {
        expect(budgetUsage(createBudgetSide(100000, {usedCents: 40000, leftCents: 60000}), createBudgetSide(0), t))
            .toEqual([{side: 'spending', used: 40000, planned: 100000, ordered: 0, text: 'ausgegeben 400,00\u00a0€ von 1.000,00\u00a0€', warning: false}])
        expect(budgetUsage(createBudgetSide(100000, {usedCents: 125000, leftCents: -25000}), createBudgetSide(0), t)[0]?.warning).toBe(true)
    })

    it('writes what came in of the income, without a warning beyond its plan', () => {
        const lines = budgetUsage(createBudgetSide(0), createBudgetSide(100000, {usedCents: 130000, leftCents: -30000}), t)

        expect(lines.map(line => line.side)).toEqual(['income'])
        expect(lines[0]?.text).toContain('eingenommen')
        expect(lines[0]?.warning).toBe(false)
    })

    it('writes both sides of a budget planning both', () => {
        const lines = budgetUsage(createBudgetSide(120000, {usedCents: 70000}), createBudgetSide(80000, {usedCents: 50000}), t)

        expect(lines.map(line => line.side)).toEqual(['spending', 'income'])
    })

    it('measures a budget split into parts, whose use includes the parts, against its whole plan', () => {
        const frame = createBudgetSide(250000, {reservedCents: 65000, freeCents: 185000, usedCents: 200000, leftCents: 50000})
        const [line] = budgetUsage(frame, createBudgetSide(0), t)

        expect(line).toMatchObject({used: 200000, planned: 250000, warning: false})
        expect(line?.text).toBe('ausgegeben 2.000,00\u00a0€ von 2.500,00\u00a0€')
    })

    it('writes what is ordered beside what was spent and warns once both go beyond the plan', () => {
        const [line] = budgetUsage(createBudgetSide(100000, {usedCents: 40000, orderedCents: 30000, leftCents: 30000}), createBudgetSide(0), t)

        expect(line).toMatchObject({used: 40000, ordered: 30000, warning: false})
        expect(line?.text).toBe('ausgegeben 400,00\u00a0€ von 1.000,00\u00a0€, dazu 300,00\u00a0€ bestellt')
        const over = budgetUsage(createBudgetSide(100000, {usedCents: 40000, orderedCents: 70000, leftCents: -10000}), createBudgetSide(0), t)
        expect(over[0]?.warning).toBe(true)
    })

    it('shows a side with nothing but orders', () => {
        const lines = budgetUsage(createBudgetSide(0, {usedCents: 0, orderedCents: 5000, leftCents: -5000}), createBudgetSide(0), t)

        expect(lines.map(line => line.side)).toEqual(['spending'])
    })

    it('writes it with the keys it is given', () => {
        const keys = {spending: 'stationPages.cells.financeUsage', income: 'stationPages.cells.financeUsageIncome'}

        expect(budgetUsage(createBudgetSide(0), createBudgetSide(100, {usedCents: 0}), t, keys)[0]?.text).toContain('eingenommen')
    })

    it('leaves out a use that is withheld', () => {
        expect(budgetUsage(createBudgetSide(100, {usedCents: null}), createBudgetSide(0, {usedCents: null}), t)).toEqual([])
    })
})
