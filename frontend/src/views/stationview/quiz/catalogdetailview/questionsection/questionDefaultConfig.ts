/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'
import {emptyImageLabel} from '../../imagelabelconfigeditor/imageLabelConfig'
import {emptyImageMatch} from '../../imagematchconfigeditor/imageMatchConfig'

const PARTIAL_POINTS_TYPES: ReadonlySet<QuizQuestionType> = new Set([
  QuizQuestionType.ENUMERATION,
  QuizQuestionType.CONNECT,
  QuizQuestionType.ORDERING,
])

const WITHOUT_POINTS_PER_CORRECT: ReadonlySet<QuizQuestionType> = new Set([
  QuizQuestionType.TRUE_FALSE,
  QuizQuestionType.IMAGE_TEXT,
])

/** Whether a question of this type has points per correct part at all; true or false and a picture with text do not. */
export function takesPointsPerCorrect(type: QuizQuestionType): boolean {
  return !WITHOUT_POINTS_PER_CORRECT.has(type)
}

/** Points a correct item earns when the question sets none: half a point for the types made of many small parts. */
export function defaultPointsPerCorrect(type: QuizQuestionType): number {
  return PARTIAL_POINTS_TYPES.has(type) ? 0.5 : 1
}

/** Points a correct item of this config earns, falling back to the default of its type. */
export function pointsPerCorrectOf(config: Record<string, unknown>, type: QuizQuestionType): number {
  const points = config.pointsPerCorrect
  return typeof points === 'number' && points > 0 ? points : defaultPointsPerCorrect(type)
}

/**
 * Builds the empty editor config a question of the given type starts from, so
 * every type editor opens on a shape it understands.
 */
export function defaultConfigFor(type: QuizQuestionType): Record<string, unknown> {
  switch (type) {
    case QuizQuestionType.MULTIPLE_CHOICE:
      return { options: [{ text: '', correct: false }], pointsPerCorrect: 1 }
    case QuizQuestionType.FILL_IN_THE_BLANK:
      return { text: '', distractors: [], pointsPerCorrect: 1 }
    case QuizQuestionType.FREE_ANSWER:
      return { lines: 3, answers: [], pointsPerCorrect: 1 }
    case QuizQuestionType.ENUMERATION:
      return { answers: [], pointsPerCorrect: defaultPointsPerCorrect(type) }
    case QuizQuestionType.CONNECT:
      return { pairs: [{ left: '', right: '' }], pointsPerCorrect: defaultPointsPerCorrect(type) }
    case QuizQuestionType.IMAGE_TEXT:
      return { imageUrl: '', answer: '' }
    case QuizQuestionType.IMAGE_LABEL:
      return emptyImageLabel()
    case QuizQuestionType.IMAGE_MATCH:
      return emptyImageMatch()
    case QuizQuestionType.TRUE_FALSE:
      return { correctAnswer: true }
    case QuizQuestionType.ORDERING:
      return { items: [''], pointsPerCorrect: defaultPointsPerCorrect(type) }
    default:
      return {}
  }
}
