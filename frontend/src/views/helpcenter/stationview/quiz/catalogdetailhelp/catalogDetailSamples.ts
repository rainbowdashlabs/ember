/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed} from 'vue'
import {QuizQuestionSource, QuizQuestionType, type QuestionStatistics, type QuizQuestion} from '@/api/generated/schema'
import {provideQuestionStatistics} from '@/components/quiz/questionStatistics'
import type {ReviewedProposal} from '@/views/stationview/quiz/catalogdetailview/regenerationreview/regenerationReview'
import {sampleListQuestion} from '../fixtures'

const RATED_QUESTION_ID = 7

const rewrittenOptions = [
    {text: '15 Meter', correct: true},
    {text: '20 Meter', correct: false},
    {text: '30 Meter', correct: false},
]

/** A rated multiple choice question with an explanation, as the editors of a catalog see it in the list. */
export const sampleRatedQuestion: QuizQuestion = {
    ...sampleListQuestion,
    id: RATED_QUESTION_ID,
    title: 'Wie lang ist ein C-Schlauch im Löschfahrzeug?',
    config: {
        options: [{text: '15 Meter', correct: true}, {text: '25 Meter', correct: false}, {text: '50 Meter', correct: false}],
        pointsPerCorrect: 1,
    },
    source: QuizQuestionSource.HUMAN,
    difficulty: 4,
    explanation: 'Im Löschfahrzeug liegen C-Schläuche mit 15 Metern. So lassen sie sich im Treppenhaus gut verlegen.',
}

/** The rated question after twelve test answers and some training: one wrong answer nobody picks. */
export const sampleStatistics: QuestionStatistics = {
    questionId: RATED_QUESTION_ID,
    answers: 12,
    gradedAnswers: 12,
    shareRight: 0.75,
    choices: [{choice: '0', count: 9}, {choice: '1', count: 3}],
    wrongEntries: [],
    since: '2026-03-02T18:00:00Z',
    training: {right: 14, partly: 0, wrong: 5},
}

/** The new wording of the rated question as the editor marks it, word by word. */
export const sampleRewrittenTitle = 'Welche Länge hat ein C-Druckschlauch im Löschfahrzeug?'

/** The answers of the rewrite, with wrong answers that are harder to rule out. */
export const sampleRewrittenConfig: Record<string, unknown> = {options: rewrittenOptions, pointsPerCorrect: 1}

/** One rewritten question of a batch, waiting to be taken, with a new explanation open to correction. */
export const sampleReviewedProposal: ReviewedProposal = {
    question: sampleRatedQuestion,
    proposal: {
        questionId: RATED_QUESTION_ID,
        quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE,
        title: sampleRewrittenTitle,
        config: JSON.stringify(sampleRewrittenConfig),
        explanation: 'Im Löschfahrzeug liegen C-Druckschläuche mit 15 Metern. So lassen sie sich im Treppenhaus gut verlegen.',
        difficulty: 4,
    },
    accepted: true,
    reportIds: [],
    explanation: 'Im Löschfahrzeug liegen C-Druckschläuche mit 15 Metern. So lassen sie sich im Treppenhaus gut verlegen.',
    takeExplanation: true,
}

/** How hard the questions of the sample catalog are, for the spread around its own level. */
export const sampleDifficulties: (number | null)[] = [2, 3, 4, 4, 4, 5, 7, null]

/** Makes the statistics of the rated question known to the badges and panels of the article. */
export function provideSampleStatistics(): void {
    provideQuestionStatistics(computed(() => new Map([[RATED_QUESTION_ID, sampleStatistics]])))
}
