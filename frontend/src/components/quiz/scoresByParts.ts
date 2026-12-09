/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/**
 * Whether a question type is graded part by part, so its points always follow from its parts and the points per
 * part. Only free answers, pictures with text and true or false take points of their own. The server holds the same
 * rule and sets the points of such a question itself.
 */
export function scoresByParts(type: QuizQuestionType): boolean {
    return type !== QuizQuestionType.FREE_ANSWER && type !== QuizQuestionType.IMAGE_TEXT && type !== QuizQuestionType.TRUE_FALSE
}
