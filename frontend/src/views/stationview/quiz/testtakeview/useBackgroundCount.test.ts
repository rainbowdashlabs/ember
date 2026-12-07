/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {defineComponent, h, ref} from 'vue'
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, describe, expect, it, vi} from 'vitest'
import {useBackgroundCount} from './useBackgroundCount'

function hide(state: 'hidden' | 'visible') {
    Object.defineProperty(document, 'visibilityState', {value: state, configurable: true})
    document.dispatchEvent(new Event('visibilitychange'))
}

function counting(running: boolean, send: (attemptId: number) => Promise<unknown>) {
    let pending = () => 0
    mount(defineComponent({
        setup() {
            pending = useBackgroundCount(ref(9), ref(running), send).pendingCount
            return () => h('div')
        },
    }))
    return () => pending()
}

/** Every switch to the background while the sheet is written counts, even one made without a connection. */
describe('useBackgroundCount', () => {
    afterEach(() => hide('visible'))

    it('sends one count per switch to the background while the attempt runs', async () => {
        const send = vi.fn().mockResolvedValue(undefined)
        counting(true, send)

        hide('hidden')
        hide('visible')
        hide('hidden')
        await flushPromises()

        expect(send).toHaveBeenCalledTimes(2)
        expect(send).toHaveBeenCalledWith(9)
    })

    it('counts nothing once the sheet is handed in', async () => {
        const send = vi.fn().mockResolvedValue(undefined)
        counting(false, send)

        hide('hidden')
        await flushPromises()

        expect(send).not.toHaveBeenCalled()
    })

    it('keeps a count that could not be sent and sends it when the page is back', async () => {
        const send = vi.fn().mockRejectedValueOnce(new Error('offline')).mockResolvedValue(undefined)
        const pending = counting(true, send)

        hide('hidden')
        await flushPromises()
        expect(pending()).toBe(1)

        hide('visible')
        await flushPromises()

        expect(pending()).toBe(0)
        expect(send).toHaveBeenCalledTimes(2)
    })

    it('drops a count the server refuses instead of sending it again', async () => {
        const send = vi.fn().mockRejectedValue({response: {status: 404}})
        const pending = counting(true, send)

        hide('hidden')
        await flushPromises()
        hide('visible')
        await flushPromises()

        expect(pending()).toBe(0)
        expect(send).toHaveBeenCalledTimes(1)
    })
})
