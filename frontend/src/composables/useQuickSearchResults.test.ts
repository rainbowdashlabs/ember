/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {defineComponent, ref} from 'vue'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {SessionSummary} from '@/api/generated/schema'
import {useQuickSearchResults} from './useQuickSearchResults'

const listSessionSummaries = vi.fn()
const searchFinances = vi.fn()

vi.mock('@/api/attendance', () => ({
    listSessionSummaries: (...args: unknown[]) => listSessionSummaries(...args),
}))
vi.mock('@/api/events', () => ({listUpcomingOccurrences: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))
vi.mock('@/api/knowledgeBase', () => ({search: vi.fn(async () => [])}))
vi.mock('@/api/inventory', () => ({listInventories: vi.fn(async () => [])}))
vi.mock('@/api/financeSearch', () => ({
    searchFinances: (...args: unknown[]) => searchFinances(...args),
}))
vi.mock('@/composables/useStationNav', () => ({useStationNav: () => ({nodes: ref([])})}))
vi.mock('@/composables/useAdminNav', () => ({useAdminNav: () => ({nodes: ref([])})}))
vi.mock('@/composables/useClusterNav', () => ({useClusterNav: () => ({nodes: ref([])})}))

let readsAttendance = true
let attendanceOn = true
let financeOn = true

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        hasPermission: (permission: string) => permission !== 'ATTENDANCE_READ' || readsAttendance,
        isModuleEnabled: (module: string) => (module !== 'ATTENDANCE' || attendanceOn) && (module !== 'FINANCE' || financeOn),
    }),
}))

const SHEET: SessionSummary = {
    id: 41,
    templateId: 3,
    title: 'Dienstabend Atemschutz',
    startTime: '2026-11-10T17:00:00Z',
    endTime: '2026-11-10T19:00:00Z',
    createdAt: '2026-11-10T17:05:00Z',
    eventId: null,
    presentCount: 8,
    absentCount: 1,
    declinedCount: 0,
    unconfirmedCount: 0,
}

async function palette() {
    const query = ref('')
    let results!: ReturnType<typeof useQuickSearchResults>
    await mountSuspended(defineComponent({
        setup() {
            results = useQuickSearchResults(query, ref('station'))
            return () => null
        },
    }))
    return {query, results}
}

async function typed(query: {value: string}, text: string) {
    query.value = text
    await vi.advanceTimersByTimeAsync(300)
}

function attendanceSection(results: ReturnType<typeof useQuickSearchResults>) {
    return results.sections.value.find(section => section.key === 'attendance')
}

/**
 * Past attendance sheets are found from the palette by what was typed, never listed unasked, and
 * only for somebody who may read them on a station that keeps them.
 */
describe('the attendance section of the quick search', () => {
    beforeEach(() => {
        vi.useFakeTimers()
        readsAttendance = true
        attendanceOn = true
        listSessionSummaries.mockReset()
        listSessionSummaries.mockResolvedValue([SHEET])
        searchFinances.mockReset()
        searchFinances.mockResolvedValue([])
    })

    afterEach(() => {
        vi.useRealTimers()
    })

    it('names the sheets that match what was typed and opens one', async () => {
        const {query, results} = await palette()

        await typed(query, ' atemschutz ')

        expect(listSessionSummaries).toHaveBeenCalledWith({search: 'atemschutz', limit: 5})
        const item = attendanceSection(results)!.items[0]!
        expect(item.label).toBe('Dienstabend Atemschutz')
        expect(item.sublabel).toBe('10.11.2026')
        expect(item.to).toEqual({name: 'attendance-session', params: {id: 41}})
    })

    it('lists nothing before anything is typed', async () => {
        const {query, results} = await palette()

        await typed(query, '   ')

        expect(listSessionSummaries).not.toHaveBeenCalled()
        expect(attendanceSection(results)).toBeUndefined()
    })

    it('stays out of reach without the permission or the module', async () => {
        readsAttendance = false
        const withoutPermission = await palette()
        await typed(withoutPermission.query, 'atemschutz')
        expect(attendanceSection(withoutPermission.results)).toBeUndefined()

        readsAttendance = true
        attendanceOn = false
        const withoutModule = await palette()
        await typed(withoutModule.query, 'atemschutz')
        expect(attendanceSection(withoutModule.results)).toBeUndefined()

        expect(listSessionSummaries).not.toHaveBeenCalled()
    })
})

/**
 * The finances are found by invoice, payment reference, booking and receipt number once two characters
 * are typed, each hit opening where it belongs, and only on a station that keeps its finances in Ember.
 */
describe('the finance section of the quick search', () => {
    beforeEach(() => {
        vi.useFakeTimers()
        financeOn = true
        searchFinances.mockReset()
        searchFinances.mockResolvedValue([
            {kind: 'INVOICE', id: 7, reference: 'RE-4711', label: 'Lieferant', accountId: 3, fundId: null, year: null},
            {kind: 'BOOKING', id: 9, reference: '2026-0007', label: '', accountId: 3, fundId: null, year: 2026},
            {kind: 'DUES', id: 2, reference: 'B7K3F9Q', label: 'Lea', accountId: 3, fundId: null, year: null},
            {kind: 'PARTNER_DUES', id: 3, reference: 'ZL-77', label: '', accountId: 3, fundId: null, year: null},
            {kind: 'RECEIPT', id: 5, reference: 'SP-2026-0003', label: 'Lea', accountId: null, fundId: null, year: null},
        ])
    })

    afterEach(() => {
        vi.useRealTimers()
    })

    it('lists the hits with where each opens', async () => {
        const {query, results} = await palette()

        await typed(query, ' 2026 ')

        expect(searchFinances).toHaveBeenCalledWith('2026')
        const items = results.sections.value.find(section => section.key === 'finance')!.items
        expect(items.map(item => item.to)).toEqual([
            {name: 'finance-invoice', params: {id: 7}},
            {name: 'finance-account', params: {id: 3}, query: {booking: 9, year: 2026}},
            {name: 'finance-dues-plan', params: {id: 2}},
            {name: 'finance-account', params: {id: 3}},
            {name: 'finance-documents'},
        ])
        expect(items[0]!.label).toBe('RE-4711')
        expect(items[0]!.sublabel).toBe('Rechnung · Lieferant')
        expect(items[1]!.sublabel).toBe('Buchung')
    })

    it('opens the account at the fund for a reader of that fund only', async () => {
        searchFinances.mockResolvedValue([
            {kind: 'BOOKING', id: 9, reference: '2026-0009', label: '', accountId: 3, fundId: 4, year: 2026},
            {kind: 'PARTNER_DUES', id: 3, reference: 'ZL-77', label: '', accountId: 3, fundId: 4, year: null},
        ])
        const {query, results} = await palette()

        await typed(query, '2026')

        expect(results.sections.value.find(section => section.key === 'finance')!.items.map(item => item.to)).toEqual([
            {name: 'finance-account', params: {id: 3}, query: {booking: 9, year: 2026, fund: 4}},
            {name: 'finance-account', params: {id: 3}, query: {fund: 4}},
        ])
    })

    it('takes the kinds in turns, so many invoices leave room for a booking', async () => {
        const invoices = Array.from({length: 8}, (_, i) =>
            ({kind: 'INVOICE', id: i + 1, reference: `RE-${i}`, label: '', accountId: 3, fundId: null, year: null}))
        searchFinances.mockResolvedValue([
            ...invoices,
            {kind: 'BOOKING', id: 9, reference: '2026-0007', label: '', accountId: 3, fundId: null, year: 2026},
        ])
        const {query, results} = await palette()

        await typed(query, '2026')

        const items = results.sections.value.find(section => section.key === 'finance')!.items
        expect(items).toHaveLength(8)
        expect(items.map(item => item.label)).toContain('2026-0007')
    })

    it('keeps the answer to the newest search when an older one arrives late', async () => {
        let answerOld: (hits: unknown[]) => void = () => {}
        searchFinances
            .mockImplementationOnce(() => new Promise(resolve => { answerOld = resolve }))
            .mockResolvedValueOnce([
                {kind: 'INVOICE', id: 2, reference: 'RE-NEU', label: '', accountId: 3, fundId: null, year: null},
            ])
        const {query, results} = await palette()

        await typed(query, 'RE-A')
        await typed(query, 'RE-NEU')
        answerOld([{kind: 'INVOICE', id: 1, reference: 'RE-ALT', label: '', accountId: 3, fundId: null, year: null}])
        await vi.advanceTimersByTimeAsync(10)

        expect(results.sections.value.find(section => section.key === 'finance')!.items.map(item => item.label))
            .toEqual(['RE-NEU'])
    })

    it('asks nothing for one character or without the module', async () => {
        const {query, results} = await palette()

        await typed(query, 'R')
        expect(searchFinances).not.toHaveBeenCalled()

        financeOn = false
        await typed(query, 'RE-47')
        expect(searchFinances).not.toHaveBeenCalled()
        expect(results.sections.value.find(section => section.key === 'finance')).toBeUndefined()
    })
})
