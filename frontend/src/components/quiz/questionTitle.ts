/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/**
 * Whether a question of a type is written with a title of its own. A gap question carries the title the
 * server gives every one of them, so it is written without one.
 */
export function takesTitle(type: QuizQuestionType): boolean {
    return type !== QuizQuestionType.FILL_IN_THE_BLANK
}
