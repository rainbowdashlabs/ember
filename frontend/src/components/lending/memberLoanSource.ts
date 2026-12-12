/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CartLineView, MemberLoanLine} from '@/api/generated/schema'
import {ownCatalogSource, type CatalogListLabels, type CatalogSource} from './catalogSource'
import {draftCatalogCart} from './draftCart'

/** The key of the list a manager puts together for a member, apart from the manager's own lists. */
export const MEMBER_LOAN_KEY = 'member-loan'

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
        cart: {
            ...draftCatalogCart(stationUid),
            checkout: () => Promise.reject(new Error('A member loan is made by the dialog, not by sending its list.')),
        },
        labels: {...own.labels, list: DIALOG_LIST_LABELS},
    }
}

/** The list of a loan a manager puts together in a dialog, for a member or a guest. */
export const DIALOG_LIST_LABELS: CatalogListLabels = {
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
