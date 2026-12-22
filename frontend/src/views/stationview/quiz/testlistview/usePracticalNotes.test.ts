/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {usePracticalNotes} from './usePracticalNotes'

const api = vi.hoisted(() => ({getPracticalNote: vi.fn()}))
vi.mock('@/api', () => ({quiz: api}))

/** The list asks about each handed-in test once and keeps open, done or nothing per test. */
describe('usePracticalNotes', () => {
    beforeEach(() => vi.resetAllMocks())

    it('asks about each test once, however often the list loads', async () => {
        api.getPracticalNote.mockImplementation(async (testId: number) => {
            if (testId === 1) return {run: 'A', date: '2026-04-11', stops: [], complete: true}
            if (testId === 2) return {run: 'B', date: '2026-04-11', stops: [], complete: false}
            return null
        })
        const notes = usePracticalNotes()
        await notes.load([1, 2, 3])
        await notes.load([1, 2, 3])

        expect(api.getPracticalNote).toHaveBeenCalledTimes(3)
        expect(notes.stateOf(1)).toBe('complete')
        expect(notes.stateOf(2)).toBe('open')
        expect(notes.stateOf(3)).toBeNull()
    })

    it('asks again about a test whose note could not be read', async () => {
        api.getPracticalNote.mockRejectedValueOnce(new Error('offline')).mockResolvedValue(null)
        const notes = usePracticalNotes()
        await notes.load([5])
        await notes.load([5])

        expect(api.getPracticalNote).toHaveBeenCalledTimes(2)
    })

    it('asks anew for a member in the reader\'s care and drops what was known for the reader', async () => {
        api.getPracticalNote.mockImplementation(async (_testId: number, memberId: number | null) =>
            memberId === 50 ? {run: 'A', date: '2026-04-11', stops: [], complete: false} : {run: 'A', date: '2026-04-11', stops: [], complete: true})
        const notes = usePracticalNotes()
        await notes.load([1])
        expect(notes.stateOf(1)).toBe('complete')

        await notes.load([1], 50)

        expect(api.getPracticalNote).toHaveBeenLastCalledWith(1, 50)
        expect(notes.stateOf(1)).toBe('open')

        await notes.load([], null)

        expect(notes.stateOf(1)).toBeNull()
    })
})
