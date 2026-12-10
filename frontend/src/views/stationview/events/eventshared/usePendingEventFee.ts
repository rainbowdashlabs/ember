/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'
import {createEventFee} from '@/api/finance'
import {eventFeeRequest, type DuesPlanDraft} from '@/components/finance/dues'

/**
 * A fee drafted in the editor of an appointment or event group before it is saved, asked once it exists. Asked once,
 * the draft is let go, so a save tried again after a later part failed does not ask it twice.
 */
export function usePendingEventFee() {
    const pending = ref<DuesPlanDraft | null>(null)

    /**
     * Asks the drafted fee, if there is one.
     *
     * @param eventId the appointment the fee hangs on, the first part of an event group
     * @param date    the date of it the fee is asked on
     */
    async function askOn(eventId: number, date: string): Promise<void> {
        if (pending.value === null) return
        await createEventFee(eventFeeRequest(pending.value, eventId, date))
        pending.value = null
    }

    return {pending, askOn}
}
