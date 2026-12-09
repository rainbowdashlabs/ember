/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {
    CategoryDirection,
    ClaimDirection,
    StatementAction,
    StatementFileFormat,
    StatementOutcome,
    StatementStatus,
    type FinanceFund,
    type FinanceStatementLineView,
    type FinanceStatementView,
    type StatementClaim,
} from '@/api/generated/schema'
import {createFinanceCategory, createFinanceFund} from '@/test/mocks/factories'
import StatementView from './StatementView.vue'

const api = vi.hoisted(() => ({
    undoPartnerClaimPayment: vi.fn(async () => {}),
    listFunds: vi.fn(async (): Promise<FinanceFund[]> => []),
    listCategories: vi.fn(),
}))

const ledger = vi.hoisted(() => ({
    statement: vi.fn(),
    confirmStatement: vi.fn(),
    removeStatement: vi.fn(async () => {}),
    undoDuesPayment: vi.fn(async () => {}),
}))

vi.mock('@/api/ledger', async original => ({...await original<typeof import('@/api/ledger')>(), ledgerEndpoints: vi.fn(() => ledger), ownLedger: ledger}))
vi.mock('@/api/finance', () => api)
vi.mock('vue-router', async original => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: {id: '3'}}),
    useRouter: () => ({push: vi.fn()}),
}))

const GEAR = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
const DUES = createFinanceCategory({id: 5, name: 'Spenden', direction: CategoryDirection.INCOME})

function line(id: number, amountCents: number, action: StatementAction, parts: Partial<NonNullable<FinanceStatementLineView['suggestion']>> = {},
    outcome: StatementOutcome | null = null): FinanceStatementLineView {
    return {
        line: {
            id, statementId: 3, accountId: 1, position: id, bookedOn: '2026-03-01', amountCents, purpose: `Zweck ${id}`, counterpartyName: `Name ${id}`,
            counterpartyIban: null, bankReference: '', fingerprint: '', outcome, bookingId: null, byReference: false,
        },
        suggestion: outcome ? null : {
            action, claimId: null, claimLabel: null, bookingId: null, bookingYear: null, bookingNumber: null, categoryId: null,
            counterpartyId: null, memberId: null, counterpartyName: `Name ${id}`, byReference: false, fundId: null, ...parts,
        },
        claimId: null,
        duesEntryId: null,
        invoiceId: null,
    }
}

function statement(lines: FinanceStatementLineView[], status: StatementStatus = StatementStatus.OPEN, knownLines = 0,
    openClaims: StatementClaim[] = []): FinanceStatementView {
    return {
        statement: {
            id: 3, stationId: 'station', accountId: 1, fileName: 'auszug.xml', format: StatementFileFormat.CAMT053, status, knownLines,
            createdBy: null, createdAt: '2026-03-02T10:00:00Z', completedAt: null,
        },
        lines,
        openClaims,
    }
}

function claim(claimId: number, direction: ClaimDirection, openCents: number, parts: Partial<StatementClaim> = {}): StatementClaim {
    return {
        claimId, invoiceId: null, duesEntryId: claimId, direction, label: 'Mitgliedsbeitrag 2026', partyName: 'Paul Becker', reference: 'B7K3F9Q',
        openCents, dueOn: '2026-03-31', ...parts,
    }
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function page(loaded: FinanceStatementView): Promise<VueWrapper> {
    ledger.statement.mockResolvedValue(loaded)
    view = await mountSuspended(StatementView)
    await flushPromises()
    return view
}

/** The review of a statement: suggestions to start from, a choice still lacking something, and confirming all at once. */
describe('StatementView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listFunds.mockResolvedValue([createFinanceFund({id: 30, name: 'Girokonto'})])
        api.listCategories.mockResolvedValue([GEAR, DUES])
    })

    it('starts every open line from its suggestion and confirms only the complete ones', async () => {
        const loaded = statement([
            line(1, -1190, StatementAction.SETTLE, {claimId: 8}),
            line(2, -500, StatementAction.BOOK),
            line(3, 2500, StatementAction.LINK, {bookingId: 40, bookingYear: 2026, bookingNumber: 7}),
            line(4, -300, StatementAction.BOOK, {}, StatementOutcome.IGNORED),
        ], StatementStatus.OPEN, 0, [claim(8, ClaimDirection.PAYABLE, 1190, {invoiceId: 8, duesEntryId: null, label: 'RE-1', partyName: 'Ausstatter'})])
        const wrapper = await page(loaded)
        ledger.confirmStatement.mockResolvedValue(statement(loaded.lines, StatementStatus.OPEN))

        expect(wrapper.find('[data-testid="finance-statement-incomplete-2"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-statement-link-3"]').text()).toContain('2026-7')
        expect(wrapper.get('[data-testid="finance-statement-outcome-4"]').text()).toBe('Ausgelassen')
        expect(wrapper.get('[data-testid="finance-statement-confirm"]').text()).toContain('2')

        await wrapper.get('[data-testid="finance-statement-category-2"]').setValue('2')
        await wrapper.get('[data-testid="finance-statement-confirm"]').trigger('click')
        await flushPromises()

        const decisions = ledger.confirmStatement.mock.calls[0]?.[1] ?? []
        expect(decisions.map((decision: {lineId: number}) => decision.lineId)).toEqual([1, 2, 3])
        expect(decisions[1]).toMatchObject({action: StatementAction.BOOK, categoryId: 2})
    })

    it('pays a claim suggested for an income line, offering only claims coming in with at least its amount left', async () => {
        const loaded = statement([line(1, 4000, StatementAction.SETTLE, {claimId: 12, memberId: 7, counterpartyName: 'Paul Becker'})], StatementStatus.OPEN, 0, [
            claim(12, ClaimDirection.RECEIVABLE, 4000),
            claim(13, ClaimDirection.RECEIVABLE, 1000),
            claim(14, ClaimDirection.PAYABLE, 6000, {invoiceId: 14, duesEntryId: null}),
        ])
        const wrapper = await page(loaded)
        ledger.confirmStatement.mockResolvedValue(statement(loaded.lines, StatementStatus.OPEN))

        const options = wrapper.findAll('[data-testid="finance-statement-claim-1"] option').map(option => option.attributes('value'))
        expect(options).toEqual(['', '12'])
        await wrapper.get('[data-testid="finance-statement-confirm"]').trigger('click')
        await flushPromises()

        expect(ledger.confirmStatement.mock.calls[0]?.[1]).toEqual([expect.objectContaining({lineId: 1, action: StatementAction.SETTLE, claimId: 12})])
    })

    it('offers a claim to one line at a time and takes the open claims of every answer', async () => {
        const loaded = statement([
            line(1, 2000, StatementAction.SETTLE, {claimId: 12}),
            line(2, 2000, StatementAction.BOOK, {categoryId: 5}),
        ], StatementStatus.OPEN, 0, [claim(12, ClaimDirection.RECEIVABLE, 4000), claim(13, ClaimDirection.RECEIVABLE, 3000)])
        const wrapper = await page(loaded)

        await wrapper.get('[data-testid="finance-statement-action-2"]').setValue('SETTLE')
        const offered = wrapper.findAll('[data-testid="finance-statement-claim-2"] option').map(option => option.attributes('value'))
        expect(offered).toEqual(['', '13'])

        ledger.confirmStatement.mockResolvedValue(statement([line(1, 2000, StatementAction.SETTLE, {}, StatementOutcome.SETTLED),
            line(2, 2000, StatementAction.BOOK, {categoryId: 5})], StatementStatus.OPEN, 0, [claim(13, ClaimDirection.RECEIVABLE, 3000)]))
        await wrapper.get('[data-testid="finance-statement-confirm"]').trigger('click')
        await flushPromises()
        await wrapper.get('[data-testid="finance-statement-action-2"]').setValue('SETTLE')

        expect(wrapper.findAll('[data-testid="finance-statement-claim-2"] option').map(option => option.attributes('value'))).toEqual(['', '13'])
        expect(wrapper.text()).not.toContain('offen 20,00')
    })

    it('offers no fund on an account with one fund', async () => {
        const wrapper = await page(statement([line(1, -500, StatementAction.BOOK, {categoryId: 2})]))

        expect(wrapper.find('[data-testid="finance-statement-fund-1"]').exists()).toBe(false)
    })

    it('books a line of an account with two funds on the fund it starts from or the one chosen', async () => {
        api.listFunds.mockResolvedValue([createFinanceFund({id: 31, name: 'Förderverein'}), createFinanceFund({id: 32, name: 'Jugend'})])
        const loaded = statement([line(1, -500, StatementAction.BOOK, {categoryId: 2, fundId: 32}), line(2, -300, StatementAction.BOOK, {categoryId: 2})])
        const wrapper = await page(loaded)
        ledger.confirmStatement.mockResolvedValue(statement(loaded.lines, StatementStatus.OPEN))

        expect((wrapper.get('[data-testid="finance-statement-fund-1"]').element as HTMLSelectElement).value).toBe('32')
        await wrapper.get('[data-testid="finance-statement-fund-2"]').setValue('32')
        await wrapper.get('[data-testid="finance-statement-confirm"]').trigger('click')
        await flushPromises()

        const decisions = ledger.confirmStatement.mock.calls[0]?.[1] ?? []
        expect(decisions.map((decision: {fundId: number | null}) => decision.fundId)).toEqual([32, 32])
    })

    it('shows a done statement without actions, and how many lines were read before', async () => {
        const wrapper = await page(statement([line(1, -500, StatementAction.BOOK, {}, StatementOutcome.BOOKED)], StatementStatus.DONE, 4))

        expect(wrapper.find('[data-testid="finance-statement-done"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-statement-confirm"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-statement-known"]').text()).toContain('4')
    })

    it('takes back a line that paid a partner station\'s copied dues, even one chosen by hand', async () => {
        const booked = line(5, 2000, StatementAction.SETTLE, {}, StatementOutcome.SETTLED)
        const copy = {...booked, line: {...booked.line, bookingId: 52}, claimId: 33}
        const wrapper = await page(statement([copy], StatementStatus.DONE, 0))
        ledger.statement.mockResolvedValue(statement([line(5, 2000, StatementAction.SETTLE, {claimId: 33})], StatementStatus.OPEN, 0))

        await wrapper.get('[data-testid="finance-statement-undo-5"]').trigger('click')
        await flushPromises()

        expect(api.undoPartnerClaimPayment).toHaveBeenCalledWith(1, 33, 52)
        expect(ledger.undoDuesPayment).not.toHaveBeenCalled()
    })

    it('marks a line booked by reference and takes its payment back, reading the statement again', async () => {
        const booked = line(4, 3000, StatementAction.SETTLE, {}, StatementOutcome.SETTLED)
        const byReference = {...booked, line: {...booked.line, bookingId: 41, byReference: true}, duesEntryId: 9}
        const wrapper = await page(statement([byReference], StatementStatus.DONE, 0))
        ledger.statement.mockResolvedValue(statement([line(4, 3000, StatementAction.SETTLE, {claimId: 9, byReference: true})], StatementStatus.OPEN, 0))

        expect(wrapper.get('[data-testid="finance-statement-by-reference-4"]').text()).toBe('Per Kürzel gebucht')
        await wrapper.get('[data-testid="finance-statement-undo-4"]').trigger('click')
        await flushPromises()

        expect(ledger.undoDuesPayment).toHaveBeenCalledWith(9, 41)
        expect(wrapper.find('[data-testid="finance-statement-undo-4"]').exists()).toBe(false)
    })
})
