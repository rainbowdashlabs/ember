/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/** The question types an AI provider can write, the same the server allows; picture types are left out. */
export const AI_WRITTEN_TYPES: readonly QuizQuestionType[] = [
    QuizQuestionType.MULTIPLE_CHOICE,
    QuizQuestionType.TRUE_FALSE,
    QuizQuestionType.FILL_IN_THE_BLANK,
    QuizQuestionType.CONNECT,
    QuizQuestionType.ORDERING,
    QuizQuestionType.ENUMERATION,
    QuizQuestionType.FREE_ANSWER,
]
