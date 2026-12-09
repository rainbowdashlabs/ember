/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * The number of items an enumeration expects a member to name, as the server grades it: the expected number when one
 * is set above zero, every accepted answer otherwise.
 */
export function expectedCount(accepted: number, required: number | null | undefined): number {
    return required && required > 0 ? required : accepted
}

/**
 * The items an enumeration earns points for: the expected number, never more than there are accepted answers.
 * Answers beyond it are alternatives that count as right, not further points. The server counts the same way.
 */
export function expectedItemsOf(config: Record<string, unknown>): number {
    const all = ((config.answers as string[] | undefined) ?? []).length
    return Math.min(expectedCount(all, Number(config.requiredCount ?? 0)), all)
}
