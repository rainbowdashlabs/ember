/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {TrainingOutcome, type TrainingVerdict} from '@/api/generated/schema'
import {celebrationOf, isStreakMilestone, sessionScore} from './trainingScore'

function verdicts(...outcomes: TrainingOutcome[]): TrainingVerdict[] {
    return outcomes.map(outcome => ({outcome, boxBefore: 1, boxAfter: 1, waitDays: 0}) as TrainingVerdict)
}

const {RIGHT, PARTLY, WRONG} = TrainingOutcome

describe('sessionScore', () => {
    it('adds a growing streak bonus to right answers and lets a wrong one end the run', () => {
        const score = sessionScore(verdicts(RIGHT, RIGHT, RIGHT, WRONG, PARTLY, RIGHT))

        expect(score.points).toBe(10 + 12 + 14 + 0 + 5 + 10)
        expect(score.streak).toBe(1)
        expect(score.bestStreak).toBe(3)
        expect(score.lastGain).toBe(10)
    })

    it('caps the streak bonus at ten', () => {
        expect(sessionScore(verdicts(...Array<TrainingOutcome>(8).fill(RIGHT))).lastGain).toBe(20)
    })

    it('starts empty', () => {
        expect(sessionScore([])).toEqual({points: 0, streak: 0, bestStreak: 0, lastGain: 0})
    })
})

describe('celebrationOf', () => {
    it('cheers a right answer, celebrates a milestone louder and leaves the rest quiet', () => {
        expect(celebrationOf(RIGHT, 1)).toBe('cheer')
        expect(celebrationOf(RIGHT, 5)).toBe('milestone')
        expect(celebrationOf(PARTLY, 0)).toBe('none')
        expect([3, 5, 10, 20].every(isStreakMilestone)).toBe(true)
        expect([1, 2, 4, 6, 15].some(isStreakMilestone)).toBe(false)
    })
})
