/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {expectedCount} from './enumerationItems'
import {enumerationInOrder, matchEnumeration} from './enumerationMatch'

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
 * The entries of an enumeration, one per filled field: each right when it names an accepted answer and wrong
 * otherwise, as many as are counted, then the answers nobody named while too few were, and where the order counts
 * whether it earns its points. The rules are the grader's, in `matchEnumeration`.
 */
export function enumerationMarks(
    answers: readonly string[],
    text: string,
    options: {requiredCount?: number; ordered?: boolean} = {},
): {entries: {text: string; mark: Mark | null}[]; missing: string[]; inOrder: boolean | null} {
    const counted = expectedCount(answers.length, options.requiredCount)
    const pieces = matchEnumeration(answers, text.split('\n'), counted)
    const entries = pieces.map(piece => {
        if (!piece.read) return {text: piece.text, mark: null}
        return {text: piece.text, mark: piece.named.length > 0 ? 'right' as const : 'wrong' as const}
    })
    const named = new Set(pieces.flatMap(piece => piece.named))
    const missing = named.size >= counted ? [] : answers.filter((_, index) => !named.has(index))
    return {entries, missing, inOrder: options.ordered ? enumerationInOrder(pieces, counted) : null}
}
