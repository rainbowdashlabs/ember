/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {AvailabilityDay, LineFit, PublicEstimate, PublicTerms, RentalAsk} from './generated/schema'

/** How one line of a list stands on one day: whether its number fits, and how many would at most. */
export type RentalLineAvailability = LineFit

/**
 * One day of the public availability: closed, or how each line asked for stands. The route answers only the days
 * that can be rented; a day it leaves out is closed.
 */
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
        const res = await client.get<AvailabilityDay[]>(`/public/station/${stationUid}/rental/availability`, {params})
        return {days: res.data.map(day => ({day: day.day, closed: false, lines: day.lines}))}
    }
}

/** What a guest agrees to and answers with a request at a station, and which days they may ask for. */
export async function getRentalTerms(stationUid: string): Promise<PublicTerms> {
    return (await client.get<PublicTerms>(`/public/station/${stationUid}/rental/terms`)).data
}

/**
 * The public prices of a list's lines and its non-binding total over the days. Each call counts against the
 * station's availability allowance, so it is asked once the list and its days have settled.
 */
export async function getRentalEstimate(stationUid: string, from: string, to: string, lines: RentalLineRequest[]): Promise<PublicEstimate> {
    const params = {from, to, lines: lines.map(line => `${line.target}:${line.quantity}`).join(',')}
    return (await client.get<PublicEstimate>(`/public/station/${stationUid}/rental/estimate`, {params})).data
}

/**
 * Sends a guest's request. It waits for the guest to confirm it through the mailed link; the server answers the
 * same whether it kept the request or not.
 */
export async function sendRentalRequest(stationUid: string, ask: RentalAsk): Promise<void> {
    await client.post(`/public/station/${stationUid}/rental/requests`, ask)
}

/** Confirms a guest's request by the link's token, which makes it a request to the station. */
export async function confirmRentalRequest(token: string): Promise<void> {
    await client.post(`/public/rental/${encodeURIComponent(token)}/confirmed`)
}
