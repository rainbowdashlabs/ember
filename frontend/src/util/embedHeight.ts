/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {RENTAL_EMBED_HEIGHT_MESSAGE} from '@/views/stationview/inventory/lendingrentalview/rentalSettingsDraft'

/** The message a framed page sends the site around it, in the shape the settings page's snippet listens for. */
export interface EmbedHeightMessage {
    type: typeof RENTAL_EMBED_HEIGHT_MESSAGE
    height: number
}

/** Where the height is measured and where it goes: the framed document and the window that frames it. */
export interface EmbedFrame {
    measure(): number
    parent: Pick<Window, 'postMessage'> | null
    observe(onResize: () => void): () => void
}

/**
 * The height message for a page this tall, rounded up to whole pixels so the frame never cuts off a line.
 *
 * @param height the page's height in pixels
 */
export function embedHeightMessage(height: number): EmbedHeightMessage {
    return {type: RENTAL_EMBED_HEIGHT_MESSAGE, height: Math.ceil(height)}
}

/**
 * Whether a message a frame sent is a height in the shape {@link embedHeightMessage} writes.
 *
 * @param data what arrived
 */
export function isEmbedHeightMessage(data: unknown): data is EmbedHeightMessage {
    if (typeof data !== 'object' || data === null) return false
    const {type, height} = data as Record<string, unknown>
    return type === RENTAL_EMBED_HEIGHT_MESSAGE && typeof height === 'number' && Number.isFinite(height) && height > 0
}

/**
 * Sends the site around the frame the page's height, now and whenever it changes, so the frame grows with it.
 *
 * <p>The message goes to any origin: the site that frames the page is not known to it, since the page leaves no
 * referrer, and a height holds nothing worth keeping from anybody. Which site may frame the page at all is decided by
 * its frame ancestors. A page that is not framed sends nothing.
 *
 * @param frame the document to measure and the window to tell
 * @return a stop that ends the watching
 */
export function reportEmbedHeight(frame: EmbedFrame): () => void {
    const parent = frame.parent
    if (!parent) return () => undefined
    let last = -1
    const send = () => {
        const message = embedHeightMessage(frame.measure())
        if (message.height === last) return
        last = message.height
        parent.postMessage(message, '*')
    }
    send()
    return frame.observe(send)
}

/**
 * The browser's own frame: the document's height, the framing window unless the page stands alone, and a resize
 * observer on the document.
 */
export function browserEmbedFrame(): EmbedFrame {
    const framed = window.parent !== window
    return {
        measure: () => document.documentElement.scrollHeight,
        parent: framed ? window.parent : null,
        observe: onResize => {
            const observer = new ResizeObserver(onResize)
            observer.observe(document.documentElement)
            return () => observer.disconnect()
        },
    }
}
