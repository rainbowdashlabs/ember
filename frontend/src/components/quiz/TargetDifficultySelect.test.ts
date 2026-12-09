/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {computed, defineComponent, h} from 'vue'
import {mount} from '@vue/test-utils'
import TargetDifficultySelect from './TargetDifficultySelect.vue'
import {provideQuizCatalog} from './quizCatalogScope'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

function inCatalog(range: {min: number | null; max: number | null}, onChoose: (level: number | null) => void) {
    return mount(defineComponent({
        setup() {
            provideQuizCatalog(computed(() => 1), computed(() => range))
            return () => h(TargetDifficultySelect, {modelValue: null, 'onUpdate:modelValue': onChoose})
        },
    }))
}

/** The target level is optional and offers the catalog's levels, or the whole scale without a range. */
describe('TargetDifficultySelect', () => {
    it('offers keeping the own level and the levels of the catalog range', async () => {
        const chosen: (number | null)[] = []
        const view = inCatalog({min: 3, max: 5}, level => chosen.push(level))

        expect(view.findAll('option').map(option => option.element.value)).toEqual(['', '3', '4', '5'])
        await view.get('select').setValue('4')
        expect(chosen).toEqual([4])
    })

    it('offers the whole scale for a catalog without a range', () => {
        expect(inCatalog({min: null, max: null}, () => {}).findAll('option')).toHaveLength(11)
    })
})
