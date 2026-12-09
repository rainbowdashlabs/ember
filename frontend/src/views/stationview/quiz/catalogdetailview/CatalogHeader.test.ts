/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import CatalogHeader from './CatalogHeader.vue'
import type {QuizCatalogDetail} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const catalog = {
    id: 3,
    stationId: 'wache',
    name: 'Brandlehre',
    description: 'Grundlagen',
    trainingEnabled: true,
    metadata: {language: 'de', source: 'Handbuch', author: 'Kreis', license: 'CC BY 4.0'},
    aiDifficulty: {min: null, max: null},
    questionCount: 0,
    questionTypeCounts: {},
    categoryQuestionCounts: {},
    categories: [],
    createdAt: '',
    updatedAt: '',
} as unknown as QuizCatalogDetail

/** The header saves the difficulty range and hands back the provenance it read, so a save never wipes it. */
describe('CatalogHeader', () => {
    it('saves the chosen difficulty range together with the metadata it was given', async () => {
        const header = mount(CatalogHeader, {props: {catalog, isFederated: false}})

        await header.get('[data-testid="ai-difficulty-from"]').setValue('4')
        expect((header.get('[data-testid="ai-difficulty-to"]').element as HTMLSelectElement).value).toBe('4')
        await header.get('[data-testid="ai-difficulty-to"]').setValue('6')
        await header.findAll('button').at(-1)!.trigger('click')
        await flushPromises()

        expect(header.emitted('save')).toEqual([[{
            name: 'Brandlehre',
            description: 'Grundlagen',
            trainingEnabled: true,
            metadata: catalog.metadata,
            aiDifficulty: {min: 4, max: 6},
        }]])
    })
})
