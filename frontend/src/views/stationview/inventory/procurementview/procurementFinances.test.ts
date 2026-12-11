/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {gearReimbursementLabel, procurementBudgetLabel} from './procurementFinances'

const t = (key: string) => key

describe('procurementBudgetLabel', () => {
    it('names a budget the reader reads by its own name and category, or by its category alone', () => {
        expect(procurementBudgetLabel({readable: true, budgetId: 7, name: 'Westen', categoryName: 'Ausrüstung', year: 2026}, t))
            .toBe('Westen (Ausrüstung)')
        expect(procurementBudgetLabel({readable: true, budgetId: 7, name: '', categoryName: 'Ausrüstung', year: 2026}, t))
            .toBe('Ausrüstung')
    })

    it('shows nobody else more than that one is chosen', () => {
        expect(procurementBudgetLabel({readable: false, budgetId: null, name: null, categoryName: null, year: null}, t))
            .toBe('procurement.budgetChosen')
    })
})

describe('gearReimbursementLabel', () => {
    it('lists who laid the money out, for what, its amount and the day it was paid', () => {
        expect(gearReimbursementLabel({id: 3, memberName: 'Rolf', description: 'Stiefel', amountCents: 4590, paidOn: null}))
            .toBe('Rolf · Stiefel · 45,90 €')
    })
})
