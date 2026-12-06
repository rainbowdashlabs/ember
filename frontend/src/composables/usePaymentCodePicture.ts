/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {onBeforeUnmount, ref, watch, type Ref} from 'vue'
import {getPaymentCode, type PaymentCodeQuery} from '@/api/finance'

/**
 * The payment code picture a dialog shows. The picture is fetched with the reader's session and shown from a local
 * address, which is given back as soon as another picture replaces it, the dialog closes or the dialog goes away.
 *
 * <p>Unlike an authenticated image, a refusal is not swallowed: drawing rejects with it and the picture before stays,
 * so the dialog decides whether to show the refusal or to show no picture.
 *
 * @param open whether the dialog is open; a picture arriving while it is closed is given back at once
 */
export function usePaymentCodePicture(open: Ref<boolean>) {
    const picture = ref<string | null>(null)
    let mounted = true

    /** Gives the local address of the picture back and shows none. */
    function release() {
        if (picture.value) URL.revokeObjectURL(picture.value)
        picture.value = null
    }

    /**
     * Fetches the code drawn at the path and shows it in place of the one before, unless the dialog has closed or
     * gone by the time it arrives.
     *
     * @param path  where the code is drawn, below the API prefix
     * @param query the amount and the purpose to fill in
     */
    async function draw(path: string, query: PaymentCodeQuery): Promise<void> {
        const code = await getPaymentCode(path, query)
        const address = URL.createObjectURL(code)
        if (!mounted || !open.value) {
            URL.revokeObjectURL(address)
            return
        }
        release()
        picture.value = address
    }

    watch(open, isOpen => {
        if (!isOpen) release()
    })

    onBeforeUnmount(() => {
        mounted = false
        release()
    })

    return {picture, draw, release}
}
