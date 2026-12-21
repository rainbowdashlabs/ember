/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, type ComputedRef, type InjectionKey} from 'vue'
import {QuizQuestionType, type QuestionStatistics, type QuizQuestion} from '@/api/generated/schema'

/** How many graded answers a question needs before its share right is shown. */
export const MIN_ANSWERS = 5

/** The share right from which a question counts as one nearly everybody gets right. */
export const NEARLY_ALWAYS_RIGHT = 0.9

const STATISTICS: InjectionKey<ComputedRef<ReadonlyMap<number, QuestionStatistics>>> = Symbol('quizQuestionStatistics')

/** Makes the statistics of a catalog's questions known to the cards and editors inside the page. */
export function provideQuestionStatistics(statistics: ComputedRef<ReadonlyMap<number, QuestionStatistics>>): void {
    provide(STATISTICS, statistics)
}

/** The statistics of one question, or undefined outside a catalog page or before any are known. */
export function useQuestionStatistics(questionId: () => number): ComputedRef<QuestionStatistics | undefined> {
    const all = inject(STATISTICS, computed(() => new Map<number, QuestionStatistics>()))
    return computed(() => all.value.get(questionId()))
}

/** The colour a share right is shown in: nearly always right, at least half, or less. */
export function shareVariant(share: number): 'success' | 'info' | 'error' {
    if (share >= NEARLY_ALWAYS_RIGHT) return 'success'
    return share >= 0.5 ? 'info' : 'error'
}

/** A share as whole percent, or a dash while there is none. */
export function sharePercent(share: number | null | undefined): string {
    return share == null ? '–' : `${Math.round(share * 100)} %`
}

/** The share right once enough graded answers exist to show it, null before. */
export function measuredShare(statistics: QuestionStatistics | undefined): number | null {
    if (!statistics || statistics.gradedAnswers < MIN_ANSWERS) return null
    return statistics.shareRight ?? null
}

/** The wrong options of a multiple choice question that nobody chose once enough answers exist. */
export function unpickedWrongOptions(question: QuizQuestion, statistics: QuestionStatistics | undefined): string[] {
    if (!statistics || statistics.answers < MIN_ANSWERS) return []
    if (question.quizQuestionType !== QuizQuestionType.MULTIPLE_CHOICE) return []
    const options = (question.config as {options?: {text: string; correct: boolean}[]}).options ?? []
    const chosen = new Set(statistics.choices.map(choice => choice.choice))
    return options.filter((option, index) => !option.correct && !chosen.has(String(index))).map(option => option.text)
}
