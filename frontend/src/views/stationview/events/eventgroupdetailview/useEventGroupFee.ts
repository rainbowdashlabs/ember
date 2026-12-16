/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, watch} from 'vue'
import {StationModule, type EventGroupDetail, type SignUpPaymentState} from '@/api/generated/schema'
import {keepGroupFee, listGroupSignUpPayments} from '@/api/finance'
import {usePermissions} from '@/composables/usePermissions'
import {owesOpenFee, type QueueFee} from '../eventshared/useQueueActions'

/**
 * The fee of an event group for turning its sign-ups down: the group's own fee follows its sign-ups, so whoever
 * denies a confirmed sign-up that still owes it, open or paid in part, is offered to keep it owed. How far each member
 * paid is read for whoever handles the group's sign-ups while the station runs its events and finances, again after
 * every change of the group.
 *
 * @param detail the event group with its parts, read anew after every change
 * @return the fee, keyed by member as the group's sign-ups are
 */
export function useEventGroupFee(detail: () => EventGroupDetail): QueueFee {
    const {canHandleSignUps, isModuleEnabled} = usePermissions()
    const payments = ref<ReadonlyMap<number, SignUpPaymentState>>(new Map())
    let asked = 0

    watch(detail, async group => {
        const request = ++asked
        const reads = isModuleEnabled(StationModule.EVENTS) && isModuleEnabled(StationModule.FINANCE)
            && canHandleSignUps({categoryId: group.categoryId})
        if (!reads) {
            payments.value = new Map()
            return
        }
        const loaded = await listGroupSignUpPayments(group.eventGroup.id).catch(() => null)
        if (request !== asked) return
        payments.value = new Map((loaded?.members ?? []).map(each => [each.memberId, each.state]))
    }, {immediate: true})

    return {
        owes: memberId => owesOpenFee(payments.value.get(memberId)),
        keep: memberId => keepGroupFee(detail().eventGroup.id, memberId),
    }
}
