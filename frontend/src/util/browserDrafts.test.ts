/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {createDraftStore, DRAFT_QUIET_MS, quietWriter} from './browserDrafts'

const store = () => createDraftStore<{text: string}>({storageKey: 'creation_wizard_drafts', lifetimeMs: 1000, maxDrafts: 2})

describe('createDraftStore', () => {
    beforeEach(() => {
        localStorage.clear()
        localStorage.setItem('storage_consent', 'accepted')
        vi.useFakeTimers()
        vi.setSystemTime(10_000)
    })

    afterEach(() => vi.useRealTimers())

    it('drops a draft once its lifetime is over', () => {
        store().save('a', {text: 'eins'})
        vi.setSystemTime(10_999)
        expect(store().read('a')?.text).toBe('eins')

        vi.setSystemTime(11_000)

        expect(store().read('a')).toBeNull()
    })

    it('keeps only the newest drafts', () => {
        store().save('a', {text: 'eins'})
        vi.setSystemTime(10_001)
        store().save('b', {text: 'zwei'})
        vi.setSystemTime(10_002)
        store().save('c', {text: 'drei'})

        expect(store().read('a')).toBeNull()
        expect(store().read('b')?.text).toBe('zwei')
        expect(store().read('c')?.savedAt).toBe(10_002)
    })

    it('reads a broken value as no draft and forgets only what is there', () => {
        localStorage.setItem('creation_wizard_drafts', '{kaputt')

        expect(store().read('a')).toBeNull()
        store().clear('a')
        expect(localStorage.getItem('creation_wizard_drafts')).toBe('{kaputt')
    })

    it('keeps nothing where storage for features was not allowed', () => {
        localStorage.setItem('storage_scopes', '')

        store().save('a', {text: 'eins'})

        expect(store().read('a')).toBeNull()
    })
})

describe('quietWriter', () => {
    beforeEach(() => vi.useFakeTimers())
    afterEach(() => vi.useRealTimers())

    it('writes once the changes pause, and only once', () => {
        const write = vi.fn()
        const writer = quietWriter(write)

        writer.schedule()
        vi.advanceTimersByTime(DRAFT_QUIET_MS - 1)
        writer.schedule()
        vi.advanceTimersByTime(DRAFT_QUIET_MS - 1)
        expect(write).not.toHaveBeenCalled()

        vi.advanceTimersByTime(1)
        expect(write).toHaveBeenCalledTimes(1)
    })

    it('drops a waiting write when cancelled and runs it at once when flushed', () => {
        const write = vi.fn()
        const writer = quietWriter(write)

        writer.schedule()
        writer.cancel()
        vi.advanceTimersByTime(DRAFT_QUIET_MS)
        writer.flush()
        expect(write).not.toHaveBeenCalled()

        writer.schedule()
        writer.flush()
        expect(write).toHaveBeenCalledTimes(1)
        vi.advanceTimersByTime(DRAFT_QUIET_MS)
        expect(write).toHaveBeenCalledTimes(1)
    })
})
