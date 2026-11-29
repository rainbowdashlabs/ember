/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {BlockScope, type CalendarBar, type CalendarBlock} from '@/api/generated/schema'
import {shiftIsoDate} from '@/util/format'
import {assignLanes} from '@/util/calendarLanes'

/** How many days the calendar shows at once: four weeks. */
export const CALENDAR_DAYS = 28

/** What a row of the calendar stands for: a product, or one of its kinds. */
export interface RowRef {
    inventoryId: number
    artId: number | null
    pieceCount: number
}

/** A bar laid out on a row: its columns and the lane it takes so bars never overlap. */
export interface PlacedBar {
    bar: CalendarBar
    start: number
    end: number
    lane: number
}

/** The days a window holds, as ISO dates. */
export function daysFrom(first: string, count = CALENDAR_DAYS): string[] {
    return Array.from({length: count}, (_, index) => shiftIsoDate(first, index))
}

/** The columns, counted from one, a span of days takes in the window, or null where it lies outside. */
export function columnsOf(from: string, to: string, days: readonly string[]): {start: number; end: number} | null {
    const first = days[0]
    const last = days.at(-1)
    if (!first || !last || to < first || from > last) return null
    const start = from <= first ? 1 : days.indexOf(from) + 1
    const end = to >= last ? days.length : days.indexOf(to) + 1
    return {start, end}
}

/** The bars of a row: a product's row takes every line of it, a kind's row the lines of that kind. */
export function barsOf(bars: readonly CalendarBar[], row: RowRef): CalendarBar[] {
    return bars.filter(bar => bar.inventoryId === row.inventoryId && (row.artId === null || bar.artId === row.artId))
}

/** Anything drawn as a bar on a row, laid out on its columns and lane. */
export interface PlacedSpan<T> {
    item: T
    start: number
    end: number
    lane: number
}

/** Spans of days placed in lanes, each in the first lane free over its days, the earliest first. */
export function placeSpans<T extends {from: string; to: string}>(items: readonly T[], days: readonly string[]): PlacedSpan<T>[] {
    const shown = [...items]
        .sort((a, b) => a.from.localeCompare(b.from))
        .flatMap(item => {
            const columns = columnsOf(item.from, item.to, days)
            return columns ? [{item, ...columns}] : []
        })
    const lanes = assignLanes(shown)
    return shown.map((placed, index) => ({...placed, lane: lanes[index]!}))
}

/** The bars of a row placed in lanes, each bar in the first lane free over its days. */
export function placeBars(bars: readonly CalendarBar[], days: readonly string[]): PlacedBar[] {
    return placeSpans(bars, days).map(({item, ...placed}) => ({bar: item, ...placed}))
}

/** The statuses that hold pieces on a day: asked for, agreed, or out. */
const HOLDING: ReadonlySet<string> = new Set(['REQUESTED', 'APPROVED', 'LENT'])

/**
 * The days on which what is asked for, agreed or out, together with what blocks of part of the row hold
 * back, exceeds the pieces of the row, summed per day. A product's row also takes every day one of its
 * kinds asks for more than that kind holds, so a kind's shortage shows while its row is folded away.
 */
export function clashDays(
    bars: readonly CalendarBar[],
    row: RowRef,
    days: readonly string[],
    kinds: readonly RowRef[] = [],
    blocks: readonly CalendarBlock[] = [],
): Set<string> {
    const clashes = new Set<string>()
    const partial = rowBlocks(blocks, row, kinds).partial
    for (const day of days) {
        const held = barsOf(bars, row)
            .filter(bar => HOLDING.has(bar.status) && bar.from <= day && bar.to >= day)
            .reduce((sum, bar) => sum + bar.quantity, 0)
        const blocked = partial
            .filter(({block}) => block.from <= day && block.to >= day)
            .reduce((sum, {count}) => sum + count, 0)
        if (held + blocked > row.pieceCount) clashes.add(day)
    }
    for (const kind of kinds) for (const day of clashDays(bars, kind, days, [], blocks)) clashes.add(day)
    return clashes
}

/** A block that holds back part of a row, with how many of the row's pieces it takes. */
export interface PartialBlock {
    block: CalendarBlock
    count: number
    from: string
    to: string
}

/** The blocks of a row: those taking all of it, hatched, and those taking part of it, drawn as bars. */
export interface RowBlocks {
    whole: CalendarBlock[]
    partial: PartialBlock[]
}

/**
 * The blocks of a row. A block of the station, of the product, or of the row's own kind takes all of the
 * row, unless it holds back a number. A number, a kind on its product's row, and chosen pieces take part of
 * it: a kind on its product as many pieces as the kind has, chosen pieces those of the row. A number never
 * takes more than there is, as the backend counts it. A block of another product, or of another kind on a
 * kind's row, is not drawn.
 *
 * @param kinds the kinds of a product's row, for how many pieces a kind block takes of it
 */
export function rowBlocks(blocks: readonly CalendarBlock[], row: RowRef, kinds: readonly RowRef[] = []): RowBlocks {
    const result: RowBlocks = {whole: [], partial: []}
    for (const block of blocks) {
        const part = partOf(block, row, kinds)
        if (part === 'whole') result.whole.push(block)
        else if (part > 0) result.partial.push({block, count: part, from: block.from, to: block.to})
    }
    return result
}

function partOf(block: CalendarBlock, row: RowRef, kinds: readonly RowRef[]): 'whole' | number {
    if (block.scope === BlockScope.STATION) return 'whole'
    if (block.inventoryId !== row.inventoryId) return 0
    if (block.scope === BlockScope.PRODUCT) {
        if (block.quantity == null) return 'whole'
        return row.artId === null ? Math.min(block.quantity, row.pieceCount) : 0
    }
    if (block.scope === BlockScope.KIND) {
        if (row.artId === block.artId) return block.quantity == null ? 'whole' : Math.min(block.quantity, row.pieceCount)
        if (row.artId !== null) return 0
        const kindCount = kinds.find(kind => kind.artId === block.artId)?.pieceCount ?? 0
        return Math.min(block.quantity ?? kindCount, kindCount)
    }
    return block.pieces.filter(piece => row.artId === null || piece.artId === row.artId).length
}

/** The days a drag covered, in order whichever way it went. */
export function dragSpan(from: string, to: string): {from: string; to: string} {
    return from <= to ? {from, to} : {from: to, to: from}
}
