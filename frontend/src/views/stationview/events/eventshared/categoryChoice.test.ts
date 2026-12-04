/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {EventCategory} from '@/api/generated/schema'
import {categoryChoice, fittingCategory} from './categoryChoice'

const category = (id: number, name: string): EventCategory =>
    ({id, stationId: 'test-station', name, position: id, maxShownEvents: null, isPublic: false, color: null})

const CATEGORIES = [category(1, 'Übungen'), category(2, 'Jugend'), category(3, 'Wettbewerbe')]

/** What a form offers to file an appointment under, and what it does with a category that does not fit. */
describe('categoryChoice', () => {
    it('offers whoever edits every appointment every category, and none as well', () => {
        const choice = categoryChoice(CATEGORIES, true, [2])

        expect(choice.categories.map(c => c.id)).toEqual([1, 2, 3])
        expect(choice.required).toBe(false)
        expect(fittingCategory('', choice)).toBe('')
        expect(fittingCategory('3', choice)).toBe('3')
    })

    it('offers a manager of categories only theirs and requires one', () => {
        const choice = categoryChoice(CATEGORIES, false, [3, 2])

        expect(choice.categories.map(c => c.id)).toEqual([2, 3])
        expect(choice.required).toBe(true)
        expect(fittingCategory('3', choice)).toBe('3')
    })

    it('replaces the empty choice and another category, as a template brings it, with one of the manager\'s', () => {
        const choice = categoryChoice(CATEGORIES, false, [3])

        expect(fittingCategory('', choice)).toBe('3')
        expect(fittingCategory('1', choice)).toBe('3')
    })

    it('keeps the value while there is nothing to choose from yet', () => {
        const choice = categoryChoice([], false, [3])

        expect(fittingCategory('1', choice)).toBe('1')
    })
})
