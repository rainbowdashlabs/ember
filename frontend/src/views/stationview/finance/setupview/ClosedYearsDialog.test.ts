/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {FinanceClosedYear} from '@/api/generated/schema'
import {createFinanceAccount} from '@/test/mocks/factories'
import ClosedYearsDialog from './ClosedYearsDialog.vue'

const api = vi.hoisted(() => ({
    listClosedYears: vi.fn(),
    reopenYear: vi.fn(async () => {}),
}))

vi.mock('@/api/finance', () => api)

const YEARS: FinanceClosedYear[] = [
    {year: 2025, start: '2025-01-01', end: '2026-01-01', closedAt: '2026-01-15T10:00:00Z', closedBy: 'Kai Kasse', latest: true},
    {year: 2024, start: '2024-01-01', end: '2025-01-01', closedAt: '2025-01-20T10:00:00Z', closedBy: null, latest: false},
]

/** The closed years of an account on its setup page: who closed them, and reopening the latest. */
describe('ClosedYearsDialog', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listClosedYears.mockResolvedValue(YEARS)
    })

    it('lists the closed years without amounts and reopens only the latest', async () => {
        const view = await mountSuspended(ClosedYearsDialog, {
            props: {modelValue: true, account: createFinanceAccount({id: 5, name: 'Kasse'})},
            global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
        })
        await flushPromises()

        expect(api.listClosedYears).toHaveBeenCalledWith(5)
        expect(view.get('[data-testid="finance-closed-year-2025"]').text()).toContain('Kai Kasse')
        expect(view.get('[data-testid="finance-closed-year-2024"]').text()).toContain('unbekannt')
        expect(view.find('[data-testid="finance-closed-year-reopen-2024"]').exists()).toBe(false)

        await view.get('[data-testid="finance-closed-year-reopen-2025"]').trigger('click')
        await view.get('[data-testid="finance-year-reason"]').setValue('Beleg vergessen')
        await view.get('[data-testid="finance-year-reopen-submit"]').trigger('click')
        await flushPromises()

        expect(api.reopenYear).toHaveBeenCalledWith(5, 2025, 'Beleg vergessen')
        expect(api.listClosedYears).toHaveBeenCalledTimes(2)
    })
})
