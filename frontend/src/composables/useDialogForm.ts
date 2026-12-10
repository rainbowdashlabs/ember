/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {watch, type Ref} from 'vue'
import {useAsyncAction} from './useAsyncAction'

/**
 * The life of a dialog that takes values and does one thing with them: each time it opens, the failure of an
 * earlier attempt is cleared and the fields are filled afresh; the action runs once at a time, closes the dialog when
 * it worked and then runs what follows it, such as reloading the page behind.
 *
 * @param open   whether the dialog is open
 * @param reset  fills the fields for a fresh start
 * @param action does what the dialog is for; it may leave the dialog open by returning `false`, so what it answers
 *               otherwise is never `false` itself
 * @param after  runs once the dialog closed after the action worked, with what the action answered
 */
export function useDialogForm<R>(
    open: Ref<boolean>,
    reset: () => void | Promise<void>,
    action: () => Promise<R | false>,
    after?: (result: R) => Promise<unknown> | unknown,
) {
    const attempt = useAsyncAction(async () => {
        const result = await action()
        if (result === false) return
        open.value = false
        await after?.(result)
    })
    watch(open, isOpen => {
        if (!isOpen) return
        attempt.clearError()
        void reset()
    }, {immediate: true})
    return attempt
}
