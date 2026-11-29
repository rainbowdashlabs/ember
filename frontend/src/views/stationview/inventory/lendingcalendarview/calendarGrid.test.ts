/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {BlockScope, type CalendarBar, type CalendarBlock, type LendingStatus} from '@/api/generated/schema'
import {barsOf, clashDays, columnsOf, daysFrom, dragSpan, placeBars, rowBlocks} from './calendarGrid'

const DAYS = daysFrom('2030-06-01', 7)

function bar(requestId: number, from: string, to: string, quantity = 1, status: LendingStatus = 'APPROVED', artId: number | null = null): CalendarBar {
    return {requestId, inventoryId: 1, artId, partner: 'Nord', quantity, status, overdue: false, from, to}
}

/** How the calendar lays requests and blocks onto its days. */
describe('calendarGrid', () => {
    it('clips a span to the window and leaves out what lies outside', () => {
        expect(columnsOf('2030-05-28', '2030-06-02', DAYS)).toEqual({start: 1, end: 2})
        expect(columnsOf('2030-06-03', '2030-06-20', DAYS)).toEqual({start: 3, end: 7})
        expect(columnsOf('2030-06-10', '2030-06-12', DAYS)).toBeNull()
    })

    it('puts overlapping bars in separate lanes and reuses a lane once it is free', () => {
        const placed = placeBars([bar(1, '2030-06-01', '2030-06-03'), bar(2, '2030-06-02', '2030-06-04'), bar(3, '2030-06-05', '2030-06-06')], DAYS)

        expect(placed.map(p => [p.bar.requestId, p.lane])).toEqual([[1, 0], [2, 1], [3, 0]])
    })

    it('marks the days where open and approved requests ask for more than there is', () => {
        const bars = [bar(1, '2030-06-01', '2030-06-02', 2), bar(2, '2030-06-02', '2030-06-03', 2, 'REQUESTED'), bar(3, '2030-06-02', '2030-06-02', 5, 'RETURNED'),
            bar(4, '2030-06-05', '2030-06-05', 3, 'LENT'), bar(5, '2030-06-05', '2030-06-05', 1, 'REQUESTED')]

        expect([...clashDays(bars, {inventoryId: 1, artId: null, pieceCount: 3}, DAYS)]).toEqual(['2030-06-02', '2030-06-05'])
    })

    it('marks a product row where one of its kinds asks for more than the kind holds', () => {
        const bars = [bar(1, '2030-06-03', '2030-06-03', 3, 'REQUESTED', 5)]
        const kinds = [{inventoryId: 1, artId: 5, pieceCount: 2}, {inventoryId: 1, artId: 6, pieceCount: 10}]

        expect([...clashDays(bars, {inventoryId: 1, artId: null, pieceCount: 12}, DAYS)]).toEqual([])
        expect([...clashDays(bars, {inventoryId: 1, artId: null, pieceCount: 12}, DAYS, kinds)]).toEqual(['2030-06-03'])
    })

    it('gives a kind row only its lines and a drag its days in order', () => {
        expect(barsOf([bar(1, '2030-06-01', '2030-06-01', 1, 'APPROVED', 5), bar(2, '2030-06-01', '2030-06-01')], {inventoryId: 1, artId: 5, pieceCount: 1}).map(b => b.requestId)).toEqual([1])
        expect(dragSpan('2030-06-05', '2030-06-02')).toEqual({from: '2030-06-02', to: '2030-06-05'})
    })

    it('takes a block whole or in part depending on the row', () => {
        const block = (id: number, scope: CalendarBlock['scope'], extra: Partial<CalendarBlock> = {}): CalendarBlock =>
            ({id, scope, inventoryId: 1, artId: null, pieces: [], quantity: null, from: '2030-06-01', to: '2030-06-01', reason: '', ...extra})
        const piece = (itemId: number, artId: number | null) => ({blockId: 6, itemId, artId, name: `S${itemId}`, internalId: null})
        const blocks = [
            block(1, BlockScope.STATION, {inventoryId: null}),
            block(2, BlockScope.PRODUCT),
            block(3, BlockScope.PRODUCT, {quantity: 4}),
            block(4, BlockScope.KIND, {artId: 5}),
            block(5, BlockScope.KIND, {artId: 5, quantity: 2}),
            block(6, BlockScope.PIECES, {pieces: [piece(10, 5), piece(11, 6), piece(12, null)]}),
            block(7, BlockScope.PRODUCT, {inventoryId: 2}),
        ]
        const kinds = [{inventoryId: 1, artId: 5, pieceCount: 3}, {inventoryId: 1, artId: 6, pieceCount: 2}]

        const product = rowBlocks(blocks, {inventoryId: 1, artId: null, pieceCount: 8}, kinds)
        expect(product.whole.map(entry => entry.id)).toEqual([1, 2])
        expect(product.partial.map(({block: entry, count}) => [entry.id, count])).toEqual([[3, 4], [4, 3], [5, 2], [6, 3]])

        const kind = rowBlocks(blocks, {inventoryId: 1, artId: 5, pieceCount: 3})
        expect(kind.whole.map(entry => entry.id)).toEqual([1, 2, 4])
        expect(kind.partial.map(({block: entry, count}) => [entry.id, count])).toEqual([[5, 2], [6, 1]])
    })

    it('takes no more than there is for a number above the stock', () => {
        const tooMany: CalendarBlock = {id: 1, scope: BlockScope.PRODUCT, inventoryId: 1, artId: null, pieces: [], quantity: 10,
            from: '2030-06-02', to: '2030-06-02', reason: ''}
        const kindTooMany: CalendarBlock = {...tooMany, id: 2, scope: BlockScope.KIND, artId: 5, quantity: 9}
        const row = {inventoryId: 1, artId: null, pieceCount: 8}
        const kinds = [{inventoryId: 1, artId: 5, pieceCount: 3}]
        expect(rowBlocks([tooMany, kindTooMany], row, kinds).partial.map(({count}) => count)).toEqual([8, 3])
        expect(rowBlocks([kindTooMany], kinds[0]!).partial.map(({count}) => count)).toEqual([3])
        expect([...clashDays([], row, DAYS, [], [tooMany])]).toEqual([])
    })

    it('counts a number held back towards the days asking for too much', () => {
        const held: CalendarBlock = {id: 1, scope: BlockScope.PRODUCT, inventoryId: 1, artId: null, pieces: [], quantity: 2,
            from: '2030-06-02', to: '2030-06-02', reason: ''}
        const bars = [bar(1, '2030-06-01', '2030-06-02', 2)]
        expect([...clashDays(bars, {inventoryId: 1, artId: null, pieceCount: 3}, DAYS, [], [held])]).toEqual(['2030-06-02'])
    })
})
