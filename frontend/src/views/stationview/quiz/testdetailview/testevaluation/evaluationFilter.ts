/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {TestQuestionStatistics} from '@/api/generated/schema'

/** The key a catalog category is picked by, with one key for the questions without a category. */
export function categoryKey(categoryId: number | null | undefined): string {
    return categoryId == null ? 'none' : String(categoryId)
}

/** The questions of the picked category, or all of them while none is picked. */
export function questionsOf(questions: TestQuestionStatistics[], selected: string | null): TestQuestionStatistics[] {
    if (selected === null) return questions
    return questions.filter(entry => categoryKey(entry.question.categoryId) === selected)
}
