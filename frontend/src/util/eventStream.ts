/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/** What an open event stream reports to whoever opened it. */
export interface EventStreamHandlers {
    /** One event the server sent, with its name and its data as text. */
    onEvent: (name: string, data: string) => void
    /** The stream ended, with the status of a refused request or null where it was cut off or ran out. */
    onClose: (status: number | null) => void
}

/**
 * Splits the text of a server-sent event stream into its events. A trailing piece without its closing blank line
 * is handed back, to be read again once the rest has arrived.
 *
 * @param text what arrived so far, line breaks of any kind
 * @returns the complete events and what is left over
 */
export function parseEventStream(text: string): {events: {name: string; data: string}[]; rest: string} {
    const normalised = text.replace(/\r\n?/g, '\n')
    const blocks = normalised.split('\n\n')
    const rest = blocks.pop() ?? ''
    const events = blocks.flatMap(block => {
        let name = 'message'
        const data: string[] = []
        for (const line of block.split('\n')) {
            if (line.startsWith('event:')) name = line.slice(6).trim()
            else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''))
        }
        return data.length > 0 ? [{name, data: data.join('\n')}] : []
    })
    return {events, rest}
}

/**
 * Opens a server-sent event stream with headers of its own, which the browser's `EventSource` cannot send. The
 * session cookie goes along as on every request.
 *
 * @param url      the stream's address
 * @param headers  what the request carries besides the cookie, such as the station it acts for
 * @param handlers what hears the events and the end of the stream
 * @returns what closes the stream; closing it reports no end
 */
export function openEventStream(url: string, headers: Record<string, string>, handlers: EventStreamHandlers): () => void {
    const controller = new AbortController()
    void read(url, headers, handlers, controller.signal)
    return () => controller.abort()
}

async function read(url: string, headers: Record<string, string>, handlers: EventStreamHandlers, signal: AbortSignal) {
    try {
        const response = await fetch(url, {headers: {Accept: 'text/event-stream', ...headers}, credentials: 'include', signal})
        if (!response.ok || !response.body) {
            handlers.onClose(response.status)
            return
        }
        const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
        let buffer = ''
        for (;;) {
            const {value, done} = await reader.read()
            if (done) break
            const parsed = parseEventStream(buffer + value)
            buffer = parsed.rest
            parsed.events.forEach(event => handlers.onEvent(event.name, event.data))
        }
        handlers.onClose(null)
    } catch {
        if (!signal.aborted) handlers.onClose(null)
    }
}
