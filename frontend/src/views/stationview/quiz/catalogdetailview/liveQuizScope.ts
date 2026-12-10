/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { QuizQuestionType, type QuizQuestion } from '@/api/generated/schema'

/** Which questions of a catalog a live quiz asks. */
export type LiveScope = 'all' | 'category' | 'selection'

export const LIVE_SECONDS_MIN = 5
export const LIVE_SECONDS_MAX = 300
export const LIVE_SECONDS_DEFAULT = 30

/** The types the grader cannot score without a person, which a live quiz leaves out. */
const UNGRADED: readonly QuizQuestionType[] = [QuizQuestionType.FREE_ANSWER, QuizQuestionType.IMAGE_TEXT]

/** The questions a live quiz asks for a scope, and how many of the questions in it are left out. */
export function liveQuizQuestions(
  questions: QuizQuestion[],
  selected: QuizQuestion[],
  scope: LiveScope,
  categoryId: number | null,
): {asked: QuizQuestion[]; leftOut: number} {
  const inScope = scope === 'selection'
    ? selected
    : scope === 'category'
      ? questions.filter(question => question.categoryId === categoryId)
      : questions
  const asked = inScope.filter(question => !UNGRADED.includes(question.quizQuestionType))
  return {asked, leftOut: inScope.length - asked.length}
}
