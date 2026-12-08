/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type TrainingVerdict} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'

/** What a learner put into a question in training, in the pieces the training screen holds. */
export interface TrainingInput {
    text: string
    trueFalse: boolean | null
    mcSelections: ReadonlySet<number>
    order: number[]
    pairs: Record<string, string>
    gaps: Record<string, string>
    imageLabel: unknown
    imageMatch: unknown
}

/** Question types the server cannot grade, which the learner grades by their own word. */
export const SELF_GRADED: ReadonlySet<QuizQuestionType> = new Set([QuizQuestionType.FREE_ANSWER, QuizQuestionType.IMAGE_TEXT])

/**
 * The answer as a test takes it, so the server grades training the way it grades a test. Self-graded types send
 * none: the learner's word decides.
 */
export function trainingAnswer(type: QuizQuestionType, input: TrainingInput): string | null {
    switch (type) {
        case QuizQuestionType.MULTIPLE_CHOICE:
            return JSON.stringify({selected: [...input.mcSelections].sort((a, b) => a - b)})
        case QuizQuestionType.TRUE_FALSE:
            return input.trueFalse === null ? null : JSON.stringify({value: input.trueFalse})
        case QuizQuestionType.ORDERING:
            return JSON.stringify({order: input.order})
        case QuizQuestionType.CONNECT:
            return JSON.stringify({pairs: input.pairs})
        case QuizQuestionType.FILL_IN_THE_BLANK:
            return JSON.stringify({gaps: input.gaps})
        case QuizQuestionType.ENUMERATION:
            return JSON.stringify({items: input.text.split('\n').map(item => item.trim()).filter(item => item !== '')})
        case QuizQuestionType.IMAGE_LABEL:
            return JSON.stringify(input.imageLabel)
        case QuizQuestionType.IMAGE_MATCH:
            return JSON.stringify(input.imageMatch)
        default:
            return null
    }
}

/** How the answer to the question on screen is being graded. */
export interface TrainingGrading {
    /** How the answer went, once graded. */
    verdict: TrainingVerdict | null
    /** Why grading failed, which does not stop the training. */
    failure: Failure | null
    /** Whether the learner grades this question by their own word, since the server cannot. */
    selfGraded: boolean
    /** An answer is on its way to be graded, so the buttons that send one wait. */
    judging: boolean
}
