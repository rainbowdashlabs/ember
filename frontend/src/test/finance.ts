/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {vi} from 'vitest'
import {flushPromises, type ComponentMountingOptions, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {BudgetVisibility, type FinanceCategory, type FinanceSettingsResponse, type ReadableAccount, type PartnerBilling, type ReadableFund, type ReportableHolder} from '@/api/generated/schema'
import type {Component} from 'vue'

/** The finance settings a page reads when a test names none: a year starting in April 2026. */
export const FINANCE_SETTINGS: FinanceSettingsResponse = {
    yearStartMonth: 4,
    currentYear: 2026,
    currentStart: '2026-04-01',
    currentEnd: '2027-04-01',
    budgetVisibility: BudgetVisibility.ACCOUNT_READERS,
    addressFieldIds: [],
}

/**
 * The calls of `@/api/finance` nearly every finance page makes before it shows anything, answered with nothing to
 * show, together with the calls a test names. A test mocks the module with it and sets what its page reads:
 *
 * ```ts
 * const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({listDuesPlans: vi.fn()}))
 * vi.mock('@/api/finance', () => api)
 * ```
 *
 * @param calls the further calls of the module the page under test makes
 */
export function financeApiMock<T extends object>(calls: T = {} as T) {
    return {
        listReadableAccounts: vi.fn(async (): Promise<ReadableAccount[]> => []),
        listMyFunds: vi.fn(async (): Promise<ReadableFund[]> => []),
        listCategories: vi.fn(async (): Promise<FinanceCategory[]> => []),
        getFinanceSettings: vi.fn(async (): Promise<FinanceSettingsResponse> => ({...FINANCE_SETTINGS})),
        listReportableHolders: vi.fn(async (): Promise<ReportableHolder[]> => []),
        listPartnerBillings: vi.fn(async (): Promise<PartnerBilling[]> => []),
        ...calls,
    }
}

/**
 * Mounts a finance page the way its users see it once it has loaded: dialogs open in place rather than in a layer,
 * and every answer the page waited for has arrived.
 *
 * @param page    the page or panel
 * @param options further mounting options, such as props or more stubs
 */
export async function mountFinancePage(page: Component, options: ComponentMountingOptions<Component> = {}): Promise<VueWrapper> {
    const wrapper = await mountSuspended(page, {
        ...options,
        global: {...options.global, stubs: {Modal: {template: '<div><slot/></div>'}, ...options.global?.stubs}},
    })
    await flushPromises()
    return wrapper as VueWrapper
}
