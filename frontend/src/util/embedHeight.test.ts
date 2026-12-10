/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {RENTAL_EMBED_HEIGHT_MESSAGE} from '@/views/stationview/inventory/lendingrentalview/rentalSettingsDraft'
import {embedHeightMessage, isEmbedHeightMessage, reportEmbedHeight, type EmbedFrame} from './embedHeight'

function frame(heights: number[], parent: Pick<Window, 'postMessage'> | null) {
    let resize: () => void = () => undefined
    const stop = vi.fn()
    const embed: EmbedFrame = {
        measure: () => heights.shift() ?? 0,
        parent,
        observe: onResize => {
            resize = onResize
            return stop
        },
    }
    return {embed, resize: () => resize(), stop}
}

/** A framed page tells the site around it how tall it is, in the shape the settings page's snippet reads. */
describe('embedHeight', () => {
    it('sends the height rounded up under the message type the snippet listens for', () => {
        expect(embedHeightMessage(412.2)).toEqual({type: RENTAL_EMBED_HEIGHT_MESSAGE, height: 413})
    })

    it('sends the height at once and again whenever it changes, and only then', () => {
        const postMessage = vi.fn()
        const {embed, resize, stop} = frame([400, 400, 640], {postMessage})

        const end = reportEmbedHeight(embed)
        resize()
        resize()

        expect(postMessage.mock.calls).toEqual([
            [{type: RENTAL_EMBED_HEIGHT_MESSAGE, height: 400}, '*'],
            [{type: RENTAL_EMBED_HEIGHT_MESSAGE, height: 640}, '*'],
        ])
        end()
        expect(stop).toHaveBeenCalled()
    })

    it('sends nothing from a page that is not framed', () => {
        const observe = vi.fn()
        expect(() => reportEmbedHeight({measure: () => 300, parent: null, observe})()).not.toThrow()
        expect(observe).not.toHaveBeenCalled()
    })

    it('reads only a positive height under the message type as a height', () => {
        expect(isEmbedHeightMessage({type: RENTAL_EMBED_HEIGHT_MESSAGE, height: 400})).toBe(true)
        for (const other of [null, 'ember-rental-height', {type: 'other', height: 400}, {type: RENTAL_EMBED_HEIGHT_MESSAGE, height: '400'},
            {type: RENTAL_EMBED_HEIGHT_MESSAGE, height: -1}, {type: RENTAL_EMBED_HEIGHT_MESSAGE, height: Infinity}]) {
            expect(isEmbedHeightMessage(other), JSON.stringify(other)).toBe(false)
        }
    })
})
