/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PracticalSettings} from '@/api/generated/schema'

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
 * Whether saving lets attempts go of the run entries they count: only when the protocol changes, which starts another
 * run, and some attempts count an entry of the current one.
 */
export function releasesAttempts(settings: PracticalSettings, protocolId: number | null): boolean {
    return settings.linkedAttempts > 0 && protocolId !== (settings.run?.protocolId ?? null)
}
