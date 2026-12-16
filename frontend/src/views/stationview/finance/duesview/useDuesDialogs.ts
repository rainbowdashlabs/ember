/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'
import type {FinanceDuesEntry} from '@/api/generated/schema'

/** Which dues dialog is open, and for which dues. */
export type DuesDialog = 'pay' | 'payments' | 'amount' | 'waive'

/**
 * The dues a page acts on and the dialog open for them, one at a time.
 */
export function useDuesDialogs() {
    const target = ref<FinanceDuesEntry | null>(null)
    const payOpen = ref(false)
    const paymentsOpen = ref(false)
    const amountOpen = ref(false)
    const waiveOpen = ref(false)

    function openFor(entry: FinanceDuesEntry, dialog: DuesDialog) {
        target.value = entry
        payOpen.value = dialog === 'pay'
        paymentsOpen.value = dialog === 'payments'
        amountOpen.value = dialog === 'amount'
        waiveOpen.value = dialog === 'waive'
    }

    return {target, payOpen, paymentsOpen, amountOpen, waiveOpen, openFor}
}
