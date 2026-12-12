/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, watch, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {StationModule, type PartnerSignUpState, type SignUpPaymentState} from '@/api/generated/schema'
import {listSignUpPayments} from '@/api/finance'
import {usePermissions, type FiledUnder} from '@/composables/usePermissions'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * How far the sign-ups of a date paid, by member id, how far the sign-ups of partner stations' members stand on their
 * collective invoices, by registration id, and why they could not be read.
 */
export interface SignUpPayments {
    payments: Ref<ReadonlyMap<number, SignUpPaymentState>>
    partnerPayments: Ref<ReadonlyMap<number, PartnerSignUpState>>
    failure: Ref<Failure | null>
}

/**
 * How far each sign-up of one date of an appointment paid its fees, by member id, for whoever handles its
 * sign-ups (every sign-up, or those of the appointment's category) while the station runs its events and
 * finances; empty for everybody else and without a date. Read again whenever the appointment, its category, the
 * date or the sign-ups change; an answer for a date no longer in view is dropped, and a failed read is kept as a
 * failure to show.
 *
 * @param event   the appointment, with the category it is filed under
 * @param date    the date in view, or null
 * @param signUps anything that changes with the sign-ups, such as how many there are
 */
export function useSignUpPayments(event: () => FiledUnder & {id: number}, date: () => string | null, signUps: () => unknown): SignUpPayments {
    const {t} = useI18n()
    const {canHandleSignUps, isModuleEnabled} = usePermissions()
    const payments = ref<ReadonlyMap<number, SignUpPaymentState>>(new Map())
    const partnerPayments = ref<ReadonlyMap<number, PartnerSignUpState>>(new Map())
    const failure = ref<Failure | null>(null)
    let asked = 0

    /** Whether the station runs events and finances and the caller handles the sign-ups of the appointment. */
    function readsPayments(appointment: FiledUnder): boolean {
        return isModuleEnabled(StationModule.EVENTS) && isModuleEnabled(StationModule.FINANCE) && canHandleSignUps(appointment)
    }

    watch([() => event().id, () => event().categoryId, date, signUps], async ([id, categoryId, day]) => {
        const request = ++asked
        failure.value = null
        if (day === null || !readsPayments({categoryId})) {
            payments.value = new Map()
            partnerPayments.value = new Map()
            return
        }
        try {
            const loaded = await listSignUpPayments(id, day)
            if (request !== asked) return
            payments.value = new Map(loaded.members.map(each => [each.memberId, each.state]))
            partnerPayments.value = new Map(loaded.partners.map(each => [each.registrationId, each.state]))
        } catch (e) {
            if (request !== asked) return
            payments.value = new Map()
            partnerPayments.value = new Map()
            failure.value = describeFailure(e, t)
        }
    }, {immediate: true})
    return {payments, partnerPayments, failure}
}
