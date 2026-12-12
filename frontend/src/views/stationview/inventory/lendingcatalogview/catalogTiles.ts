/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {ProductSummary, RemoteKindTile, RemoteSetTile} from '@/api/generated/schema'

/** One tile of the catalog: a product, one of its sets or a kind a search reached, with the name it sorts by. */
export interface CatalogTile {
    key: string
    summary: ProductSummary
    set?: RemoteSetTile
    kind?: RemoteKindTile
    name: string
}

/**
 * The tiles of one product: the product itself, then a tile for each kind a search reached it through, best match
 * first, then a tile for each of its sets in their order.
 */
export function tilesOf(summary: ProductSummary): CatalogTile[] {
    const key = `${summary.stationId}-${summary.product.inventoryId}`
    return [
        {key, summary, name: summary.product.name},
        ...(summary.product.matchedKinds ?? []).map(kind => ({key: `${key}-kind-${kind.artId}`, summary, kind, name: kind.name})),
        ...summary.product.sets.map(set => ({key: `${key}-set-${set.setId}`, summary, set, name: set.name})),
    ]
}
