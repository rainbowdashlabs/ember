/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {difficultyLabel, hasDifficulty, levelsOf, singleLevel} from './difficultyRange'

/** A catalog's range reads as one level, a span or none. */
describe('difficultyRange', () => {
    it('reads one level, a span and none', () => {
        expect(singleLevel({min: 5, max: 5})).toBe(5)
        expect(singleLevel({min: 3, max: 6})).toBeNull()
        expect(hasDifficulty({min: null, max: null})).toBe(false)
        expect(levelsOf({min: 3, max: 6})).toEqual([3, 4, 5, 6])
        expect(levelsOf(null)).toEqual([])
        expect(difficultyLabel({min: 3, max: 6})).toBe('3-6')
        expect(difficultyLabel({min: 5, max: 5})).toBe('5')
        expect(difficultyLabel({min: null, max: null})).toBe('')
    })
})
