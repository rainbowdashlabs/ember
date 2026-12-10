/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CartLineView, CartView, NewCartLine} from '@/api/generated/schema'
import type {CatalogCart} from './catalogSource'

/** A list with nothing on it and no days. */
export function emptyList(): CartView {
    return {dateFrom: null, dateTo: null, occasion: '', note: '', estimateCents: null, lines: []}
}

function sameRow(line: CartLineView, next: NewCartLine): boolean {
    return line.inventoryId === next.inventoryId
        && line.artId === (next.artId ?? null)
        && line.itemId === (next.itemId ?? null)
        && line.setId === (next.setId ?? null)
}

/** Where a list held outside the server starts from, and what it does after every change. */
export interface DraftCartOptions {
    /** The list as it was left, where it was kept. */
    initial?: CartView
    /** Called with the list after every change, to keep it somewhere. */
    saved?: (list: CartView) => void
}

/**
 * A list held outside the server: in the page for a loan a manager puts together for a member, or in the browser for
 * a guest. It checks nothing and is never sent as it is; whoever holds it turns its lines into what is sent.
 *
 * @param stationUid the station whose gear it holds
 * @param options    where it starts and where it is kept
 */
export function draftCatalogCart(stationUid: string, options: DraftCartOptions = {}): CatalogCart {
    let list = options.initial ?? emptyList()
    let nextId = Math.max(0, ...list.lines.map(line => line.id)) + 1

    function kept(next: CartView): Promise<CartView> {
        list = next
        options.saved?.(list)
        return Promise.resolve(list)
    }

    function changed(lines: CartLineView[]): Promise<CartView> {
        return kept({...list, lines})
    }

    return {
        read: () => Promise.resolve(list),
        add: line => {
            const quantity = line.quantity ?? 1
            const held = list.lines.find(entry => sameRow(entry, line))
            if (held) return changed(list.lines.map(entry => entry === held ? {...entry, quantity: entry.quantity + quantity} : entry))
            return changed([...list.lines, {
                id: nextId++,
                stationId: stationUid,
                stationName: '',
                inventoryId: line.inventoryId ?? 0,
                inventoryName: line.inventoryName ?? '',
                artId: line.artId ?? null,
                itemId: line.itemId ?? null,
                setId: line.setId ?? null,
                lineName: line.lineName ?? '',
                pictureKey: line.pictureKey ?? null,
                quantity,
                priceCents: null,
                priceUnit: null,
                priceNote: null,
            }])
        },
        setQuantity: (lineId, quantity) => changed(list.lines.map(entry => entry.id === lineId ? {...entry, quantity} : entry)),
        remove: lineId => changed(list.lines.filter(entry => entry.id !== lineId)),
        setDetails: details => kept({
            ...list,
            dateFrom: details.dateFrom ?? null,
            dateTo: details.dateTo ?? null,
            occasion: details.occasion ?? '',
            note: details.note ?? '',
        }),
        check: () => Promise.resolve([]),
        checkout: () => Promise.reject(new Error('A list held outside the server is not sent as it is.')),
    }
}
