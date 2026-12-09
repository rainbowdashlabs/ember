/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {DifficultyRange} from '@/api/generated/schema'

/** How many questions lie below, within and above a catalog's difficulty range, and how many are not rated. */
export interface DifficultySpread {
    below: number
    at: number
    above: number
    unrated: number
}

/** Counts the questions around the catalog's range; a level of none counts as not rated, an open bound as no limit. */
export function difficultySpread(catalogDifficulty: DifficultyRange, difficulties: (number | null | undefined)[]): DifficultySpread {
    const min = catalogDifficulty.min ?? 1
    const max = catalogDifficulty.max ?? catalogDifficulty.min ?? 10
    const spread: DifficultySpread = {below: 0, at: 0, above: 0, unrated: 0}
    for (const difficulty of difficulties) {
        if (difficulty == null) spread.unrated++
        else if (difficulty < min) spread.below++
        else if (difficulty > max) spread.above++
        else spread.at++
    }
    return spread
}

/** The bands the question list can be filtered by, each a range of levels. */
export const DIFFICULTY_BANDS: Readonly<Record<string, readonly [number, number]>> = {
    low: [1, 3],
    middle: [4, 6],
    high: [7, 10],
}

/**
 * Whether a question's level falls into the chosen band: every question for no band, the unrated ones for
 * {@code none}.
 */
export function inDifficultyBand(difficulty: number | null | undefined, band: string): boolean {
    if (!band) return true
    if (band === 'none') return difficulty == null
    const range = DIFFICULTY_BANDS[band]
    return !!range && difficulty != null && difficulty >= range[0] && difficulty <= range[1]
}
