/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {createBudget, removeBudget, updateBudget} from '@/api/finance'
import {createFederatedBudget, removeFederatedBudget, updateFederatedBudget} from '@/api/financeFederation'
import type {BudgetRequest, FinanceBudget} from '@/api/generated/schema'

/**
 * Where the budgets of a plan are kept: the station's own, or the ones a partner station shows this station.
 * The plan and its dialog are the same for both. The parts split off a partner's budget name no owners, because
 * the owners of a partner station's budget are people of that station.
 */
export interface BudgetStore {
    /** Whether owners can be named on the budgets kept here. */
    names: boolean
    create(request: BudgetRequest): Promise<FinanceBudget>
    update(budgetId: number, request: BudgetRequest): Promise<FinanceBudget>
    remove(budgetId: number): Promise<void>
}

/** The station's own budgets. */
export function localBudgetStore(): BudgetStore {
    return {
        names: true,
        create: request => createBudget(request),
        update: (budgetId, request) => updateBudget(budgetId, request),
        remove: budgetId => removeBudget(budgetId),
    }
}

/**
 * The budgets a partner station shows this station.
 *
 * @param stationUid the partner station keeping them
 */
export function partnerBudgetStore(stationUid: string): BudgetStore {
    return {
        names: false,
        create: request => createFederatedBudget(stationUid, request),
        update: (budgetId, request) => updateFederatedBudget(stationUid, budgetId, request),
        remove: budgetId => removeFederatedBudget(stationUid, budgetId),
    }
}
