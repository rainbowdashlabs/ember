/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {ProductSummary, RemoteSetTile} from '@/api/generated/schema'

/** One tile of the catalog: a product, or one of its sets, with the name it sorts by. */
export interface CatalogTile {
    key: string
    summary: ProductSummary
    set?: RemoteSetTile
    name: string
}

/** The tiles of one product: the product itself, then a tile for each of its sets in their order. */
export function tilesOf(summary: ProductSummary): CatalogTile[] {
    const key = `${summary.stationId}-${summary.product.inventoryId}`
    return [
        {key, summary, name: summary.product.name},
        ...summary.product.sets.map(set => ({key: `${key}-set-${set.setId}`, summary, set, name: set.name})),
    ]
}
