/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import TrainingCatalogSelect from './TrainingCatalogSelect.vue'
import type {QuizCatalog} from '@/api/generated/schema'
import type {TrainingFilter} from '@/api/quiz'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const catalogs = [{id: 1, name: 'A', description: ''}, {id: 2, name: 'B', description: ''}] as unknown as QuizCatalog[]
const progress = [
    {catalogId: 1, unseen: 1, boxes: [0, 0, 0, 0, 0], due: 1, levels: [2, 4], categories: [{id: 7, name: 'Knoten', questions: 1}]},
    {catalogId: 2, unseen: 1, boxes: [0, 0, 0, 0, 0], due: 1, levels: [4, 7], categories: []},
]

/** A category chosen for a catalog that is no longer chosen leaves the filter with its chip. */
describe('TrainingCatalogSelect', () => {
    it('drops a chosen category once no chosen catalog offers it', async () => {
        const updates: TrainingFilter[] = []
        const select = mount(TrainingCatalogSelect, {
            props: {
                catalogs, progress, choosesMode: true, selectedCatalogIds: new Set([1, 2]),
                filter: {categoryIds: [7], minDifficulty: null, maxDifficulty: null, ratedOnly: false},
                'onUpdate:filter': (value: TrainingFilter) => updates.push(value),
            },
        })

        await select.setProps({selectedCatalogIds: new Set([2])})

        expect(updates.at(-1)?.categoryIds).toEqual([])
    })
    it('drops a range of levels once no chosen catalog holds a question in it', async () => {
        const updates: TrainingFilter[] = []
        const select = mount(TrainingCatalogSelect, {
            props: {
                catalogs, progress, choosesMode: true, selectedCatalogIds: new Set([1, 2]),
                filter: {categoryIds: [], minDifficulty: 7, maxDifficulty: 7, ratedOnly: true},
                'onUpdate:filter': (value: TrainingFilter) => updates.push(value),
            },
        })

        await select.setProps({selectedCatalogIds: new Set([1])})

        expect(updates.at(-1)).toEqual({categoryIds: [], minDifficulty: null, maxDifficulty: null, ratedOnly: false})
    })
})
