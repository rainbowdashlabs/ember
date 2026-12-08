/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/** The mark a right answer carries in a line, so a changed correctness shows in a comparison. */
export const RIGHT_MARK = '✓'
/** The mark a wrong answer carries where its being wrong is part of the answer, as for true or false. */
export const WRONG_MARK = '✗'

function strings(value: unknown): string[] {
    return Array.isArray(value) ? value.filter((entry): entry is string => typeof entry === 'string') : []
}

function records(value: unknown): Record<string, unknown>[] {
    return Array.isArray(value) ? value.filter((entry): entry is Record<string, unknown> => typeof entry === 'object' && entry !== null) : []
}

/**
 * A question's answers as lines of text, in the order of its config, so two versions of one question can be
 * compared line by line: the n-th option with the n-th option, the pairs by their order, the gap text first.
 */
export function answerLinesOf(type: QuizQuestionType, config: Record<string, unknown>): string[] {
    switch (type) {
        case QuizQuestionType.MULTIPLE_CHOICE:
            return records(config.options).map(option => `${option.correct === true ? `${RIGHT_MARK} ` : ''}${String(option.text ?? '')}`)
        case QuizQuestionType.TRUE_FALSE:
            return [config.correctAnswer === true ? RIGHT_MARK : WRONG_MARK]
        case QuizQuestionType.FILL_IN_THE_BLANK:
            return [String(config.text ?? ''), ...strings(config.distractors)]
        case QuizQuestionType.CONNECT:
            return [
                ...records(config.pairs).map(pair => `${String(pair.left ?? '')} → ${String(pair.right ?? '')}`),
                ...strings(config.distractors),
            ]
        case QuizQuestionType.ORDERING:
            return strings(config.items)
        case QuizQuestionType.FREE_ANSWER:
        case QuizQuestionType.ENUMERATION:
            return strings(config.answers)
        case QuizQuestionType.IMAGE_TEXT:
            return config.answer ? [String(config.answer)] : []
        default:
            return []
    }
}
