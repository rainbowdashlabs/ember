/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * The items an enumeration expects a member to name: the expected number when one is set, every answer otherwise.
 * Answers beyond it are alternatives that count as right, not further points. The server counts the same way.
 */
export function expectedItemsOf(config: Record<string, unknown>): number {
    const all = ((config.answers as string[] | undefined) ?? []).length
    const required = Number(config.requiredCount ?? 0)
    return required > 0 ? Math.min(required, all) : all
}
