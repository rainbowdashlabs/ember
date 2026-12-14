/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType} from '@/api/generated/schema'

/** Whether a part of an answer payload holds anything the person put there. */
function holdsContent(value: unknown): boolean {
    if (value === null || value === undefined) return false
    if (typeof value === 'string') return value.trim() !== ''
    if (typeof value === 'number' || typeof value === 'boolean') return true
    if (Array.isArray(value)) return value.some(holdsContent)
    if (typeof value === 'object') return Object.values(value).some(holdsContent)
    return false
}

/**
 * Whether a question carries an answer of the person writing it, rather than the empty payload it starts with.
 *
 * <p>Steps to order always hold an order, the starting one included, so such a question counts as answered once it
 * was seen: leaving the order as it stands is an answer too.
 */
export function isAnswered(type: QuizQuestionType | undefined, answer: string | undefined, seen: boolean): boolean {
    if (type === QuizQuestionType.ORDERING) return seen
    if (!answer) return false
    try {
        return holdsContent(JSON.parse(answer))
    } catch {
        return false
    }
}
