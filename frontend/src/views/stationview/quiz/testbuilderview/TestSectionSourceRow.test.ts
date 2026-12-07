/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import TestSectionSourceRow from './TestSectionSourceRow.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import type {QuizCatalog, QuizCategory} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const catalogs = [{id: 1, name: 'Grundlagen'}] as QuizCatalog[]
const categories = [{id: 4, name: 'Brandlehre'}, {id: 5, name: 'Taktik'}] as QuizCategory[]

function row(props: Record<string, unknown>) {
    return mount(TestSectionSourceRow, {
        props: {catalogId: 1, categoryIds: [], questionCount: 5, catalogs, categories, ...props},
    })
}

/** A source picks several categories and never asks for more questions than they hold. */
describe('TestSectionSourceRow', () => {
    it('hands on the picked categories as ids', () => {
        const view = row({})

        view.findComponent(MultiSelectDropdown).vm.$emit('update:modelValue', ['4', '5'])

        expect(view.emitted('update:categoryIds')?.at(-1)).toEqual([[4, 5]])
    })

    it('keeps a typed count within the questions available', () => {
        const view = row({available: 3})

        view.findComponent(NumberInput).vm.$emit('update:modelValue', 9)

        expect(view.emitted('update:questionCount')?.at(-1)).toEqual([3])
    })

    it('lowers the count when fewer questions are available', () => {
        const view = row({available: 2, questionCount: 5})

        expect(view.emitted('update:questionCount')?.at(-1)).toEqual([2])
    })

    it('leaves the count alone while nothing is known about the catalog', () => {
        const view = row({available: null})

        view.findComponent(NumberInput).vm.$emit('update:modelValue', 40)

        expect(view.emitted('update:questionCount')?.at(-1)).toEqual([40])
    })
})
