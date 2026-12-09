/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * A gap question's text, which holds its answers in square brackets: "Ein C-Schlauch ist [15 Meter]
 * lang." The same reading the server applies, for the bracket form only: a bracket that is not closed
 * is plain text.
 */

/** A piece of a gap text: plain text, or a gap with the answer written in its brackets. */
export type GapPart = {gap: false; text: string} | {gap: true; answer: string; number: number}

/** The pieces of a gap text in order, every gap numbered from one. */
export function parseGapText(text: string | null | undefined): GapPart[] {
    const source = text ?? ''
    const parts: GapPart[] = []
    let plain = ''
    let number = 0
    let index = 0
    while (index < source.length) {
        const close = source[index] === '[' ? source.indexOf(']', index + 1) : -1
        if (close > index) {
            if (plain) parts.push({gap: false, text: plain})
            plain = ''
            parts.push({gap: true, answer: source.slice(index + 1, close).trim(), number: ++number})
            index = close + 1
            continue
        }
        plain += source[index]
        index++
    }
    if (plain) parts.push({gap: false, text: plain})
    return parts
}

/**
 * The right variants of a gap's answer, in the order written: the answer split at the bar, so "Brände|Feuer"
 * accepts either word. The first is the one shown as the solution.
 */
export function gapVariants(answer: string): string[] {
    return answer.split('|').map(variant => variant.trim()).filter(variant => variant !== '')
}

/** The answer a gap shows as its solution: its first variant, or the answer as written when it has none. */
export function shownGapAnswer(answer: string): string {
    return gapVariants(answer)[0] ?? answer
}

/** The answers written in brackets, in order, each as the variant shown. */
export function gapAnswersOf(text: string | null | undefined): string[] {
    return parseGapText(text).flatMap(part => part.gap ? [shownGapAnswer(part.answer)] : [])
}

/** The right variants of every gap written in brackets, in order. */
export function gapVariantsOf(text: string | null | undefined): string[][] {
    return parseGapText(text).flatMap(part => part.gap ? [gapVariants(part.answer)] : [])
}

/** What a gap is shown as where its answer must not be seen, the same mark the server puts into a test's text. */
export const GAP_MARKER = '___'

/**
 * The text as a learner meets it, every gap replaced by {@link GAP_MARKER}. A text the server already
 * handed out that way holds no brackets and comes back unchanged.
 */
export function gapTextWithoutAnswers(text: string | null | undefined): string {
    return parseGapText(text).map(part => part.gap ? GAP_MARKER : part.text).join('')
}

/** What older questions carry in a gap whose answer was missing when they were moved to brackets. */
export const UNKNOWN_GAP = '?'

/** Why a gap text cannot be saved as it is. */
export type GapTextProblem = 'noGap' | 'emptyGap' | 'unknownGap'

/**
 * Why a gap text cannot be saved as it is, or null when it can: it needs a gap, no gap may be empty, and
 * no gap may still hold the placeholder an older question was given for a missing answer.
 */
export function gapTextProblem(text: string | null | undefined): GapTextProblem | null {
    const answers = gapAnswersOf(text)
    if (answers.length === 0) return 'noGap'
    if (answers.some(answer => answer === '') || gapVariantsOf(text).some(variants => variants.length === 0)) return 'emptyGap'
    return answers.some(answer => answer === UNKNOWN_GAP) ? 'unknownGap' : null
}
