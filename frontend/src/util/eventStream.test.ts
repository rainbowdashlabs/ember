/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {openEventStream, parseEventStream} from './eventStream'

function streamOf(chunks: string[]): ReadableStream<Uint8Array> {
    const encoder = new TextEncoder()
    return new ReadableStream({
        start(controller) {
            chunks.forEach(chunk => controller.enqueue(encoder.encode(chunk)))
            controller.close()
        },
    })
}

afterEach(() => {
    vi.unstubAllGlobals()
})

/** A server-sent event stream is read event by event, whatever the pieces it arrives in. */
describe('eventStream', () => {
    it('splits events and keeps an unfinished one for later', () => {
        const parsed = parseEventStream('event: state\ndata: {"a":1}\n\nevent: ping\r\ndata: ok\r\n\r\nevent: sta')

        expect(parsed.events).toEqual([{name: 'state', data: '{"a":1}'}, {name: 'ping', data: 'ok'}])
        expect(parsed.rest).toBe('event: sta')
    })

    it('joins data lines and names an event without a name a message', () => {
        expect(parseEventStream('data: a\ndata: b\n\n: comment\n\n').events).toEqual([{name: 'message', data: 'a\nb'}])
    })

    it('hands over events that arrive in pieces, sends the headers and reports the end', async () => {
        const fetchMock = vi.fn().mockResolvedValue({ok: true, status: 200, body: streamOf(['event: state\nda', 'ta: 1\n\n'])})
        vi.stubGlobal('fetch', fetchMock)
        const events: string[] = []
        const onClose = vi.fn()

        openEventStream('/stream', {'X-Station-Id': 'abc'}, {onEvent: (name, data) => events.push(`${name}:${data}`), onClose})
        await vi.waitFor(() => expect(onClose).toHaveBeenCalledWith(null))

        expect(events).toEqual(['state:1'])
        expect(fetchMock.mock.calls[0]?.[1]?.headers).toEqual({Accept: 'text/event-stream', 'X-Station-Id': 'abc'})
    })

    it('reports a refused request with its status', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ok: false, status: 404, body: null}))
        const onClose = vi.fn()

        openEventStream('/stream', {}, {onEvent: vi.fn(), onClose})

        await vi.waitFor(() => expect(onClose).toHaveBeenCalledWith(404))
    })
})
