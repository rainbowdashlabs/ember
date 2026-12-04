/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CartLineView, RemoteProduct, RemoteSet} from '@/api/generated/schema'

/** The cart lines of one product. */
type Lines = readonly CartLineView[]

/** How many whole sets of one set the cart holds. */
export function setsHeld(lines: Lines, setId: number): number {
    return lines.filter(line => line.setId === setId).reduce((sum, line) => sum + line.quantity, 0)
}

function setParts(product: RemoteProduct, line: CartLineView): RemoteSet['parts'] {
    return product.sets.find(set => set.setId === line.setId)?.parts ?? []
}

/** Whether the piece is one the kind lists one by one, which then counts against the kind's free count. */
function listedUnder(product: RemoteProduct, artId: number | null, itemId: number): boolean {
    if (artId == null) return false
    return product.kinds.find(kind => kind.artId === artId)?.pieces?.some(piece => piece.itemId === itemId) ?? false
}

/** How many pieces of a kind, or of the copies row where the kind is null, the cart holds, its sets included. */
export function kindHeld(lines: Lines, product: RemoteProduct, artId: number | null): number {
    let held = 0
    for (const line of lines) {
        if (line.setId == null) {
            if (line.itemId == null && line.artId === artId) held += line.quantity
            else if (line.itemId != null && listedUnder(product, artId, line.itemId)) held += 1
            continue
        }
        if (artId == null) continue
        for (const part of setParts(product, line)) {
            if (part.artId === artId) held += part.quantity * line.quantity
        }
    }
    return held
}

/** Whether the cart holds a single piece, in its own line or as part of a set. */
export function pieceHeld(lines: Lines, product: RemoteProduct, itemId: number): boolean {
    return lines.some(line => line.setId == null
        ? line.itemId === itemId
        : setParts(product, line).some(part => part.itemId === itemId))
}

/**
 * How many more whole sets can go in the cart: no more than are free less those held, and no more than the
 * kinds and pieces of it still free once everything the cart holds of them is taken off.
 *
 * <p>Every count here goes the way sending asks for gear: a set line holds its parts, so a kind or a piece
 * in a set in the cart is held as much as one in its own line. The product page goes by these counts, so a
 * set and its parts cannot together ask for more than is free.
 */
export function setsLeft(lines: Lines, product: RemoteProduct, set: RemoteSet): number {
    let left = set.free - setsHeld(lines, set.setId)
    for (const part of set.parts) {
        if (part.artId != null) {
            const free = product.kinds.find(kind => kind.artId === part.artId)?.free ?? 0
            left = Math.min(left, Math.floor((free - kindHeld(lines, product, part.artId)) / part.quantity))
        } else if (part.itemId != null && pieceHeld(lines, product, part.itemId)) {
            left = 0
        }
    }
    return Math.max(0, left)
}
