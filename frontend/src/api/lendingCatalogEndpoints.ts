/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {ProductDetail, ProductList, RemoteLendingDocument, RemoteProductDays} from './generated/schema'

/**
 * Where a lending catalog is addressed. Partner stations' gear is listed below one address and reached per
 * station, so the station travels in the address of a product and of a photo; a catalog of one station's own gear
 * leaves it out, since its address already names the station.
 */
export interface CatalogBases {
    /** The address of the list of products. */
    products: string
    /** The address of one product of a station. */
    product(stationId: string, inventoryId: number): string
    /** The address of a photo of a station's gear, by its key. */
    picture(stationId: string, pictureKey: string): string
    /** Query parameters every call and every address of the catalog carries, such as the level it is read at. */
    query?: Record<string, string>
}

/** The days the catalog is asked for; without them it answers for today. */
export interface CatalogWindow {
    from?: string
    to?: string
}

/** What the list of products is narrowed to: the days and a search. */
export interface CatalogFilter extends CatalogWindow {
    q?: string
}

/** The catalog of what partner stations lend to this one, fetched through this station. */
export const PARTNER_CATALOG: CatalogBases = {
    products: '/federated/lending/products',
    product: (stationId, inventoryId) => `/federated/lending/products/${stationId}/${inventoryId}`,
    picture: (stationId, pictureKey) => `/federated/lending/pictures/${stationId}/${encodeURIComponent(pictureKey)}`,
}

/** The station's own catalog for its members, which names no station since it is always the member's own. */
export const OWN_CATALOG: CatalogBases = {
    products: '/lending/own/products',
    product: (_stationId, inventoryId) => `/lending/own/products/${inventoryId}`,
    picture: (_stationId, pictureKey) => `/lending/own/pictures/${encodeURIComponent(pictureKey)}`,
}

/** The query parameters of a catalog call: only the filters given. */
export function catalogParams(filter: CatalogFilter | undefined): Record<string, string> {
    const params: Record<string, string> = {}
    if (filter?.q) params.q = filter.q
    if (filter?.from) params.from = filter.from
    if (filter?.to) params.to = filter.to
    return params
}

/**
 * The calls a catalog page, a product page and its calendar make, addressed below the bases given. Every catalog
 * offers the same calls under the same names, whoever borrows from it.
 *
 * @param bases where the calls are addressed
 */
export function catalogEndpoints(bases: CatalogBases) {
    const fixed = bases.query ?? {}
    const withFixed = (params: Record<string, string>) => ({...fixed, ...params})
    const addressed = (path: string, params: Record<string, string> = {}) => {
        const query = new URLSearchParams(withFixed(params)).toString()
        return query ? `${path}?${query}` : path
    }
    return {
        /** What the catalog offers, one product per inventory; best match first where something was searched. */
        listProducts: async (filter?: CatalogFilter): Promise<ProductList> =>
            (await client.get<ProductList>(bases.products, {params: withFixed(catalogParams(filter))})).data,
        /** One product with its kinds, sets, single pieces and where the gear is kept. */
        getProduct: async (stationId: string, inventoryId: number, window?: CatalogWindow): Promise<ProductDetail> =>
            (await client.get<ProductDetail>(bases.product(stationId, inventoryId), {params: withFixed(catalogParams(window))})).data,
        /** What is free of a product on each day of a month, as `yyyy-MM`; of one piece where given. */
        getProductDays: async (stationId: string, inventoryId: number, month: string, itemId?: number): Promise<RemoteProductDays> => {
            const params: Record<string, string> = {month}
            if (itemId != null) params.itemId = String(itemId)
            return (await client.get<RemoteProductDays>(`${bases.product(stationId, inventoryId)}/days`, {params: withFixed(params)})).data
        },
        /** The documents shown with the kinds and single pieces of a product. */
        listProductDocuments: async (stationId: string, inventoryId: number): Promise<RemoteLendingDocument[]> =>
            (await client.get<RemoteLendingDocument[]>(addressed(`${bases.product(stationId, inventoryId)}/documents`))).data,
        /** Where one of those documents is downloaded from. */
        productDocumentUrl: (stationId: string, inventoryId: number, documentId: number): string =>
            addressed(`${bases.product(stationId, inventoryId)}/documents/${documentId}/file`),
        /** Where a photo of the catalog's gear is fetched, at the side given or as stored. */
        pictureUrl: (stationId: string, pictureKey: string, size?: number): string =>
            addressed(bases.picture(stationId, pictureKey), size ? {size: String(size)} : {}),
    }
}

/** The calls on one catalog. */
export type CatalogEndpoints = ReturnType<typeof catalogEndpoints>
