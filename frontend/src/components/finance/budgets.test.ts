/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {BudgetInterval, CategoryDirection} from '@/api/generated/schema'
import {createBudgetView, createFinanceBudget, createFinanceCategory} from '@/test/mocks/factories'
import {budgetPeriodText, budgetSchedule, budgetState, budgetUsage, budgetTree, ownedTrees, partsExceedFrame, runningTotals, splitByState} from './budgets'

const t = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}}).global.t
const TODAY = '2026-06-15'

describe('budgetSchedule', () => {
    it('names the use-by date of a one-time budget', () => {
        expect(budgetSchedule(createFinanceBudget({endsOn: '2026-12-31'}), t)).toBe('bis 31.12.2026')
    })

    it('names the interval and the start of a recurring budget, and its end where it has one', () => {
        const monthly = createFinanceBudget({repeatInterval: BudgetInterval.MONTHLY, startsOn: '2026-01-01', endsOn: null})
        expect(budgetSchedule(monthly, t)).toBe('monatlich ab 01.01.2026')
        expect(budgetSchedule({...monthly, repeatInterval: BudgetInterval.HALF_YEARLY, endsOn: '2027-06-30'}, t))
            .toBe('halbjährlich ab 01.01.2026 bis 30.06.2027')
    })
})

describe('budgetState and budgetPeriodText', () => {
    it('shows the running period with its last day', () => {
        const view = createBudgetView({}, {period: {start: '2026-06-01', end: '2026-07-01'}})

        expect(budgetState(view, TODAY)).toBe('running')
        expect(budgetPeriodText(view, TODAY, t)).toBe('Aktuell 01.06.2026 bis 30.06.2026')
    })

    it('distinguishes a budget not started yet from one that has run out', () => {
        const upcoming = createBudgetView({startsOn: '2026-09-01'}, {period: null})
        const expired = createBudgetView({startsOn: '2025-01-01', endsOn: '2025-12-31'}, {period: null})

        expect(budgetPeriodText(upcoming, TODAY, t)).toBe('läuft noch nicht')
        expect(budgetPeriodText(expired, TODAY, t)).toBe('abgelaufen')
        expect(splitByState(budgetTree([upcoming, expired]), TODAY).expired.map(node => node.view)).toEqual([expired])
    })
})

describe('budgetTree and runningTotals', () => {
    const frame = createBudgetView({id: 1, categoryId: 2, amountCents: 250000}, {reservedCents: 60000, freeCents: 190000})
    const boots = createBudgetView({id: 2, categoryId: 2, parentId: 1, amountCents: 60000})
    const socks = createBudgetView({id: 3, categoryId: 2, parentId: 2, amountCents: 5000})
    const dues = createBudgetView({id: 4, categoryId: 1, amountCents: 300000})
    const later = createBudgetView({id: 5, categoryId: 2, amountCents: 99900}, {period: null})
    const categories = [createFinanceCategory({id: 1, direction: CategoryDirection.INCOME}), createFinanceCategory({id: 2})]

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
        expect(runningTotals(budgetTree([boots, dues]), categories)).toEqual({income: 300000, expense: 0})
    })

    it('sums the running top-level budgets by direction and never their parts', () => {
        expect(runningTotals(budgetTree([frame, boots, socks, dues, later]), categories)).toEqual({income: 300000, expense: 250000})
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
    const frame = {amountCents: 250000, startsOn: '2026-01-01', endsOn: '2026-12-31'}
    const spring = {amountCents: 150000, startsOn: '2026-01-01', endsOn: '2026-05-31'}

    it('lets parts through that fit the budget on every day they meet', () => {
        expect(partsExceedFrame(frame, [spring, {amountCents: 200000, startsOn: '2026-06-01', endsOn: null}])).toBe(false)
    })

    it('finds a day the running parts take more than the budget holds', () => {
        expect(partsExceedFrame(frame, [spring, {amountCents: 110000, startsOn: '2026-03-01', endsOn: '2026-03-31'}])).toBe(true)
    })

    it('ignores what a part takes on days its budget does not run', () => {
        expect(partsExceedFrame(frame, [{amountCents: 900000, startsOn: '2027-01-01', endsOn: null}])).toBe(false)
    })
})

describe('budgetUsage', () => {
    it('writes what an expense budget used and has left, and warns once it is overspent', () => {
        expect(budgetUsage(40000, 60000, false, t)).toEqual({text: 'verbraucht 400,00\u00a0€, übrig 600,00\u00a0€', warning: false})
        expect(budgetUsage(125000, -25000, false, t)?.warning).toBe(true)
    })

    it('writes what an income budget took in and has open, without a warning beyond its plan', () => {
        const usage = budgetUsage(130000, -30000, true, t)
        expect(usage?.text).toContain('eingegangen')
        expect(usage?.warning).toBe(false)
    })

    it('writes it with the keys it is given', () => {
        const keys = {spending: 'stationPages.cells.financeUsage', income: 'stationPages.cells.financeUsageIncome'}
        expect(budgetUsage(0, 100, true, t, keys)?.text).toContain('offen')
    })

    it('leaves out a use that is withheld', () => {
        expect(budgetUsage(null, null, false, t)).toBeNull()
    })
})
