/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {glyphFor, type Glyph} from '@/util/glyph'

/** How offered gear is drawn in a list: its photo where it has one, and its icon. */
export interface OfferLook {
    pictureSrc: string | null
    glyph: Glyph
}

/** What an offer is drawn from: its station, its photo, and its icon where it has no photo. */
export interface OfferLookSource {
    stationId: string
    pictureKey: string | null
    icon: string | null
    color: string | null
    homogeneous: boolean
}

/** Where the catalog an offer comes from serves a photo of a station's gear. */
export type OfferPictureUrl = (stationId: string, pictureKey: string, size?: number) => string

/**
 * The photo and the icon an offer is shown with, both resolved by the lending station: the kind's where the
 * kind has them, otherwise the inventory's.
 *
 * @param offer      what the station offers
 * @param pictureUrl where the catalog the offer comes from serves its photos
 * @param size       the side of the photo wanted
 */
export function offerLook(offer: OfferLookSource, pictureUrl: OfferPictureUrl, size = 64): OfferLook {
    return {
        pictureSrc: offer.pictureKey ? pictureUrl(offer.stationId, offer.pictureKey, size) : null,
        glyph: glyphFor({icon: offer.icon, color: offer.color, homogeneous: offer.homogeneous}),
    }
}
