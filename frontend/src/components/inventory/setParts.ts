/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {InventorySetPart} from '@/api/generated/schema'

/** A kind or a single piece a set can hold, by id and name. */
export interface SetChoice {
    id: number
    name: string
}

/** What a set holds as the editor shows it: a number per kind, and the single pieces chosen. */
export interface SetQuantities {
    kinds: Map<number, number>
    pieces: Set<number>
}

/** The editor's numbers and choices of a set's parts. */
export function quantitiesOf(parts: readonly InventorySetPart[]): SetQuantities {
    const kinds = new Map<number, number>()
    const pieces = new Set<number>()
    for (const part of parts) {
        if (part.artId != null) kinds.set(part.artId, part.quantity)
        else if (part.itemId != null) pieces.add(part.itemId)
    }
    return {kinds, pieces}
}

/** The parts the editor's numbers and choices make: every kind with a number above zero, and every chosen piece. */
export function partsFrom(kinds: ReadonlyMap<number, number>, pieces: ReadonlySet<number>): InventorySetPart[] {
    const parts: InventorySetPart[] = []
    for (const [artId, quantity] of kinds) {
        if (quantity > 0) parts.push({artId, itemId: null, quantity})
    }
    for (const itemId of pieces) parts.push({artId: null, itemId, quantity: 1})
    return parts
}

/**
 * What one set holds in words, such as "2× Bierbank, Lampe", from the names of its kinds and pieces. A part
 * missing from both lists, such as a kind with nothing to lend, shows as `unknown`.
 */
export function partsSummary(
    parts: readonly InventorySetPart[],
    kinds: readonly SetChoice[],
    pieces: readonly SetChoice[],
    unknown: string,
): string {
    const kindName = new Map(kinds.map(kind => [kind.id, kind.name]))
    const pieceName = new Map(pieces.map(piece => [piece.id, piece.name]))
    return parts
        .map(part => part.artId != null
            ? `${part.quantity}× ${kindName.get(part.artId) ?? unknown}`
            : pieceName.get(part.itemId ?? -1) ?? unknown)
        .join(', ')
}
