/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {expectedCount} from './enumerationItems'

/**
 * How one part of an answer fared once the solution is shown: chosen or written right, chosen or written wrong, or
 * right but left out. The rules are the grader's, so the marks and the points agree.
 */
export type Mark = 'right' | 'wrong' | 'missed'

/** The classes a marked part is drawn with: green when right, red when wrong, a green outline when left out. */
export function markClass(mark: Mark | null): string {
    if (mark === 'right') return 'border-success bg-success/10'
    if (mark === 'wrong') return 'border-error bg-error/10'
    if (mark === 'missed') return 'border-success border-dashed'
    return ''
}

/** Per option of a choice question, by its place in the config: chosen right, chosen wrong, or right and not chosen. */
export function choiceMarks(options: readonly {correct?: boolean}[], chosen: ReadonlySet<number>): (Mark | null)[] {
    return options.map((option, index) => {
        if (chosen.has(index)) return option.correct ? 'right' : 'wrong'
        return option.correct ? 'missed' : null
    })
}

/** The marks of the two buttons of a true or false question. */
export function trueFalseMarks(correct: boolean, given: boolean | null): {true: Mark | null; false: Mark | null} {
    const markOf = (value: boolean): Mark | null => {
        if (given === value) return value === correct ? 'right' : 'wrong'
        return value === correct ? 'missed' : null
    }
    return {true: markOf(true), false: markOf(false)}
}

/**
 * Per gap: whether it holds its word or one of the variants written for it, trimmed and without regard to case, and
 * the word it shows as its solution.
 */
export function gapMarks(
    answers: readonly string[],
    gaps: Readonly<Record<string, string>>,
    variants: readonly (readonly string[])[] = [],
): {mark: Mark; expected: string}[] {
    return answers.map((expected, index) => {
        const given = (gaps[String(index)] ?? '').trim().toLowerCase()
        if (!given) return {mark: 'missed' as const, expected}
        const accepted = variants[index]?.length ? variants[index] : [expected]
        return {mark: accepted.some(variant => variant.trim().toLowerCase() === given) ? 'right' as const : 'wrong' as const, expected}
    })
}

/**
 * Per place of an ordering, as shown: whether the item there belongs there, and the place it belongs to, counted
 * from one. The order holds the config place of the item shown at each place.
 */
export function orderMarks(order: readonly number[]): {mark: Mark; place: number}[] {
    return order.map((item, place) => ({mark: item === place ? 'right' : 'wrong', place: item + 1}))
}

/**
 * Per left term of a matching question, by its config place: the right term it was given, matched on the text, or
 * none, and the right term it belongs to.
 */
export function connectMarks(
    pairs: readonly {left: string; right: string}[],
    given: Readonly<Record<string, string>>,
): {mark: Mark; expected: string; given: string | null}[] {
    return pairs.map((pair, index) => {
        const chosen = given[String(index)] ?? null
        if (!chosen) return {mark: 'missed' as const, expected: pair.right, given: null}
        return {mark: chosen === pair.right ? 'right' as const : 'wrong' as const, expected: pair.right, given: chosen}
    })
}

/**
 * The entries of an enumeration, one per line: each right or wrong, as many as are counted, then the answers no entry
 * named while too few were right. With the order required, an entry is right only on its own place.
 */
export function enumerationMarks(
    answers: readonly string[],
    text: string,
    options: {requiredCount?: number; ordered?: boolean} = {},
): {entries: {text: string; mark: Mark | null}[]; missing: string[]} {
    const normalised = answers.map(answer => answer.trim().toLowerCase())
    const counted = expectedCount(answers.length, options.requiredCount)
    const lines = text.split('\n').map(line => line.trim()).filter(line => line.length > 0)
    const named = new Set<number>()
    const entries = lines.map((line, index) => {
        if (index >= counted) return {text: line, mark: null}
        const given = line.toLowerCase()
        const place = options.ordered ? (normalised[index] === given ? index : -1) : normalised.indexOf(given)
        if (place < 0) return {text: line, mark: 'wrong' as const}
        named.add(place)
        return {text: line, mark: 'right' as const}
    })
    const rightCount = entries.filter(entry => entry.mark === 'right').length
    const missing = rightCount >= counted ? [] : answers.filter((_, index) => !named.has(index))
    return {entries, missing}
}
