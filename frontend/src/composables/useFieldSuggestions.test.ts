/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {useFieldSuggestions} from './useFieldSuggestions'

const getMemberFields = vi.fn()
const listOpenOf = vi.fn()

vi.mock('@/api', () => ({
    profileFields: {getMemberFields: (id: number) => getMemberFields(id)},
    fieldSuggestions: {listOpenOf: (id: number) => listOpenOf(id)},
}))

const fields = [
    {id: 1, origin: 'STATION', suggestable: true},
    {id: 2, origin: 'STATION', suggestable: false},
    {id: 1, origin: 'CLUSTER', suggestable: true},
]

describe('useFieldSuggestions', () => {
    beforeEach(() => {
        getMemberFields.mockReset()
        listOpenOf.mockReset()
    })

    it('offers the station questions that take suggestions and finds the waiting ones', async () => {
        getMemberFields.mockResolvedValue(fields)
        listOpenOf.mockResolvedValue([{id: 9, fieldId: 1}])
        const suggestions = useFieldSuggestions()

        await suggestions.load(40)

        expect(suggestions.takesSuggestion(1, 'STATION')).toBe(true)
        expect(suggestions.takesSuggestion(2, 'STATION')).toBe(false)
        expect(suggestions.takesSuggestion(1, 'CLUSTER')).toBe(false)
        expect(suggestions.openFor(1, undefined)?.id).toBe(9)
        expect(suggestions.openFor(1, 'CLUSTER')).toBeUndefined()
    })

    it('offers nothing where the waiting suggestions could not be read', async () => {
        getMemberFields.mockResolvedValue(fields)
        listOpenOf.mockRejectedValue(new Error('offline'))
        const suggestions = useFieldSuggestions()

        await expect(suggestions.load(40)).rejects.toThrow()

        expect(suggestions.takesSuggestion(1, 'STATION')).toBe(false)
    })

    it('keeps the member last asked for when an earlier answer arrives late', async () => {
        let first: (value: unknown) => void = () => undefined
        getMemberFields.mockReturnValueOnce(new Promise(resolve => {
            first = resolve
        }))
        getMemberFields.mockResolvedValueOnce([{id: 5, origin: 'STATION', suggestable: true}])
        listOpenOf.mockResolvedValue([])
        const suggestions = useFieldSuggestions()

        const earlier = suggestions.load(40)
        await suggestions.load(41)
        first(fields)
        await earlier

        expect(suggestions.takesSuggestion(5, 'STATION')).toBe(true)
        expect(suggestions.takesSuggestion(1, 'STATION')).toBe(false)
    })

    it('reads the same member again', async () => {
        getMemberFields.mockResolvedValue(fields)
        listOpenOf.mockResolvedValueOnce([]).mockResolvedValueOnce([{id: 9, fieldId: 1}])
        const suggestions = useFieldSuggestions()

        await suggestions.load(40)
        await suggestions.reload()

        expect(getMemberFields).toHaveBeenLastCalledWith(40)
        expect(suggestions.openFor(1, 'STATION')?.id).toBe(9)
    })
})
