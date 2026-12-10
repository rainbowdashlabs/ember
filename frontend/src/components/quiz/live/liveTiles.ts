/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'
import {indexOrder} from '@/components/quiz/attemptOrder'

/** One answer of a live quiz question, as a tile on the projector and on the phones. */
export interface LiveTile {
    /** Its place in the question's own list of answers, which is what an answer and the counts name. */
    place: number
    /** Its text, or for true or false the place of the word to show. */
    label: string
    /** The letter it carries, in the order shown, so the projector and a phone name it alike. */
    letter: string
    /** The colour classes of its tile, in the order shown. */
    colour: string
    /** Whether it is right, where the question's solution is known. */
    correct: boolean | null
}

const COLOURS: readonly string[] = [
    'bg-primary text-primary-text',
    'bg-secondary text-secondary-text',
    'bg-warning-accent text-warning-accent-text',
    'bg-info-accent text-info-accent-text',
    'bg-primary-accent text-primary-accent-text',
    'bg-secondary-accent text-secondary-accent-text',
]

/** The types a live quiz shows as tiles, on the projector and as large buttons on the phones. */
export const TILE_TYPES: readonly QuizQuestionType[] = [QuizQuestionType.MULTIPLE_CHOICE, QuizQuestionType.TRUE_FALSE]

interface ChoiceConfig {
    options?: {text?: string; correct?: boolean}[] | null
    correctAnswer?: boolean
}

/**
 * The tiles of a multiple choice or true or false question in the order the quiz shows them. True stands at place 0
 * and false at place 1, which is how the server counts them.
 *
 * @param type     the question's type
 * @param config   its configuration, with or without the solution
 * @param indices  the places of its answers in the order shown, empty for the order of the question
 * @param yesNo    the words for true and false
 */
export function liveTiles(type: QuizQuestionType, config: unknown, indices: number[], yesNo: [string, string]): LiveTile[] {
    const choice = (config ?? {}) as ChoiceConfig
    if (type === QuizQuestionType.TRUE_FALSE) {
        const solved = typeof choice.correctAnswer === 'boolean'
        return [0, 1].map(place => tile(place, place, yesNo[place]!, solved ? choice.correctAnswer === (place === 0) : null))
    }
    if (type !== QuizQuestionType.MULTIPLE_CHOICE) return []
    const options = choice.options ?? []
    return indexOrder(indices, options.length).map((place, shown) => {
        const option = options[place]
        return tile(place, shown, option?.text ?? '', typeof option?.correct === 'boolean' ? option.correct : null)
    })
}

function tile(place: number, shown: number, label: string, correct: boolean | null): LiveTile {
    return {place, label, letter: String.fromCharCode(65 + shown), colour: COLOURS[shown % COLOURS.length]!, correct}
}
