/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** The label a piece goes by in lists: its name, and its number where it has one. */
export function pieceLabel(piece: {name: string; internalId?: string | null}): string {
    return piece.internalId ? `${piece.name} (${piece.internalId})` : piece.name
}
