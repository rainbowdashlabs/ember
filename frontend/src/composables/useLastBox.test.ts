/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {ref} from 'vue'
import {useLastBox} from './useLastBox'

const getContainerPath = vi.hoisted(() => vi.fn())

vi.mock('@/api', () => ({
    inventoryContainers: {getContainerPath: (id: number) => getContainerPath(id)},
}))

/** What a take-back answers about the box a piece remembers. */
describe('useLastBox answer', () => {
    beforeEach(() => {
        getContainerPath.mockReset().mockResolvedValue({display: 'Lager / Fach 4', ids: [], segments: []})
    })

    it('answers nothing for a piece that remembers no box', () => {
        const box = useLastBox(() => null)

        expect(box.answer.value).toBeNull()
        expect(getContainerPath).not.toHaveBeenCalled()
    })

    it('answers yes at once, before the path has loaded, so a skipped question takes the default', () => {
        const box = useLastBox(() => 30)

        expect(box.answer.value).toBe(true)
    })

    it('answers no once the offered box is unticked', async () => {
        const box = useLastBox(() => 30)
        await flushPromises()

        box.backToLastBox.value = false

        expect(box.path.value).toBe('Lager / Fach 4')
        expect(box.answer.value).toBe(false)
    })

    it('answers nothing where the path cannot be read, and starts afresh for another piece', async () => {
        getContainerPath.mockRejectedValueOnce(new Error('gone'))
        const remembered = ref<number | null>(30)
        const box = useLastBox(() => remembered.value)
        await flushPromises()

        expect(box.answer.value).toBeNull()

        remembered.value = 31
        await flushPromises()
        expect(box.answer.value).toBe(true)
        expect(box.path.value).toBe('Lager / Fach 4')
    })
})
