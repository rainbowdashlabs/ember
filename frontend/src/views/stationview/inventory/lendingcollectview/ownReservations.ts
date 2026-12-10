/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {KindOffer, NeedCoverage, ReservationAsk, SetOffer} from '@/api/generated/schema'

/**
 * How much of a line nothing firm answers yet: neither own gear reserved for it, nor gear borrowed or asked of a
 * partner. Free own stock the line counts is not firm, since nothing holds it for the appointment.
 *
 * @param line the line with its coverage
 */
export function unreserved(line: NeedCoverage): number {
    return Math.max(0, line.need.quantity - line.reserved - line.borrowed - line.outstanding)
}

/**
 * The line of the appointment an own offer answers by its gear, among the lines something is still unreserved
 * of: the line asking for that kind, or for a
 * number out of that inventory where the offer is no kind. Null where no line asks for it.
 *
 * @param open  the lines still lacking something
 * @param offer the own offer picked
 */
export function lineAskingFor(open: readonly NeedCoverage[], offer: KindOffer): NeedCoverage | null {
    return open.filter(line => unreserved(line) > 0).find(line => (offer.artId != null
        ? line.need.artId === offer.artId
        : line.need.inventoryId === offer.inventoryId && line.need.artId == null && line.need.itemId == null)) ?? null
}

/**
 * What picking an own offer sets aside: as many of the line it answers as nothing firm answers yet, at least one
 * and at most what is free. The line is the one chosen on the page, a substitute's included, or else the one asking for the
 * offer's gear. A number out of an inventory's single pieces is sent as a number; the server sets aside that many
 * of the free pieces.
 *
 * @param offer  the own offer
 * @param chosen the line chosen on the page, or null to take the one asking for the offer's gear
 * @param open   the appointment's lines for the date
 */
export function offerReservation(offer: KindOffer, chosen: NeedCoverage | null, open: readonly NeedCoverage[]): ReservationAsk {
    const line = chosen ?? lineAskingFor(open, offer)
    const quantity = Math.max(1, Math.min(offer.availableCount, line ? unreserved(line) : 1))
    return {inventoryId: offer.inventoryId, artId: offer.artId, quantity, itemIds: null, needId: line?.need.id ?? null}
}

/**
 * What picking an own set sets aside, as one request: a number of each kind or each chosen piece, each part
 * answering the line that asks for its kind or piece where one does.
 *
 * @param set  the own set
 * @param open the lines still lacking something
 */
export function setReservation(set: SetOffer, open: readonly NeedCoverage[]): ReservationAsk[] {
    return set.parts.map(part => {
        const line = open.find(entry => (part.itemId != null
            ? entry.need.itemId === part.itemId
            : part.artId != null && entry.need.artId === part.artId)) ?? null
        return part.itemId != null
            ? {inventoryId: set.inventoryId, artId: null, quantity: null, itemIds: [part.itemId], needId: line?.need.id ?? null}
            : {inventoryId: set.inventoryId, artId: part.artId, quantity: part.quantity, itemIds: null, needId: line?.need.id ?? null}
    })
}
