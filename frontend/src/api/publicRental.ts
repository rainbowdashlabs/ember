/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'

// TODO: switch these three types to the generated ones once the public availability route exists.

/** How one line of a list stands on one day: whether its number fits, and how many would at most. */
export interface RentalLineAvailability {
    target: string
    fits: boolean
    /** The most of the line free that day, never above the number asked for nor the maximum per request. */
    upTo: number
}

/** One day of the public availability: closed, or how each line asked for stands. */
export interface RentalDayAvailability {
    day: string
    /** Whether nothing can be rented that day: too short a notice, a block, or past the booking horizon. */
    closed: boolean
    lines: RentalLineAvailability[]
}

/** The public availability of a list over some days. */
export interface RentalAvailability {
    days: RentalDayAvailability[]
}

/** One line a list asks the availability for: the gear and how many of it. */
export interface RentalLineRequest {
    target: string
    quantity: number
}

/** The most days one availability call spans. */
export const RENTAL_AVAILABILITY_MAX_DAYS = 62

/** Asks for the availability of a list from one day to another, both included. */
export type RentalAvailabilityFetch = (from: string, to: string, lines: RentalLineRequest[]) => Promise<RentalAvailability>

/** The gear a line of a list asks for: a whole set, one piece, a kind, or the copies of an inventory. */
export interface RentalLineGear {
    inventoryId: number
    artId: number | null
    itemId: number | null
    setId: number | null
}

/**
 * The target that identifies a line to the availability route.
 *
 * @param gear what the line asks for
 */
export function rentalTarget(gear: RentalLineGear): string {
    if (gear.setId != null) return `set-${gear.setId}`
    if (gear.itemId != null) return `item-${gear.itemId}`
    if (gear.artId != null) return `art-${gear.artId}`
    return `inventory-${gear.inventoryId}`
}

/**
 * The public availability of a station's rental, for the calendar of a guest's list.
 *
 * @param stationUid the renting station
 */
export function rentalAvailability(stationUid: string): RentalAvailabilityFetch {
    return async (from, to, lines) => {
        const params = {from, to, lines: lines.map(line => `${line.target}:${line.quantity}`).join(',')}
        const res = await client.get<RentalAvailability>(`/public/station/${stationUid}/rental/availability`, {params})
        return res.data
    }
}
