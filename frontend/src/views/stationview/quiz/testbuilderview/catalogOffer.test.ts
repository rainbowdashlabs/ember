/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {availableQuestions, offerOf, offeredCategoryIds} from './catalogOffer'
import type {QuizCategory} from '@/api/generated/schema'

const categories = [{id: 4, name: 'Brandlehre'}, {id: 5, name: 'Taktik'}, {id: 6, name: 'Leer'}] as QuizCategory[]
const offer = offerOf({categories, categoryQuestionCounts: {'4': 3, '5': 2}, questionCount: 7})

/** A source offers only categories with questions and draws at most what they hold. */
describe('catalogOffer', () => {
    it('leaves out categories without questions in the catalog', () => {
        expect(offer.categories.map(category => category.id)).toEqual([4, 5])
    })

    it('sums the picked categories and takes the whole catalog without any', () => {
        expect(availableQuestions(offer, [4, 5])).toBe(5)
        expect(availableQuestions(offer, [4])).toBe(3)
        expect(availableQuestions(offer, [])).toBe(7)
    })

    it('knows nothing while the catalog was not read', () => {
        expect(availableQuestions(undefined, [4])).toBeNull()
        expect(offeredCategoryIds(undefined, [4, 9])).toEqual([4, 9])
    })

    it('drops picked categories the catalog no longer offers', () => {
        expect(offeredCategoryIds(offer, [4, 6, 9])).toEqual([4])
    })
})
