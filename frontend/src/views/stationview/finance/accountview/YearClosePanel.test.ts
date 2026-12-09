/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {FinanceYearState} from '@/api/generated/schema'
import YearClosePanel from './YearClosePanel.vue'
import CloseYearDialog from './CloseYearDialog.vue'

const api = vi.hoisted(() => ({
    closeYear: vi.fn(),
    reopenYear: vi.fn(),
    getHolderReport: vi.fn(async () => new Blob(['%PDF'])),
}))

vi.mock('@/util/saveBlob', () => ({saveBlob: vi.fn(async () => undefined)}))

vi.mock('@/api/finance', () => api)

const READY: FinanceYearState = {
    year: 2025, start: '2025-01-01', end: '2026-01-01', over: true, closed: false, closedAt: null, closedBy: null,
    countedCents: null, closingCents: 15000, inboxInvoices: 0, earlierOpenYear: null, laterClosed: false, reopenings: [],
}

function panel(state: FinanceYearState, keepsBooks: boolean, managesFinances = false, onChanged = vi.fn()) {
    return mountSuspended(YearClosePanel, {
        props: {accountId: 3, accountName: 'Kasse', state, year: state.year, keepsBooks, managesFinances, onChanged},
    })
}

/** The close of a year: what keeps it open, who closes and reopens it, and the closing itself. */
describe('YearClosePanel', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('lets a bookkeeper close a year that is ready, and a reader only download the report', async () => {
        const keeper = await panel(READY, true)
        const reader = await panel(READY, false)

        expect(keeper.find('[data-testid="finance-year-ready"]').exists()).toBe(true)
        expect(keeper.get('[data-testid="finance-year-close-open"]').attributes('disabled')).toBeUndefined()
        expect(reader.find('[data-testid="finance-year-close-open"]').exists()).toBe(false)
        expect(reader.find('[data-testid="finance-year-report"]').exists()).toBe(true)
        expect(reader.find('[data-testid="finance-year-archive"]').exists()).toBe(true)
    })

    it('offers a reader of one fund only the reports, without the account\'s year', async () => {
        const view = await mountSuspended(YearClosePanel, {
            props: {accountId: 3, accountName: 'Kasse', state: null, year: 2025, keepsBooks: false, managesFinances: true, onChanged: vi.fn()},
        })

        expect(view.text()).toContain('Jahresbericht 2025')
        expect(view.find('[data-testid="finance-year-report"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-year-archive"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-year-closed"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-year-ready"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-year-reopen-open"]').exists()).toBe(false)
    })

    it('offers the holder\'s report where the reader reads all it holds', async () => {
        const without = await panel(READY, false)
        expect(without.find('[data-testid="finance-year-holder-report"]').exists()).toBe(false)

        const view = await mountSuspended(YearClosePanel, {
            props: {accountId: 3, accountName: 'Kasse', state: READY, year: 2025, keepsBooks: false, managesFinances: false, onChanged: vi.fn(),
                holder: {id: 7, name: 'Förderverein'}},
        })
        await view.get('[data-testid="finance-year-holder-report"]').trigger('click')
        await flushPromises()

        expect(view.get('[data-testid="finance-year-holder-report"]').text()).toContain('Förderverein')
        expect(api.getHolderReport).toHaveBeenCalledWith(7, 2025)
    })

    it('shows what keeps a year open, and keeps the close from being started', async () => {
        const view = await panel({...READY, earlierOpenYear: 2024, inboxInvoices: 2}, true)

        const blockers = view.get('[data-testid="finance-year-blockers"]').text()
        expect(blockers).toContain('2024')
        expect(blockers).toContain('(2)')
        expect(view.get('[data-testid="finance-year-close-open"]').attributes('disabled')).toBeDefined()
    })

    it('offers reopening the latest closed year to whoever sets up the finances, and shows the record', async () => {
        const closed = {
            ...READY, closed: true, closedAt: '2026-01-15T10:00:00Z', closedBy: 'Kai Kasse', countedCents: 15000,
            reopenings: [{closedAt: '2026-01-10T10:00:00Z', closedBy: 'Kai Kasse', reopenedAt: '2026-01-12T10:00:00Z', reopenedBy: 'Ida Admin', reason: 'Beleg vergessen'}],
        }
        const manager = await panel(closed, false, true)
        const earlier = await panel({...closed, laterClosed: true}, false, true)

        expect(manager.get('[data-testid="finance-year-closed"]').text()).toContain('Kai Kasse')
        expect(manager.find('[data-testid="finance-year-reopen-open"]').exists()).toBe(true)
        expect(manager.get('[data-testid="finance-year-reopenings"]').text()).toContain('Beleg vergessen')
        expect(earlier.find('[data-testid="finance-year-reopen-open"]').exists()).toBe(false)
    })

    it('hides the balance the bookings show until a count was refused for not matching it', async () => {
        api.closeYear.mockRejectedValueOnce({isAxiosError: true, response: {status: 409, data: {code: 'FI-124'}}})
        api.closeYear.mockResolvedValueOnce({...READY, closed: true})
        const onClosed = vi.fn()
        const view = await mountFinancePage(CloseYearDialog, {
            props: {modelValue: true, accountId: 3, state: READY, onClosed},
        })
        const submit = () => view.get('[data-testid="finance-year-close-submit"]')

        expect(view.find('[data-testid="finance-year-ledger"]').exists()).toBe(false)
        await view.get('[data-testid="finance-year-counted"]').setValue('149,99')
        expect(submit().attributes('disabled')).toBeUndefined()
        expect(view.text()).not.toContain('150,00')
        await submit().trigger('click')
        await flushPromises()

        expect(api.closeYear).toHaveBeenCalledWith(3, 2025, 14999)
        expect(onClosed).not.toHaveBeenCalled()
        expect(view.get('[data-testid="finance-year-ledger"]').text()).toContain('150,00')

        await view.get('[data-testid="finance-year-counted"]').setValue('150,00')
        await submit().trigger('click')
        await flushPromises()

        expect(api.closeYear).toHaveBeenLastCalledWith(3, 2025, 15000)
        expect(onClosed).toHaveBeenCalled()
    })
})
