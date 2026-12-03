/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PaperEntry, Point, Request as PaperEntryRequest, SheetGaps, Written} from '@/api/generated/schema'
import {PICTURE_CENTRE, type LabelPoint} from '@/components/quiz/labelGeometry'

/**
 * What was written on a returned sheet, in the sheet's own terms, and the request it becomes.
 *
 * <p>Every question holds one {@link Written}, and each entry control fills only the part its kind
 * reads. A question left as it came, or emptied again, is unanswered and stays out of the request.
 */

/** What was written for each question, by its number on the sheet. */
export type WrittenAnswers = Record<number, Written>

/** A choice of a number in an entry select: the value it writes and what it shows. */
export type NumberOption = {value: number; label: string}

/** Whether a part of a written answer holds anything. */
function holds(value: unknown): boolean {
    if (value === null || value === undefined) return false
    if (typeof value === 'string') return value.trim() !== ''
    if (Array.isArray(value)) return value.some(holds)
    if (typeof value === 'object') return Object.values(value).some(holds)
    return true
}

/** Whether nothing was written for a question, so it counts as unanswered. */
export function isUnanswered(written: Written | undefined): boolean {
    return !written || !Object.values(written).some(holds)
}

/**
 * The request for a sheet: every answered question by its number, and the person who wrote it where
 * the sheet was blank.
 */
export function paperRequest(answers: WrittenAnswers, memberId: number | null): PaperEntryRequest {
    const kept: Record<string, Written> = {}
    for (const [number, written] of Object.entries(answers)) {
        if (!isUnanswered(written)) kept[number] = written
    }
    return memberId === null ? {answers: kept} : {memberId, answers: kept}
}

/**
 * A map with one entry set, or taken out when the value is null, so an emptied select leaves no key
 * behind.
 */
export function withEntry<T>(map: Record<string, T> | null | undefined, key: string, value: T | null): Record<string, T> {
    const kept = Object.entries(map ?? {}).filter(([existing]) => existing !== key)
    return Object.fromEntries(value === null ? kept : [...kept, [key, value]])
}

/** The ticked positions with one position added or taken out, in printed order. */
export function toggledTick(ticked: number[] | null | undefined, position: number): number[] {
    const current = ticked ?? []
    const next = current.includes(position) ? current.filter(p => p !== position) : [...current, position]
    return next.sort((a, b) => a - b)
}

/** The numbers 1 to count as select options, each showing its own number. */
export function numberOptions(count: number): NumberOption[] {
    return Array.from({length: count}, (_, index) => ({value: index + 1, label: String(index + 1)}))
}

/**
 * How many gaps a gapped question has on paper: the gaps in its text, or the bare lines drawn when
 * there is no text, or with a word bank and no text one per answer.
 */
export function gapCountOf(body: SheetGaps): number {
    const inText = body.parts.filter(part => part.gap).length
    if (inText > 0) return inText
    if (body.gapCount > 0) return body.gapCount
    return body.answers.length
}

/** The things named for an enumeration, with the empty lines at the end left off. */
export function writtenItems(items: string[]): string[] {
    const next = [...items]
    while (next.length > 0 && (next[next.length - 1] ?? '').trim() === '') next.pop()
    return next
}

/** A point as the request carries it, read as a point on the picture; a missing part lands in the centre. */
export function pointOf(point: Point): LabelPoint {
    return {x: point.x ?? PICTURE_CENTRE.x, y: point.y ?? PICTURE_CENTRE.y}
}

/**
 * The attempt the person a sheet was printed for already has at the test, which keeps the sheet from
 * being entered for them; null for a blank sheet or a person without one.
 */
export function printedForAttempt(sheet: PaperEntry): number | null {
    if (sheet.memberId === null) return null
    return sheet.attempts.find(attempt => attempt.memberId === sheet.memberId)?.attemptId ?? null
}
