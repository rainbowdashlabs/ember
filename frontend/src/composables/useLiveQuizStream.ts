/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onBeforeUnmount, onMounted, readonly, ref, shallowRef} from 'vue'
import {openEventStream} from '@/util/eventStream'

/** Where a live quiz stream is opened and what it carries. */
export interface LiveQuizStreamSource<S extends {version: number}> {
    /** The stream's address and the headers it needs. */
    stream: () => {url: string; headers: Record<string, string>}
    /** Asks for the state once, for when the stream does not get through. */
    poll: () => Promise<S>
}

/**
 * How long the stream may stay silent before it counts as lost. The server pings every 20 seconds, so 45 seconds
 * without anything means a proxy holds the events back or the line is gone.
 */
const SILENCE_MS = 45_000
/** How often to ask while the stream does not get through, and how long to wait before opening it again. */
const RETRY_MS = 3_000

function statusOf(e: unknown): number | null {
    return (e as {response?: {status?: number}} | null)?.response?.status ?? null
}

/**
 * Follows a live quiz for as long as the component is mounted: the newest state the server sent, and whether the
 * quiz has ended. A state older than the one held is dropped, since two changes may arrive in either order.
 *
 * <p>While the stream does not get through, the state is asked for every few seconds and the stream is opened
 * again; a stream that opens but stays silent counts as lost the same way. A quiz the server no longer knows,
 * answered with 404, counts as ended, the same as the `ended` event; a refusal of the reader, 401 or 403, stops it
 * for good, since asking again would only be refused again.
 */
export function useLiveQuizStream<S extends {version: number}>(source: LiveQuizStreamSource<S>) {
    const state = shallowRef<S | null>(null)
    const ended = ref(false)
    const refused = ref(false)
    const live = ref(false)
    let close: (() => void) | null = null
    let watchdog: ReturnType<typeof setTimeout> | null = null
    let retry: ReturnType<typeof setTimeout> | null = null
    let mounted = false

    function take(next: S) {
        if (!state.value || next.version >= state.value.version) state.value = next
    }

    function heard() {
        live.value = true
        if (watchdog) clearTimeout(watchdog)
        watchdog = setTimeout(lost, SILENCE_MS)
    }

    function stop() {
        close?.()
        close = null
        if (watchdog) clearTimeout(watchdog)
        if (retry) clearTimeout(retry)
        watchdog = null
        retry = null
    }

    function finish() {
        ended.value = true
        live.value = false
        stop()
    }

    /** Stops for good where the server refuses the reader, which asking again would not change. */
    function refuse() {
        refused.value = true
        live.value = false
        stop()
    }

    function closeOn(status: number | null): boolean {
        if (status === 404) finish()
        else if (status === 401 || status === 403) refuse()
        else return false
        return true
    }

    function lost() {
        live.value = false
        stop()
        if (mounted && !over()) retry = setTimeout(() => void again(), RETRY_MS)
    }

    function over(): boolean {
        return ended.value || refused.value
    }

    async function again() {
        await refresh()
        if (mounted && !over()) open()
    }

    /** Asks for the state once, which also notices a quiz that ended while the stream was away. */
    async function refresh() {
        try {
            take(await source.poll())
        } catch (e) {
            closeOn(statusOf(e))
        }
    }

    function open() {
        const {url, headers} = source.stream()
        close = openEventStream(url, headers, {
            onEvent: (name, data) => {
                heard()
                if (name === 'ended') finish()
                else if (name === 'state') take(JSON.parse(data) as S)
            },
            onClose: status => {
                if (!closeOn(status)) lost()
            },
        })
        watchdog = setTimeout(lost, SILENCE_MS)
    }

    onMounted(() => {
        mounted = true
        open()
    })

    onBeforeUnmount(() => {
        mounted = false
        stop()
    })

    return {state: computed(() => state.value), ended: readonly(ended), refused: readonly(refused), live: readonly(live), take, refresh}
}
