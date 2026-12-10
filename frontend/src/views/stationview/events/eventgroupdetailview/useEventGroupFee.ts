/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed} from 'vue'
import type {EventGroupDetail} from '@/api/generated/schema'
import {keepEventFee} from '@/api/finance'
import {useSession} from '@/composables/useSession'
import {useSignUpPayments} from '@/composables/useSignUpPayments'
import {feeDatesOfParts} from '../eventshared/feeDates'
import {owesOpenFee, type QueueFee} from '../eventshared/useQueueActions'

/**
 * The fee of an event group for turning its sign-ups down: the group's fee hangs on its first part, so whoever
 * denies a confirmed sign-up that still owes it there, open or paid in part, is offered to keep it owed. How far each
 * member paid is read the way the sign-up lists read it, for whoever handles the group's sign-ups.
 *
 * @param detail the event group with its parts, read anew after every change
 * @return the fee, keyed by member as the group's sign-ups are
 */
export function useEventGroupFee(detail: () => EventGroupDetail): QueueFee {
    const {stationTimezone} = useSession()
    const firstPart = computed(() => feeDatesOfParts(detail().parts, stationTimezone.value)[0] ?? null)
    const {payments} = useSignUpPayments(
        () => ({id: firstPart.value?.eventId ?? 0, categoryId: detail().categoryId}),
        () => firstPart.value?.date ?? null,
        detail)

    return {
        owes: memberId => owesOpenFee(payments.value.get(memberId)),
        keep: async memberId => {
            const part = firstPart.value
            if (part) await keepEventFee(part.eventId, part.date, memberId)
        },
    }
}
