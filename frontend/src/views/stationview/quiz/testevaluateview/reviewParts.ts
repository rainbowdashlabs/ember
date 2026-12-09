/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {enumerationMarks, gapMarks} from '@/components/quiz/answerMarks'
import {expectedCount} from '@/components/quiz/enumerationItems'
import {enumerationPieces, matchEnumeration, orderBonusOf} from '@/components/quiz/enumerationMatch'
import {gapVariantsOf} from '@/components/quiz/gapText'

type Config = Record<string, unknown>

function configOf(question: QuizQuestion): Config {
    return (question.config ?? {}) as Config
}

function parsed(answer: string | null | undefined): Record<string, unknown> {
    try {
        return JSON.parse(answer || '{}') as Record<string, unknown>
    } catch {
        return {}
    }
}

/** The part that stands for the right order of an enumeration whose order counts, marked like the other parts. */
export const ORDER_PART = -1

/** Whether the parts of a question's answer are marked one by one in the review: the gaps of a gap text, the pieces of an enumeration. */
export function marksParts(question: QuizQuestion): boolean {
    return question.quizQuestionType === QuizQuestionType.FILL_IN_THE_BLANK
        || question.quizQuestionType === QuizQuestionType.ENUMERATION
}

/** The filled fields of an enumeration answer in the order written, empty ones left out. */
export function enumerationParts(answer: string | null | undefined): string[] {
    const items = parsed(answer).items
    return enumerationPieces(Array.isArray(items) ? items.map(item => String(item)) : [])
}

/** Per piece of an enumeration answer, the accepted answers it names, wherever it stands and however many are expected. */
export function namedPerPart(question: QuizQuestion, answer: string | null | undefined): number[][] {
    const parts = enumerationParts(answer)
    return matchEnumeration((configOf(question).answers as string[] | undefined) ?? [], parts, parts.length)
        .map(piece => piece.named)
}

/**
 * The parts the grader's rules count as right, by their index: the gaps whose word matches, or the enumeration lines
 * naming an accepted answer within the expected number, and the order part when they earn the order points.
 */
export function initialRightParts(question: QuizQuestion, answer: string | null | undefined): Set<number> {
    const config = configOf(question)
    const right = new Set<number>()
    if (question.quizQuestionType === QuizQuestionType.FILL_IN_THE_BLANK) {
        const gaps = (parsed(answer).gaps as Record<string, string> | undefined) ?? {}
        gapMarks((config.answers as string[] | undefined) ?? [], gaps, gapVariantsOf(config.text as string | undefined))
            .forEach((mark, index) => { if (mark.mark === 'right') right.add(index) })
    } else if (question.quizQuestionType === QuizQuestionType.ENUMERATION) {
        const marks = enumerationMarks((config.answers as string[] | undefined) ?? [], enumerationParts(answer).join('\n'), {
            requiredCount: config.requiredCount as number | undefined,
            ordered: !!config.orderedRequired,
        })
        marks.entries.forEach((entry, index) => { if (entry.mark === 'right') right.add(index) })
        if (marks.inOrder) right.add(ORDER_PART)
    }
    return right
}

/**
 * The points the parts marked right earn, the way the grader counts them: points per right gap for a gap text (the
 * share of its gaps when it sets none); for an enumeration the share of expected items named, a right piece counting
 * the accepted answers it names and at least one, of the points beside the order points, which the order part adds.
 * Never above the question's points.
 */
export function pointsOfParts(question: QuizQuestion, answer: string | null | undefined, rightParts: ReadonlySet<number>): number {
    const config = configOf(question)
    if (question.quizQuestionType === QuizQuestionType.ENUMERATION) {
        const all = ((config.answers as string[] | undefined) ?? []).length
        const required = expectedCount(all, Number(config.requiredCount ?? 0))
        if (required === 0) return 0
        const named = namedPerPart(question, answer)
        const right = [...rightParts].filter(index => index !== ORDER_PART)
            .reduce((sum, index) => sum + Math.max(1, named[index]?.length ?? 0), 0)
        const bonus = Math.min(orderBonusOf(config), question.points)
        return Math.min(right, required) / required * (question.points - bonus) + (rightParts.has(ORDER_PART) ? bonus : 0)
    }
    const perPart = Number(config.pointsPerCorrect) || 0
    if (perPart > 0) return Math.min(rightParts.size * perPart, question.points)
    const gaps = gapVariantsOf(config.text as string | undefined).length || ((config.answers as string[] | undefined) ?? []).length
    return gaps === 0 ? 0 : rightParts.size / gaps * question.points
}
