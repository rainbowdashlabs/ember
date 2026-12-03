/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CombinedResult} from '@/api/generated/schema'

/** Whether a result belongs to a test with a practical part, done or still open. */
export function hasPractical(result: CombinedResult): boolean {
    return result.practicalMax !== null || result.practicalOpen
}

/** Points as the grading pages show them: whole numbers bare, others with up to two decimals. */
export function points(value: number): string {
    return Number.isInteger(value) ? String(value) : String(Math.round(value * 100) / 100)
}
