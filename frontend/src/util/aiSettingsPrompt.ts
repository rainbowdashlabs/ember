/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {browserShallowRef} from '@/util/browserState'

/** Whether the AI settings prompt is on screen. */
const open = browserShallowRef(false)
const waiters = browserShallowRef<((saved: boolean) => void)[]>([])

/**
 * Opens the AI settings and resolves once they are closed: true when a key was saved, false when the reader closed
 * them without. Calls made while the prompt is open share its outcome.
 */
export function requestAiSettings(): Promise<boolean> {
    open.value = true
    return new Promise<boolean>(resolve => {
        waiters.value = [...waiters.value, resolve]
    })
}

/** UI side of the prompt: whether it shows, and how it is settled. */
export function useAiSettingsPrompt() {
    function settle(saved: boolean) {
        const pending = waiters.value
        waiters.value = []
        open.value = false
        pending.forEach(resolve => resolve(saved))
    }

    return {
        open,
        saved: () => settle(true),
        dismissed: () => settle(false),
    }
}
