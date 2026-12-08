/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * How many wrong answers an AI run asks for: a number to add, a number of answers in all to fill up to, or a number
 * of wrong answers to fill up to.
 */
export type WrongAnswerMode = 'add' | 'fillTo' | 'fillWrongTo'

export const WRONG_ANSWER_MODES: readonly WrongAnswerMode[] = ['add', 'fillTo', 'fillWrongTo']

/**
 * The wrong answers to ask for, never below zero.
 *
 * @param total the answers the question offers now, right ones included
 * @param wrong the wrong answers among them
 */
export function missingWrongAnswers(mode: WrongAnswerMode, count: number, total: number, wrong: number): number {
    if (mode === 'add') return Math.max(0, count)
    return Math.max(0, count - (mode === 'fillTo' ? total : wrong))
}
