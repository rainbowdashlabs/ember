/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/** The question types an AI provider can write, the same the server allows as a conversion target; picture types are left out. */
const AI_WRITTEN_TYPES: readonly QuizQuestionType[] = [
  QuizQuestionType.MULTIPLE_CHOICE,
  QuizQuestionType.TRUE_FALSE,
  QuizQuestionType.FILL_IN_THE_BLANK,
  QuizQuestionType.CONNECT,
  QuizQuestionType.ORDERING,
  QuizQuestionType.ENUMERATION,
  QuizQuestionType.FREE_ANSWER,
]

/** The types built around a picture, whose pictures a converted question no longer shows. */
export const PICTURE_TYPES: ReadonlySet<QuizQuestionType> = new Set([
  QuizQuestionType.IMAGE_TEXT,
  QuizQuestionType.IMAGE_LABEL,
  QuizQuestionType.IMAGE_MATCH,
])

/**
 * The types a question can be converted into: every type an AI writes except the one it already has.
 *
 * @param current the question's type, or none for a batch of several types
 */
export function convertTargetsFor(current?: QuizQuestionType): QuizQuestionType[] {
  return AI_WRITTEN_TYPES.filter(type => type !== current)
}
