/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {enumerationMarks, gapMarks} from '@/components/quiz/answerMarks'
import {expectedCount} from '@/components/quiz/enumerationItems'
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

/** Whether the parts of a question's answer are marked one by one in the review: the gaps of a gap text, the lines of an enumeration. */
export function marksParts(question: QuizQuestion): boolean {
    return question.quizQuestionType === QuizQuestionType.FILL_IN_THE_BLANK
        || question.quizQuestionType === QuizQuestionType.ENUMERATION
}

/** The lines of an enumeration answer that hold something, in the order written. */
export function enumerationLines(answer: string | null | undefined): string[] {
    const items = parsed(answer).items
    return Array.isArray(items) ? items.map(item => String(item).trim()).filter(item => item !== '') : []
}

/**
 * The parts the grader's rules count as right, by their index: the gaps whose word matches, or the enumeration lines
 * found among the accepted answers within the expected number.
 */
export function initialRightParts(question: QuizQuestion, answer: string | null | undefined): Set<number> {
    const config = configOf(question)
    const right = new Set<number>()
    if (question.quizQuestionType === QuizQuestionType.FILL_IN_THE_BLANK) {
        const gaps = (parsed(answer).gaps as Record<string, string> | undefined) ?? {}
        gapMarks((config.answers as string[] | undefined) ?? [], gaps, gapVariantsOf(config.text as string | undefined))
            .forEach((mark, index) => { if (mark.mark === 'right') right.add(index) })
    } else if (question.quizQuestionType === QuizQuestionType.ENUMERATION) {
        enumerationMarks((config.answers as string[] | undefined) ?? [], enumerationLines(answer).join('\n'), {
            requiredCount: config.requiredCount as number | undefined,
            ordered: !!config.orderedRequired,
        }).entries.forEach((entry, index) => { if (entry.mark === 'right') right.add(index) })
    }
    return right
}

/**
 * The points a number of right parts earns, the way the grader counts them: points per right gap for a gap text (the
 * share of its gaps when it sets none), the share of expected items named for an enumeration, never above the
 * question's points.
 */
export function pointsOfParts(question: QuizQuestion, rightParts: number): number {
    const config = configOf(question)
    if (question.quizQuestionType === QuizQuestionType.ENUMERATION) {
        const all = ((config.answers as string[] | undefined) ?? []).length
        const required = expectedCount(all, Number(config.requiredCount ?? 0))
        if (required === 0) return 0
        return Math.min(rightParts, required) / required * question.points
    }
    const perPart = Number(config.pointsPerCorrect) || 0
    if (perPart > 0) return Math.min(rightParts * perPart, question.points)
    const gaps = gapVariantsOf(config.text as string | undefined).length || ((config.answers as string[] | undefined) ?? []).length
    return gaps === 0 ? 0 : rightParts / gaps * question.points
}
