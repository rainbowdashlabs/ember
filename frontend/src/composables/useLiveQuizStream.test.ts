/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {defineComponent, h} from 'vue'
import type {EventStreamHandlers} from '@/util/eventStream'
import {useLiveQuizStream} from './useLiveQuizStream'

const opened = vi.hoisted(() => ({handlers: [] as EventStreamHandlers[], closes: 0}))

vi.mock('@/util/eventStream', () => ({
    openEventStream: (_url: string, _headers: Record<string, string>, handlers: EventStreamHandlers) => {
        opened.handlers.push(handlers)
        return () => { opened.closes++ }
    },
}))

interface State {version: number; phase: string}

function follow(poll: () => Promise<State>) {
    let exposed: ReturnType<typeof useLiveQuizStream<State>> | null = null
    const view = mount(defineComponent({
        setup() {
            exposed = useLiveQuizStream<State>({stream: () => ({url: '/s', headers: {}}), poll})
            return () => h('div')
        },
    }))
    return {view, stream: exposed!}
}

/** The newest state wins, an ended quiz is noticed, and a lost stream is asked for and opened again. */
describe('useLiveQuizStream', () => {
    beforeEach(() => {
        vi.useFakeTimers()
        opened.handlers = []
        opened.closes = 0
    })

    afterEach(() => {
        vi.useRealTimers()
    })

    it('keeps the newest state when an older one arrives late', () => {
        const {view, stream} = follow(vi.fn())

        opened.handlers[0]!.onEvent('state', JSON.stringify({version: 3, phase: 'QUESTION'}))
        opened.handlers[0]!.onEvent('state', JSON.stringify({version: 2, phase: 'LOBBY'}))

        expect(stream.state.value).toEqual({version: 3, phase: 'QUESTION'})
        expect(stream.live.value).toBe(true)
        view.unmount()
        expect(opened.closes).toBe(1)
    })

    it('notices the end from the event and from a refused stream', () => {
        const first = follow(vi.fn())
        opened.handlers[0]!.onEvent('ended', 'ok')
        expect(first.stream.ended.value).toBe(true)

        const second = follow(vi.fn())
        opened.handlers[1]!.onClose(404)
        expect(second.stream.ended.value).toBe(true)
        first.view.unmount()
        second.view.unmount()
    })

    it('asks for the state after losing the stream and opens it again', async () => {
        const poll = vi.fn().mockResolvedValue({version: 5, phase: 'REVEAL'})
        const {view, stream} = follow(poll)

        opened.handlers[0]!.onClose(null)
        expect(stream.live.value).toBe(false)
        await vi.advanceTimersByTimeAsync(3000)
        await flushPromises()

        expect(poll).toHaveBeenCalledTimes(1)
        expect(stream.state.value?.version).toBe(5)
        expect(opened.handlers).toHaveLength(2)
        view.unmount()
    })

    it('counts a quiz the server no longer knows as ended when asking', async () => {
        const poll = vi.fn().mockRejectedValue({response: {status: 404}})
        const {view, stream} = follow(poll)

        opened.handlers[0]!.onClose(null)
        await vi.advanceTimersByTimeAsync(3000)
        await flushPromises()

        expect(stream.ended.value).toBe(true)
        expect(opened.handlers).toHaveLength(1)
        view.unmount()
    })

    it('treats a stream that opens and stays silent as lost', async () => {
        const poll = vi.fn().mockResolvedValue({version: 1, phase: 'LOBBY'})
        const {view} = follow(poll)

        await vi.advanceTimersByTimeAsync(45_000 + 3000)
        await flushPromises()

        expect(poll).toHaveBeenCalledTimes(1)
        expect(opened.handlers).toHaveLength(2)
        view.unmount()
    })

    it('stops for good when the reader is refused', async () => {
        const poll = vi.fn()
        const {view, stream} = follow(poll)

        opened.handlers[0]!.onClose(403)
        await vi.advanceTimersByTimeAsync(10_000)

        expect(stream.refused.value).toBe(true)
        expect(poll).not.toHaveBeenCalled()
        expect(opened.handlers).toHaveLength(1)
        view.unmount()
    })
})
