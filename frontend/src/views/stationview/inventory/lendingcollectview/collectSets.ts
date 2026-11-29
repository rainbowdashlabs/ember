/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {SetOffer} from '@/api/generated/schema'
import type {CollectedEntry} from './CollectedList.vue'

/** A set picked for one station, kept so the request to it can name the sets it was made of. */
export interface PickedSet {
    stationId: string
    setId: number
    name: string
    count: number
}

/** The key of a collected line: one per station, inventory and kind, or per single piece. */
export function entryKey(stationId: string, inventoryId: number, artId: number | null, itemId: number | null): string {
    return itemId != null
        ? `${stationId}-${inventoryId}-piece-${itemId}`
        : `${stationId}-${inventoryId}-${artId ?? 'all'}`
}

/**
 * The collected list once a set is picked: each part becomes a line of its kind or piece, added to the line
 * of the same kind where there is one, so the request asks for one number per kind. A single piece already
 * on the list stays one piece.
 */
export function withSet(
    entries: readonly CollectedEntry[],
    set: SetOffer,
    needFor: (label: string) => number | null,
): CollectedEntry[] {
    const next = entries.map(entry => ({...entry}))
    for (const part of set.parts) {
        const key = entryKey(set.stationId, set.inventoryId, part.artId, part.itemId)
        const existing = next.find(entry => entry.key === key)
        if (existing) {
            if (part.itemId == null) existing.quantity += part.quantity
            continue
        }
        next.push({
            key,
            owningStationId: set.stationId,
            stationName: set.stationName,
            inventoryId: set.inventoryId,
            inventoryName: set.inventoryName,
            artId: part.artId,
            itemId: part.itemId,
            label: part.name,
            quantity: part.itemId != null ? 1 : part.quantity,
            needId: needFor(part.name),
        })
    }
    return next
}

/**
 * Whether a set can be picked once more: not where every free set is picked already, and not where one of
 * its single pieces is on the list already, since a piece goes out once whatever asks for it.
 */
export function canPickSet(entries: readonly CollectedEntry[], picked: readonly PickedSet[], set: SetOffer): boolean {
    const count = picked.find(entry => entry.stationId === set.stationId && entry.setId === set.setId)?.count ?? 0
    if (count >= set.availableCount) return false
    return set.parts.every(part => part.itemId == null
        || !entries.some(entry => entry.key === entryKey(set.stationId, set.inventoryId, null, part.itemId)))
}

/** The picked sets once one more is picked: a set picked again counts once more. */
export function withPicked(picked: readonly PickedSet[], set: SetOffer): PickedSet[] {
    const same = picked.find(entry => entry.stationId === set.stationId && entry.setId === set.setId)
    if (!same) return [...picked, {stationId: set.stationId, setId: set.setId, name: set.name, count: 1}]
    return picked.map(entry => entry === same ? {...entry, count: entry.count + 1} : entry)
}

/**
 * The first message of the request to one station, naming the sets it was made of as the request list
 * names them ("2x Zeltpaket, 1x Funkpaket"), or an empty text where no set went into it.
 */
export function setsMessage(picked: readonly PickedSet[], stationId: string): string {
    return picked
        .filter(entry => entry.stationId === stationId)
        .map(entry => `${entry.count}x ${entry.name}`)
        .join(', ')
}
