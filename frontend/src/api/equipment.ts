/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {
    CollectedLine,
    EquipmentChoices,
    EquipmentHandover,
    EquipmentNeed,
    KindOffers,
    NeedCoverage,
    NeedRequest,
    NeedUpdate,
    Recommendation,
    Reservation,
    ReservationAsk,
    RecheckResponse,
} from './generated/schema'

/** A day either way, which is the ordinary case and what a new line starts with. */
export const DEFAULT_LEAD_MINUTES = 24 * 60

export async function list(eventId: number): Promise<EquipmentNeed[]> {
    const res = await client.get<EquipmentNeed[]>(`/events/${eventId}/equipment`)
    return res.data
}

export async function coverage(eventId: number, date: string): Promise<NeedCoverage[]> {
    const res = await client.get<NeedCoverage[]>(`/events/${eventId}/equipment/coverage`, {params: {date}})
    return res.data
}

/** What the station has free of its own gear per kind and as whole sets on one date of an appointment. */
export async function ownOffers(eventId: number, date: string): Promise<KindOffers> {
    const res = await client.get<KindOffers>(`/events/${eventId}/equipment/own-offers`, {params: {date}})
    return res.data
}

/** The own gear set aside for one date of an appointment. */
export async function reservations(eventId: number, date: string): Promise<Reservation[]> {
    const res = await client.get<Reservation[]>(`/events/${eventId}/equipment/reservations`, {params: {date}})
    return res.data
}

/**
 * Sets own gear aside for one date of an appointment, all parts or none: one offer, or every part of a set. Each part
 * is a number of a kind or inventory, or chosen pieces, and may name the line it answers.
 */
export async function reserve(eventId: number, date: string, parts: ReservationAsk[]): Promise<Reservation[]> {
    const res = await client.post<Reservation[]>(`/events/${eventId}/equipment/reservations`, {parts}, {params: {date}})
    return res.data
}

/** Gives back own gear set aside for an appointment. */
export async function releaseReservation(eventId: number, reservationId: number): Promise<void> {
    await client.delete(`/events/${eventId}/equipment/reservations/${reservationId}`)
}

/** What a line of the appointment can ask for, readable by whoever may edit the appointment. */
export async function choices(eventId: number): Promise<EquipmentChoices> {
    const res = await client.get<EquipmentChoices>(`/events/${eventId}/equipment/choices`)
    return res.data
}

export async function add(eventId: number, payload: NeedRequest): Promise<EquipmentNeed> {
    const res = await client.post<EquipmentNeed>(`/events/${eventId}/equipment`, payload)
    return res.data
}

export async function update(eventId: number, needId: number, payload: NeedUpdate): Promise<void> {
    await client.put(`/events/${eventId}/equipment/${needId}`, payload)
}

export async function reorder(eventId: number, needIds: number[]): Promise<void> {
    await client.put(`/events/${eventId}/equipment/order`, {needIds})
}

export async function remove(eventId: number, needId: number): Promise<void> {
    await client.delete(`/events/${eventId}/equipment/${needId}`)
}

export async function handovers(eventId: number, date: string): Promise<EquipmentHandover[]> {
    const res = await client.get<EquipmentHandover[]>(`/events/${eventId}/equipment/handovers`, {params: {date}})
    return res.data
}

export async function handOver(
    eventId: number,
    needId: number,
    date: string,
    itemIds: number[],
): Promise<EquipmentHandover[]> {
    const res = await client.post<EquipmentHandover[]>(
        `/events/${eventId}/equipment/${needId}/handovers`,
        {itemIds},
        {params: {date}},
    )
    return res.data
}

export async function handBack(eventId: number, handoverId: number): Promise<void> {
    await client.delete(`/events/${eventId}/equipment/handovers/${handoverId}`)
}

export async function recommendations(itemId: number): Promise<Recommendation[]> {
    const res = await client.get<Recommendation[]>('/equipment/recommendations', {params: {itemId}})
    return res.data
}

/**
 * Counts a collected list again against what the partners have free now, and returns how many requests
 * it will turn into.
 */
export async function checkCollected(from: string, to: string, lines: CollectedLine[]): Promise<RecheckResponse> {
    const res = await client.post<RecheckResponse>('/equipment/collected', {from, to, lines})
    return res.data
}
