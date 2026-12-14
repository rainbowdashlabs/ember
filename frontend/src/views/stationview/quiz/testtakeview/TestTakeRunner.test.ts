/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import TestTakeRunner from './TestTakeRunner.vue'
import TestActivePhase from './TestActivePhase.vue'
import TestSubmitModal from './TestSubmitModal.vue'
import type {TakeSheet, TakeSource} from './takeSource'
import type {QuizQuestionRead} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const question = {
    id: 21, quizQuestionType: 'TRUE_FALSE', title: 'Wahr?', description: '', imageUrl: 'uploaded', points: 1, config: {},
} as unknown as QuizQuestionRead

function sheet(submittedAt: string | null): TakeSheet {
    return {
        detail: {
            attempt: {id: 9, startedAt: '2026-12-07T10:00:00Z', submittedAt, onPaper: false},
            questions: [{id: 1, attemptId: 9, questionId: 21, sectionId: null, position: 0}],
            answers: [],
            orders: [],
        } as unknown as TakeSheet['detail'],
        title: 'Wissenstest',
        timeLimit: null,
        questions: new Map([[21, question]]),
        practicalNote: null,
    }
}

function source(loaded: TakeSheet): TakeSource {
    return {
        load: vi.fn().mockResolvedValue(loaded),
        saveAnswer: vi.fn().mockResolvedValue(undefined),
        submit: vi.fn().mockResolvedValue(undefined),
        countBackground: vi.fn().mockResolvedValue(undefined),
        imageSrcOf: (id, size) => `/plain/${id}/${size}`,
    }
}

/** The runner writes a sheet from whatever source it is given and hands it in there. */
describe('TestTakeRunner', () => {
    it('shows the sheet with plain picture addresses and hands it in through the source', async () => {
        const given = source(sheet(null))
        const view = mount(TestTakeRunner, {
            props: {source: given},
            slots: {finished: '<p data-testid="done">done</p>'},
            global: {stubs: {TestActivePhase: true, TestSubmitModal: true}},
        })
        await flushPromises()

        expect(view.emitted('loaded')?.[0]?.[0]).toMatchObject({title: 'Wissenstest'})
        expect(view.findComponent(TestActivePhase).props('directImageSrc')).toBe('/plain/21/300')

        view.findComponent(TestSubmitModal).vm.$emit('confirm')
        await flushPromises()

        expect(given.submit).toHaveBeenCalledWith(9)
        expect(view.find('[data-testid="done"]').exists()).toBe(true)
    })

    it('counts a question as seen once it was opened, and an answered one as seen from the start', async () => {
        const loaded = sheet(null)
        const second = {...question, id: 22} as QuizQuestionRead
        const third = {...question, id: 23} as QuizQuestionRead
        loaded.questions = new Map([[21, question], [22, second], [23, third]])
        loaded.detail.questions = [21, 22, 23].map((questionId, position) =>
            ({id: position + 1, attemptId: 9, questionId, sectionId: null, position})) as TakeSheet['detail']['questions']
        loaded.detail.answers = [{questionId: 23, answer: '{"value":true}'}] as TakeSheet['detail']['answers']
        const view = mount(TestTakeRunner, {
            props: {source: source(loaded)},
            global: {stubs: {TestActivePhase: true, TestSubmitModal: true}},
        })
        await flushPromises()
        const phase = () => view.findComponent(TestActivePhase)

        expect(phase().props('unseenCount')).toBe(1)
        expect([...phase().props('answered')]).toEqual([23])

        phase().vm.$emit('navigate', 1)
        await flushPromises()

        expect(phase().props('unseenCount')).toBe(0)
    })

    it('hands in without writing again the answers the server already holds', async () => {
        const loaded = sheet(null)
        loaded.detail.answers = [{questionId: 21, answer: '{"value":true}'}] as TakeSheet['detail']['answers']
        const given = source(loaded)
        const view = mount(TestTakeRunner, {
            props: {source: given},
            global: {stubs: {TestActivePhase: true, TestSubmitModal: true}},
        })
        await flushPromises()

        view.findComponent(TestSubmitModal).vm.$emit('confirm')
        await flushPromises()

        expect(given.saveAnswer).not.toHaveBeenCalled()
        expect(given.submit).toHaveBeenCalledWith(9)
    })

    it('shows a sheet as handed in when its answers are refused as already in', async () => {
        const loaded = sheet(null)
        const given = source(loaded)
        given.saveAnswer = vi.fn().mockRejectedValue({response: {status: 409, data: {code: 'Q-001'}}})
        const view = mount(TestTakeRunner, {
            props: {source: given},
            slots: {finished: '<p data-testid="done">done</p>'},
            global: {stubs: {TestActivePhase: true, TestSubmitModal: true}},
        })
        await flushPromises()

        view.findComponent(TestSubmitModal).vm.$emit('confirm')
        await flushPromises()

        expect(given.submit).not.toHaveBeenCalled()
        expect(view.find('[data-testid="done"]').exists()).toBe(true)
    })

    it('goes through the questions kept for later once past the last one', async () => {
        const loaded = sheet(null)
        loaded.questions = new Map([21, 22, 23].map(id => [id, {...question, id} as QuizQuestionRead]))
        loaded.detail.questions = [21, 22, 23].map((questionId, position) =>
            ({id: position + 1, attemptId: 9, questionId, sectionId: null, position})) as TakeSheet['detail']['questions']
        const view = mount(TestTakeRunner, {
            props: {source: source(loaded)},
            global: {stubs: {TestActivePhase: true, TestSubmitModal: true}},
        })
        await flushPromises()
        const phase = () => view.findComponent(TestActivePhase)
        const go = async (event: string, ...args: unknown[]) => {
            phase().vm.$emit(event, ...args)
            await flushPromises()
        }

        await go('markAndNext')
        expect(phase().props('currentIndex')).toBe(1)
        expect([...phase().props('marked')]).toEqual([21])

        await go('navigate', 2)
        expect(phase().props('canGoNext')).toBe(true)
        await go('next')
        expect(phase().props('currentIndex')).toBe(0)
        expect(phase().props('currentMarked')).toBe(true)

        await go('unmark')
        expect([...phase().props('marked')]).toEqual([])
        await go('navigate', 2)
        expect(phase().props('canGoNext')).toBe(false)
    })

    it('shows the finished part for a sheet handed in before', async () => {
        const view = mount(TestTakeRunner, {
            props: {source: source(sheet('2026-12-07T10:30:00Z'))},
            slots: {finished: '<p data-testid="done">done</p>'},
            global: {stubs: {TestActivePhase: true, TestSubmitModal: true}},
        })
        await flushPromises()

        expect(view.find('[data-testid="done"]').exists()).toBe(true)
        expect(view.findComponent(TestActivePhase).exists()).toBe(false)
    })
})
