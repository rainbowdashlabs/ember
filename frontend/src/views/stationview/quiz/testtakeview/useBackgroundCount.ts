/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {onMounted, onUnmounted, type Ref} from 'vue'

/**
 * Counts every time the page of a running attempt goes to the background, by another app, another tab or a
 * locked screen. A count that cannot be sent right away, offline for example, is kept and sent once the page is
 * back or the network returns, so a switch made without a connection still counts. A count the server refuses,
 * for an attempt handed in or freed meanwhile, is dropped rather than sent again and again.
 */
export function useBackgroundCount(
    attemptId: Ref<number | null>,
    running: Ref<boolean>,
    send: (attemptId: number) => Promise<unknown>,
) {
    let pending = 0
    let sending = false

    async function flush() {
        if (sending) return
        sending = true
        try {
            while (pending > 0 && attemptId.value !== null) {
                await send(attemptId.value)
                pending--
            }
        } catch (e) {
            if (refused(e)) pending = 0
        } finally {
            sending = false
        }
    }

    function refused(e: unknown): boolean {
        const status = (e as {response?: {status?: number}} | null)?.response?.status
        return typeof status === 'number' && status >= 400 && status < 500
    }

    function onVisibilityChange() {
        if (document.visibilityState === 'hidden' && running.value && attemptId.value !== null) pending++
        void flush()
    }

    function onOnline() {
        void flush()
    }

    onMounted(() => {
        document.addEventListener('visibilitychange', onVisibilityChange)
        window.addEventListener('online', onOnline)
    })
    onUnmounted(() => {
        document.removeEventListener('visibilitychange', onVisibilityChange)
        window.removeEventListener('online', onOnline)
    })

    return {
        /** How many switches wait to be sent, for tests. */
        pendingCount: () => pending,
    }
}
