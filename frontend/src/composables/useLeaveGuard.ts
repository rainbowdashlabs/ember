/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {onBeforeUnmount, onMounted, ref, type Ref} from 'vue'
import {onBeforeRouteLeave, type RouteLocationRaw} from 'vue-router'

/**
 * Asks before a page with unsaved changes is left, inside the application and when the tab is closed.
 *
 * <p>Taken in the setup of a component below the page. Inside the application the page shows its own question while
 * {@link askingToLeave} is set; closing the tab is asked about by the browser.
 *
 * @param dirty whether there is anything unsaved
 */
export function useLeaveGuard(dirty: Readonly<Ref<boolean>>) {
    const leaving = ref(false)
    const askingToLeave = ref(false)
    let pending: RouteLocationRaw | null = null

    onBeforeRouteLeave(to => {
        if (!dirty.value || leaving.value) return true
        pending = to
        askingToLeave.value = true
        return false
    })

    /** Where the reader wanted to go before being asked, once they agreed to leave the changes behind. */
    function leaveAnyway(): RouteLocationRaw | null {
        leaving.value = true
        askingToLeave.value = false
        return pending
    }

    /** Lets the next navigation through without asking, which is what a finished save needs. */
    function allowLeaving() {
        leaving.value = true
    }

    function onBeforeUnload(event: BeforeUnloadEvent) {
        if (dirty.value) event.preventDefault()
    }

    onMounted(() => window.addEventListener('beforeunload', onBeforeUnload))
    onBeforeUnmount(() => window.removeEventListener('beforeunload', onBeforeUnload))

    return {askingToLeave, leaveAnyway, allowLeaving}
}
