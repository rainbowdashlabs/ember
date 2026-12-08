/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {QuizQuestion, RegeneratedQuestion} from '@/api/generated/schema'

/** One question an AI wrote again in a batch, beside the question as it is, and whether it is to be taken. */
export interface ReviewedProposal {
    question: QuizQuestion
    proposal: RegeneratedQuestion
    accepted: boolean
    /** The reports of the question the proposal answers, closed when it is taken. */
    reportIds: number[]
    /** The explanation the proposal brings, as corrected in the review; empty when it brings none. */
    explanation: string
    /** Whether the new explanation replaces the one the question has. */
    takeExplanation: boolean
}

/** A question of a batch the AI wrote nothing for, and why. */
export interface FailedRegeneration {
    questionId: number
    title: string
    reason: string
}
