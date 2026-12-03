/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {useMatchPictures} from './useMatchPictures'

const api = vi.hoisted(() => ({
    uploadQuestionPicture: vi.fn(),
    listQuestionPictures: vi.fn(),
    deleteQuestionPicture: vi.fn(),
}))
vi.mock('@/api', () => ({quiz: api}))

function config() {
    return ref<Record<string, unknown>>({
        items: [
            {id: 'i1', pictureKey: null, termId: 't1'},
            {id: 'i2', pictureKey: 'old', termId: 't2'},
            {id: 'i3', pictureKey: null, termId: 't3'},
        ],
        terms: [{id: 't1', text: 'A'}, {id: 't2', text: 'B'}, {id: 't3', text: 'C'}],
        pointsPerCorrect: 1,
    })
}

function keysOf(settings: Record<string, unknown>) {
    return (settings.items as {id: string; pictureKey: string | null}[]).map(item => item.pictureKey)
}

function picked() {
    const pictures = useMatchPictures()
    for (const id of ['i1', 'i2', 'i3']) pictures.pick(id, new File(['x'], `${id}.png`, {type: 'image/png'}))
    return pictures
}

beforeEach(() => {
    vi.resetAllMocks()
    URL.createObjectURL = vi.fn(() => 'blob:preview')
    URL.revokeObjectURL = vi.fn()
})

describe('useMatchPictures', () => {
    it('keeps the keys already stored when a later upload fails, and uploads only the rest on retry', async () => {
        const settings = config()
        const pictures = picked()
        api.uploadQuestionPicture
            .mockResolvedValueOnce({key: 'k1'})
            .mockResolvedValueOnce({key: 'k2'})
            .mockRejectedValueOnce(new Error('too large'))

        await expect(pictures.uploadPending(7, settings)).rejects.toThrow('too large')
        expect(keysOf(settings.value)).toEqual(['k1', 'k2', null])
        expect(pictures.previewOf('i1')).toBeNull()
        expect(pictures.previewOf('i3')).toBe('blob:preview')

        api.uploadQuestionPicture.mockResolvedValueOnce({key: 'k3'})
        expect(await pictures.uploadPending(7, settings)).toBe(true)
        expect(api.uploadQuestionPicture).toHaveBeenCalledTimes(4)
        expect(keysOf(settings.value)).toEqual(['k1', 'k2', 'k3'])
        expect(await pictures.uploadPending(7, settings)).toBe(false)
    })

    it('skips files of pictures the settings no longer hold', async () => {
        const settings = ref<Record<string, unknown>>({items: [], terms: [], pointsPerCorrect: 1})
        expect(await picked().uploadPending(7, settings)).toBe(false)
        expect(api.uploadQuestionPicture).not.toHaveBeenCalled()
    })

    it('deletes every stored picture of the question the saved settings do not show', async () => {
        const settings = config()
        settings.value = {...settings.value, items: [{id: 'i1', pictureKey: 'k1', termId: 't1'}]}
        api.listQuestionPictures.mockResolvedValue([{key: 'k1'}, {key: 'orphan'}, {key: 'old'}])
        api.deleteQuestionPicture.mockRejectedValueOnce(new Error('gone')).mockResolvedValue(undefined)

        await useMatchPictures().deleteUnused(7, settings.value)
        expect(api.listQuestionPictures).toHaveBeenCalledWith(7)
        expect(api.deleteQuestionPicture.mock.calls.map(call => call[0])).toEqual(['orphan', 'old'])
    })

    it('deletes nothing when the pictures cannot be listed', async () => {
        api.listQuestionPictures.mockRejectedValue(new Error('offline'))
        await useMatchPictures().deleteUnused(7, config().value)
        expect(api.deleteQuestionPicture).not.toHaveBeenCalled()
    })
})
