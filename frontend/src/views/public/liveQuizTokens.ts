/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { getItem, setItem } from '@/api/storage'

const PARTICIPANTS_KEY = 'liveQuiz.participants'

/** The participant tokens this device holds, by the code of the live quiz they were picked in. */
function heldTokens(): Record<string, string> {
  try {
    const raw = getItem(PARTICIPANTS_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : {}
    return parsed && typeof parsed === 'object' ? parsed as Record<string, string> : {}
  } catch {
    return {}
  }
}

/** The token this device takes part in the live quiz with, or null where it has not joined it. */
export function heldLiveToken(code: string): string | null {
  return heldTokens()[code] ?? null
}

/** Keeps the token this device joined a live quiz with, or forgets it with null. */
export function storeLiveToken(code: string, token: string | null): void {
  const held = heldTokens()
  if (token) held[code] = token
  else delete held[code]
  setItem(PARTICIPANTS_KEY, JSON.stringify(held))
}
