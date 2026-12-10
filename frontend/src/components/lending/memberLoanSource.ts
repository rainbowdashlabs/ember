/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CartLineView, CartView, MemberLoanLine, NewCartLine} from '@/api/generated/schema'
import {ownCatalogSource, type CatalogCart, type CatalogListLabels, type CatalogSource} from './catalogSource'

/** The key of the list a manager puts together for a member, apart from the manager's own lists. */
export const MEMBER_LOAN_KEY = 'member-loan'

function emptyList(): CartView {
    return {dateFrom: null, dateTo: null, occasion: '', note: '', estimateCents: null, lines: []}
}

function sameRow(line: CartLineView, next: NewCartLine): boolean {
    return line.inventoryId === next.inventoryId
        && line.artId === (next.artId ?? null)
        && line.itemId === (next.itemId ?? null)
        && line.setId === (next.setId ?? null)
}

/**
 * A list held only in the page, for a loan a manager puts together for a member before it exists. It is never sent
 * as it is: the dialog turns its lines into the loan.
 *
 * @param stationUid the station whose gear it holds
 */
export function draftCatalogCart(stationUid: string): CatalogCart {
    let list = emptyList()
    let nextId = 1

    function changed(lines: CartLineView[]): Promise<CartView> {
        list = {...list, lines}
        return Promise.resolve(list)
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
        setDetails: details => {
            list = {
                ...list,
                dateFrom: details.dateFrom ?? null,
                dateTo: details.dateTo ?? null,
                occasion: details.occasion ?? '',
                note: details.note ?? '',
            }
            return Promise.resolve(list)
        },
        check: () => Promise.resolve([]),
        checkout: () => Promise.reject(new Error('A member loan is made by the dialog, not by sending its list.')),
    }
}

/**
 * The station's own gear at the members' level, as a manager lends it to a member: read like the members' catalog,
 * with a list of its own that lives only as long as the dialog.
 *
 * @param stationUid the manager's own station
 */
export function memberLoanSource(stationUid: string): CatalogSource {
    const own = ownCatalogSource(stationUid)
    return {
        ...own,
        key: MEMBER_LOAN_KEY,
        cart: draftCatalogCart(stationUid),
        labels: {...own.labels, list: MEMBER_LOAN_LIST_LABELS},
    }
}

/** The list of a loan a manager puts together for a member. */
const MEMBER_LOAN_LIST_LABELS: CatalogListLabels = {
    add: 'lendToMember.add',
    addPiece: 'lendToMember.addPiece',
    inCart: 'lendToMember.inCart',
    pieceInCart: 'lendToMember.pieceInCart',
    setsInCartOne: 'lendToMember.setsInCartOne',
    setsInCart: 'lendToMember.setsInCart',
    stationInCart: 'lendToMember.stationInCart',
    empty: 'lendToMember.noLines',
    remove: 'lendToMember.remove',
    groupTitle: 'lendToMember.lines',
}

/** The lines of a loan for a member, from what the dialog's list holds. */
export function memberLoanLines(lines: readonly CartLineView[]): MemberLoanLine[] {
    // TODO: sets are not offered in the dialog yet; a member loan line has no set to name.
    return lines.map(line => ({inventoryId: line.inventoryId, artId: line.artId, itemId: line.itemId, quantity: line.quantity}))
}
