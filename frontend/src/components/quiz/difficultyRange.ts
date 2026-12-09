/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {DifficultyRange} from '@/api/generated/schema'

/** A catalog without a difficulty: no bound set. */
export const NO_DIFFICULTY: DifficultyRange = {min: null, max: null}

/** Whether the range sets a difficulty at all. */
export function hasDifficulty(range: DifficultyRange | null | undefined): range is {min: number; max: number} {
    return range?.min != null && range.max != null
}

/** The one level of a range whose bounds are equal, null for a span or no difficulty. */
export function singleLevel(range: DifficultyRange | null | undefined): number | null {
    return hasDifficulty(range) && range.min === range.max ? range.min : null
}

/** Every level of the range from its easiest to its hardest, none without a difficulty. */
export function levelsOf(range: DifficultyRange | null | undefined): number[] {
    if (!hasDifficulty(range)) return []
    return Array.from({length: range.max - range.min + 1}, (_, index) => range.min + index)
}

/** The range as shown in a list: one number for one level, both bounds with a hyphen for a span. */
export function difficultyLabel(range: DifficultyRange | null | undefined): string {
    if (!hasDifficulty(range)) return ''
    return range.min === range.max ? String(range.min) : `${range.min}-${range.max}`
}
