/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Ref} from 'vue'
import type {EnrichedFederationRegistration, RegistrationResponse, SignUpPaymentState} from '@/api/generated/schema'
import {keepEventFee} from '@/api/finance'
import type {Failure} from '@/util/failure'
import type {Places} from '@/util/eventPlaces'
import {appointmentStatuses, owesOpenFee, useQueueActions, type QueueFee} from '../eventshared/useQueueActions'
import {appointmentQueueRoutes} from '../eventshared/queueRoutes'

/**
 * The fee a member's sign-up owes on an appointment date, for turning the sign-up down: one still open or paid in
 * part is let go unless whoever denies keeps it owed.
 *
 * @param registrations the sign-ups of the date
 * @param payments      how far each member paid, by member id, as the list of sign-ups shows it
 * @param eventId       the appointment
 * @param date          the date on screen
 */
function registrationFee(
    registrations: () => readonly RegistrationResponse[],
    payments: Readonly<Ref<ReadonlyMap<number, SignUpPaymentState>>>,
    eventId: () => number,
    date: () => string | null,
): QueueFee {
    const memberOf = (id: number) => registrations().find(registration => registration.id === id)?.memberId

    return {
        owes: id => {
            const memberId = memberOf(id)
            return owesOpenFee(memberId === undefined ? undefined : payments.value.get(memberId))
        },
        keep: async id => {
            const memberId = memberOf(id)
            const day = date()
            if (memberId === undefined || !day) return
            await keepEventFee(eventId(), day, memberId)
        },
    }
}

/** What {@link useDateQueueActions} decides the sign-ups of one appointment date with. */
export interface DateQueue {
    places: () => Places | null
    reload: () => Promise<void>
    failure: Ref<Failure | null>
    registrations: () => readonly RegistrationResponse[]
    partners: () => readonly EnrichedFederationRegistration[]
    payments: Readonly<Ref<ReadonlyMap<number, SignUpPaymentState>>>
    eventId: () => number
    date: () => string | null
}

/**
 * Deciding the sign-ups of one appointment date and keeping its waiting list, each followed by reading the list back.
 *
 * <p>The two are answered for separately. A decision the server took, followed by a refresh that failed, used to show
 * that the decision had been refused, and whoever read that pressed the button again. Turning down a member who owes
 * a fee asks whether the fee stays owed.
 */
export function useDateQueueActions(queue: DateQueue) {
    return useQueueActions(queue.places, queue.reload, queue.failure, appointmentQueueRoutes,
        appointmentStatuses(() => [...queue.registrations()], () => [...queue.partners()]),
        registrationFee(queue.registrations, queue.payments, queue.eventId, queue.date))
}
