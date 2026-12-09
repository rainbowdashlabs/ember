/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {difficultySpread, inDifficultyBand} from './difficultySpreadCounts'

/** Questions are counted around the catalog's level and filtered by bands of levels. */
describe('difficultySpread', () => {
    it('counts below, at, above and not rated', () => {
        expect(difficultySpread({min: 5, max: 5}, [3, 5, 5, 8, null, undefined])).toEqual({below: 1, at: 2, above: 1, unrated: 2})
        expect(difficultySpread({min: 4, max: 6}, [3, 4, 6, 7, null])).toEqual({below: 1, at: 2, above: 1, unrated: 1})
    })

    it('filters by band, the unrated ones under none', () => {
        expect(inDifficultyBand(2, 'low')).toBe(true)
        expect(inDifficultyBand(4, 'low')).toBe(false)
        expect(inDifficultyBand(10, 'high')).toBe(true)
        expect(inDifficultyBand(null, 'none')).toBe(true)
        expect(inDifficultyBand(3, 'none')).toBe(false)
        expect(inDifficultyBand(null, '')).toBe(true)
    })
})
