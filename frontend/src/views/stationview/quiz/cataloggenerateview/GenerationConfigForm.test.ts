/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {QuizQuestionType} from '@/api/generated/schema'
import SelectInput from '@/components/input/select/SelectInput.vue'
import GenerationShapeFields from '@/components/quiz/GenerationShapeFields.vue'
import {SHAPES_STORAGE_KEY} from '@/components/quiz/generationShape'
import GenerationConfigForm, {type GenEntry} from './GenerationConfigForm.vue'

const stored = vi.hoisted(() => new Map<string, string>())
vi.mock('@/api/storage', () => ({
    getItem: (key: string) => stored.get(key) ?? null,
    setItem: (key: string, value: string) => stored.set(key, value),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function form() {
    return mount(GenerationConfigForm, {
        props: {categories: [{id: 2, name: 'Knoten'}], generating: false, failure: null},
        global: {plugins: [i18n]},
    })
}

function start(view: ReturnType<typeof form>) {
    return view.get('[data-testid="generation-start"]')
}

describe('GenerationConfigForm', () => {
    beforeEach(() => {
        stored.clear()
        stored.set(SHAPES_STORAGE_KEY, JSON.stringify({ORDERING: {steps: {min: 4, max: 6}}}))
    })

    it('starts a changed type from the parts this browser chose for it last', async () => {
        const view = form()

        view.findComponent(SelectInput).vm.$emit('update:modelValue', QuizQuestionType.ORDERING)
        await view.vm.$nextTick()

        expect(view.findComponent(GenerationShapeFields).props('modelValue')).toEqual({steps: {min: 4, max: 6}})
    })

    it('holds the start back while the parts of an entry with a count do not fit', async () => {
        const view = form()
        view.findComponent(GenerationShapeFields).vm.$emit('update:modelValue', {right: {min: 3, max: 1}, wrong: {min: 2, max: 3}})
        await view.vm.$nextTick()

        expect(start(view).attributes('disabled')).toBeDefined()
    })

    it('sends the entries with their parts and keeps the parts for the next run', async () => {
        const view = form()
        view.findComponent(GenerationShapeFields).vm.$emit('update:modelValue', {right: {min: 2, max: 2}, wrong: {min: 2, max: 3}})
        await view.vm.$nextTick()

        await start(view).trigger('click')

        const [entries] = view.emitted('generate')?.[0] as [GenEntry[], string]
        expect(entries[0]).toMatchObject({quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, count: 5, categoryIds: [], shape: {right: {min: 2, max: 2}}})
        expect(JSON.parse(stored.get(SHAPES_STORAGE_KEY)!).MULTIPLE_CHOICE.right).toEqual({min: 2, max: 2})
    })
})
