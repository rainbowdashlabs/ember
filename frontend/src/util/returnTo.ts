/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LocationQuery} from 'vue-router'

/**
 * The page a reader was sent from and is to go back to, as the address carries it in `returnTo`. Only a path
 * within the application counts, so the address cannot send anybody off to another site; anything else is
 * null.
 */
export function returnToOf(query: LocationQuery): string | null {
    const returnTo = query.returnTo
    return typeof returnTo === 'string' && returnTo.startsWith('/') && !returnTo.startsWith('//') ? returnTo : null
}
