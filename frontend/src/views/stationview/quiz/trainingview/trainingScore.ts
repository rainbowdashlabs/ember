/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {TrainingOutcome, type TrainingVerdict} from '@/api/generated/schema'

/** The points an answer earns by how it went, before the streak bonus. */
const BASE_POINTS: Readonly<Record<TrainingOutcome, number>> = {
    [TrainingOutcome.RIGHT]: 10,
    [TrainingOutcome.PARTLY]: 5,
    [TrainingOutcome.WRONG]: 0,
}

/** Each right answer in a row adds this much on top, up to the cap. */
const STREAK_BONUS_STEP = 2
const STREAK_BONUS_CAP = 10

/** How a training session stands: its points and its run of right answers. */
export interface SessionScore {
    points: number
    /** Right answers in a row up to the latest one. */
    streak: number
    bestStreak: number
    /** What the latest answer earned, streak bonus included. */
    lastGain: number
}

/** How loudly an answer is celebrated: not at all, with a small cheer, or with a streak milestone. */
export type Celebration = 'none' | 'cheer' | 'milestone'

/**
 * Adds up the session's points: a right answer earns ten plus two for every right answer before it in the run,
 * up to ten extra, a partly right one five, and a wrong one nothing while it ends the run.
 */
export function sessionScore(verdicts: readonly TrainingVerdict[]): SessionScore {
    let points = 0
    let streak = 0
    let bestStreak = 0
    let lastGain = 0
    for (const verdict of verdicts) {
        const right = verdict.outcome === TrainingOutcome.RIGHT
        streak = right ? streak + 1 : 0
        lastGain = BASE_POINTS[verdict.outcome] + (right ? Math.min((streak - 1) * STREAK_BONUS_STEP, STREAK_BONUS_CAP) : 0)
        points += lastGain
        bestStreak = Math.max(bestStreak, streak)
    }
    return {points, streak, bestStreak, lastGain}
}

/** Whether a run of right answers this long earns the bigger celebration: at three, five and every tenth. */
export function isStreakMilestone(streak: number): boolean {
    return streak === 3 || streak === 5 || (streak > 0 && streak % 10 === 0)
}

/** How the latest answer is celebrated, given the run it extends. */
export function celebrationOf(outcome: TrainingOutcome, streak: number): Celebration {
    if (outcome !== TrainingOutcome.RIGHT) return 'none'
    return isStreakMilestone(streak) ? 'milestone' : 'cheer'
}
