/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CartView, RentalAsk} from '@/api/generated/schema'
import {rentalTarget} from '@/api/publicRental'

/**
 * What a guest tells the station with a request: who they are, what for, the station's questions, the billing address
 * where the station invoices its rentals, and their consent.
 */
export type GuestDetails = Pick<RentalAsk, 'name' | 'mail' | 'phone' | 'occasion' | 'answers' | 'billingAddress' | 'consent' | 'website'>

/**
 * The request a guest sends: their details with the list's lines as the gear they name and how many, and the list's
 * days, the last one the first where only one was chosen.
 */
export function rentalAskOf(details: GuestDetails, list: CartView): RentalAsk {
    return {
        ...details,
        dateFrom: list.dateFrom,
        dateTo: list.dateTo ?? list.dateFrom,
        lines: list.lines.map(line => ({target: rentalTarget(line), quantity: line.quantity})),
    }
}
