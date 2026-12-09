/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type QuestionOrder, type QuizQuestionRead} from '@/api/generated/schema'
import { indexOrder } from '@/components/quiz/attemptOrder'

/**
 * Builds the empty answer payload a question starts with, so every input type
 * renders from a shape it understands before the member touches it. Steps to order start in the
 * order the attempt gives, or in the configured order where it gives none that fits.
 */
export function defaultAnswerFor(question: QuizQuestionRead, order: QuestionOrder | null = null): string {
  const config: Record<string, unknown> = question.config
  if (question.quizQuestionType === QuizQuestionType.MULTIPLE_CHOICE) {
    return JSON.stringify({ selected: [] })
  }
  if (question.quizQuestionType === QuizQuestionType.ORDERING) {
    const items = Array.isArray(config.items) ? config.items : []
    return JSON.stringify({ order: indexOrder(order?.indices, items.length) })
  }
  if (question.quizQuestionType === QuizQuestionType.TRUE_FALSE) {
    return JSON.stringify({ value: null })
  }
  if (question.quizQuestionType === QuizQuestionType.CONNECT) {
    return JSON.stringify({ pairs: {} })
  }
  if (question.quizQuestionType === QuizQuestionType.FILL_IN_THE_BLANK) {
    return JSON.stringify({ gaps: {} })
  }
  if (question.quizQuestionType === QuizQuestionType.IMAGE_LABEL) {
    return JSON.stringify({ placements: {} })
  }
  if (question.quizQuestionType === QuizQuestionType.IMAGE_MATCH) {
    return JSON.stringify({ matches: {} })
  }
  if (question.quizQuestionType === QuizQuestionType.ENUMERATION) {
    return JSON.stringify({ items: [] })
  }
  return JSON.stringify({ text: '' })
}
