/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CatalogSource} from '@/components/lending/catalogSource'
import {publicCatalogSource} from '@/components/lending/publicCatalogSource'

/**
 * A station's public rental as a page block shows it: all of it, or only the products the block names.
 *
 * <p>The block names products by their inventory. A product the rental no longer offers is simply not in the answer,
 * so a block keeps working when the station stops renting one thing out; it shows the rest.
 *
 * @param stationUid   the station whose page holds the block
 * @param inventoryIds the products the block names, every product the rental offers where none are named
 */
export function rentalCatalogCellSource(stationUid: string, inventoryIds: readonly number[] | null | undefined): CatalogSource {
    const source = publicCatalogSource(stationUid, stationUid)
    const named = new Set(inventoryIds ?? [])
    if (named.size === 0) return source
    return {
        ...source,
        listProducts: async filter => {
            const list = await source.listProducts(filter)
            return {...list, products: list.products.filter(entry => named.has(entry.product.inventoryId))}
        },
    }
}
