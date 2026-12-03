/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PracticalRun, PracticalSettings} from '@/api/generated/schema'

/** A pass threshold as typed: empty for none, or a whole percent from 0 to 100. */
export type ThresholdInput = {value: number | null; valid: boolean}

/** Reads a typed threshold. Empty means none; anything but a whole number from 0 to 100 is not valid. */
export function parseThreshold(raw: string | number | null | undefined): ThresholdInput {
    const text = String(raw ?? '').trim()
    if (text === '') return {value: null, valid: true}
    const value = Number(text)
    const valid = Number.isInteger(value) && value >= 0 && value <= 100
    return {value: valid ? value : null, valid}
}

/**
 * Whether saving lets attempts go of the run entries they count: only when the run changes and some
 * attempts count one.
 */
export function releasesAttempts(settings: PracticalSettings, runId: number | null): boolean {
    return settings.linkedAttempts > 0 && runId !== settings.runId
}

/**
 * The runs to choose from: the station's open runs, and the one the test names when it was closed
 * since, so the choice still shows what is set.
 */
export function runChoices(open: PracticalRun[], current: PracticalRun | null): PracticalRun[] {
    if (!current || open.some(run => run.id === current.id)) return open
    return [current, ...open]
}
