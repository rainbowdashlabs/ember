/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type GenerationShape, type QuizQuestion} from '@/api/generated/schema'
import {defaultShapeOf, shapeFieldsOf, type RangePart} from './generationShape'
import {gapAnswersOf} from './gapText'

type Config = Record<string, unknown>

function sizeOf(value: unknown): number {
    return Array.isArray(value) ? value.length : 0
}

/** The one number each part of a stored question has, before the limits of its type. */
function countsOf(type: QuizQuestionType, config: Config): Partial<Record<RangePart, number>> {
    switch (type) {
        case QuizQuestionType.MULTIPLE_CHOICE: {
            const options = (config.options as {correct?: boolean}[] | undefined) ?? []
            const right = options.filter(option => option.correct).length
            return {right, wrong: options.length - right}
        }
        case QuizQuestionType.FREE_ANSWER:
            return {samples: sizeOf(config.answers)}
        case QuizQuestionType.ENUMERATION: {
            const all = sizeOf(config.answers)
            const required = Number(config.requiredCount ?? 0)
            return {expected: required > 0 ? Math.min(required, all) : all, accepted: all}
        }
        case QuizQuestionType.FILL_IN_THE_BLANK:
            return sizeOf(config.distractors) > 0 ? {wrong: sizeOf(config.distractors)} : {}
        case QuizQuestionType.CONNECT:
            return {pairs: sizeOf(config.pairs), distractors: sizeOf(config.distractors)}
        case QuizQuestionType.ORDERING:
            return {steps: sizeOf(config.items)}
        default:
            return {}
    }
}

/**
 * The parts a stored question is built of, each as the one number it has and kept inside its type's limits, over the
 * type's defaults for what a question does not show (the sentences of a gap text), with the gaps per sentence of a gap
 * text reaching up to the gaps it has. Writing the question
 * again with them keeps its size. The server derives the same when no parts are sent.
 */
export function ownShapeOf(question: QuizQuestion): GenerationShape {
    const type = question.quizQuestionType
    const config = (question.config ?? {}) as Config
    const shape: GenerationShape = defaultShapeOf(type)
    const counts = countsOf(type, config)
    for (const field of shapeFieldsOf(type)) {
        if (field.kind !== 'range') continue
        const count = counts[field.part]
        if (count === undefined) continue
        const kept = Math.min(Math.max(count, field.lowest), field.highest)
        shape[field.part] = {min: kept, max: kept}
    }
    if (type === QuizQuestionType.ENUMERATION) shape.ordered = !!config.orderedRequired
    if (type === QuizQuestionType.FILL_IN_THE_BLANK) {
        shape.wrongWords = sizeOf(config.distractors) > 0
        shape.gaps = {min: 1, max: Math.min(Math.max(2, gapAnswersOf(config.text as string | undefined).length), 5)}
    }
    return shape
}
