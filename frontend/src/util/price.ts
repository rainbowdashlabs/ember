/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
// TODO: fold into the finance money helpers (formatCents, parseEuro) once both reach the release branch.

/** An amount of euro cents as shown on a page, with the euro sign. */
export function formatCents(cents: number): string {
    return (cents / 100).toLocaleString('de-DE', {style: 'currency', currency: 'EUR'})
}

/** An amount typed in euros as whole cents, or null where nothing or no valid amount was typed. */
export function centsOf(euros: number | string | null | undefined): number | null {
    if (euros === null || euros === undefined || euros === '') return null
    const value = Number(euros)
    return Number.isFinite(value) ? Math.round(value * 100) : null
}
