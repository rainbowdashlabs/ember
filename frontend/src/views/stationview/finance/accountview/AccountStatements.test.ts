/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {StatementFileFormat, StatementStatus, type FinanceStatement} from '@/api/generated/schema'
import AccountStatements from './AccountStatements.vue'

const api = vi.hoisted(() => ({}))

const ledger = vi.hoisted(() => ({
    openStatements: vi.fn(),
    doneStatements: vi.fn(),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    vi.clearAllMocks()
})

function statement(id: number, status: StatementStatus, createdAt: string, completedAt: string | null = null): FinanceStatement {
    return {
        id, stationId: 'station', accountId: 4, fileName: `auszug-${id}.xml`, format: StatementFileFormat.CAMT053, status, knownLines: 0,
        createdBy: null, createdAt, completedAt,
    }
}

function done(from: number, count: number): FinanceStatement[] {
    return Array.from({length: count}, (_, index) => statement(from + index, StatementStatus.DONE, '2026-03-01T10:00:00Z', '2026-03-02T10:00:00Z'))
}

/** The statements of an account: those under review and the done ones, ten at a time. */
describe('AccountStatements', () => {
    it('lists the statements under review and the latest done ones, each dated, and loads more on request', async () => {
        ledger.openStatements.mockResolvedValue([statement(1, StatementStatus.OPEN, '2026-04-05T10:00:00Z')])
        ledger.doneStatements.mockResolvedValueOnce(done(10, 11)).mockResolvedValueOnce(done(30, 2))
        view = await mountFinancePage(AccountStatements, {props: {accountId: 4}})
        await flushPromises()

        expect(view.get('[data-testid="finance-open-statement-1"]').attributes('href')).toBe('/station/finance/statements/1')
        expect(view.get('[data-testid="finance-account-open-statements"]').text()).toContain('vom 05.04.2026')
        expect(view.findAll('[data-testid^="finance-done-statement-"]')).toHaveLength(10)
        expect(view.get('[data-testid="finance-account-done-statements"]').text()).toContain('vom 02.03.2026')
        expect(ledger.doneStatements).toHaveBeenCalledWith(4, 11, 0)

        await view.get('[data-testid="finance-done-statements-more"]').trigger('click')
        await flushPromises()

        expect(ledger.doneStatements).toHaveBeenLastCalledWith(4, 11, 10)
        expect(view.findAll('[data-testid^="finance-done-statement-"]')).toHaveLength(12)
        expect(view.find('[data-testid="finance-done-statements-more"]').exists()).toBe(false)
    })

    it('shows why more done statements could not be loaded', async () => {
        ledger.openStatements.mockResolvedValue([])
        ledger.doneStatements.mockResolvedValueOnce(done(10, 11)).mockRejectedValueOnce(new Error('offline'))
        view = await mountFinancePage(AccountStatements, {props: {accountId: 4}})
        await flushPromises()

        await view.get('[data-testid="finance-done-statements-more"]').trigger('click')
        await flushPromises()

        expect(view.find('[role="alert"]').exists()).toBe(true)
        expect(view.findAll('[data-testid^="finance-done-statement-"]')).toHaveLength(10)
    })

    it('shows nothing while the account has no statements', async () => {
        ledger.openStatements.mockResolvedValue([])
        ledger.doneStatements.mockResolvedValue([])
        view = await mountFinancePage(AccountStatements, {props: {accountId: 4}})
        await flushPromises()

        expect(view.find('[data-testid="finance-account-statements"]').exists()).toBe(false)
    })
})
