/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {catalogEndpoints, OWN_CATALOG} from '@/api/lendingCatalogEndpoints'
import {ownCatalogSource, type CatalogSource} from './catalogSource'
import {draftCatalogCart} from './draftCart'
import {DIALOG_LIST_LABELS} from './memberLoanSource'

/** The key of the list a manager puts together for a guest, apart from every other list. */
export const GUEST_LOAN_KEY = 'guest-loan'

/**
 * The station's own gear at the public level, as a manager lends it to a guest: read through the station's own
 * catalog asked for the public level, with the real counts and the public prices, whether the public rental is open
 * or not, and with a list of its own that lives only as long as the dialog.
 *
 * @param stationUid the manager's own station
 */
export function guestLoanSource(stationUid: string): CatalogSource {
    const own = ownCatalogSource(stationUid)
    return {
        ...own,
        ...catalogEndpoints({...OWN_CATALOG, query: {audience: 'PUBLIC'}}),
        key: GUEST_LOAN_KEY,
        cart: {
            ...draftCatalogCart(stationUid),
            checkout: () => Promise.reject(new Error('A guest loan is made by the dialog, not by sending its list.')),
        },
        labels: {...own.labels, list: DIALOG_LIST_LABELS},
    }
}
