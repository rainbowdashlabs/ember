/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import RegenerateBatchDialog from './RegenerateBatchDialog.vue'
import {AiVendor, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import GenerationShapeFields from '@/components/quiz/GenerationShapeFields.vue'

const api = vi.hoisted(() => ({startRegeneration: vi.fn(), pollRegeneration: vi.fn()}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({ai: api}))
vi.mock('@/util/aiCredentials', () => credentials)
vi.mock('@/api/storage', () => ({getItem: () => null, setItem: () => {}}))

const questions = [{id: 7}, {id: 8}] as unknown as QuizQuestion[]

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
})

/** The selected questions are written again in one job, polled until done, and handed on for review. */
describe('RegenerateBatchDialog', () => {
    it('starts one job for the selection with the note and hands on every result', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.startRegeneration.mockResolvedValue('job-1')
        const first = {questionId: 7, proposal: null, failure: 'offline'}
        const second = {questionId: 8, proposal: null, failure: 'offline'}
        api.pollRegeneration
            .mockResolvedValueOnce({results: [first], done: false})
            .mockResolvedValueOnce({results: [second], done: true})
        view = mount(RegenerateBatchDialog, {attachTo: document.body, props: {show: false, questions, pollMillis: 0}})
        await view.setProps({show: true})
        await flushPromises()

        document.body.querySelector<HTMLTextAreaElement>('textarea')!.value = 'kürzer'
        document.body.querySelector<HTMLTextAreaElement>('textarea')!.dispatchEvent(new Event('input'))
        document.body.querySelector<HTMLElement>('[data-testid="regenerate-batch-start"]')!.click()
        await vi.waitFor(() => expect(view!.emitted('finished')).toBeDefined())

        expect(api.startRegeneration).toHaveBeenCalledWith({questionIds: [7, 8], provider: AiVendor.CLAUDE, model: null, note: 'kürzer', notes: null, shapes: null, difficulty: null})
        expect(view.emitted('finished')?.[0]).toEqual([[first, second], new Map()])
    })

    it('hands on a run finished after the dialog was closed, and what came before polls kept failing', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.startRegeneration.mockResolvedValue('job-2')
        const first = {questionId: 7, proposal: null, failure: 'offline'}
        api.pollRegeneration.mockReset()
        api.pollRegeneration
            .mockResolvedValueOnce({results: [first], done: false})
            .mockRejectedValue(new Error('network'))
        view = mount(RegenerateBatchDialog, {attachTo: document.body, props: {show: false, questions, pollMillis: 0}})
        await view.setProps({show: true})
        await flushPromises()

        document.body.querySelector<HTMLElement>('[data-testid="regenerate-batch-start"]')!.click()
        await view.setProps({show: false})
        await vi.waitFor(() => expect(view!.emitted('finished')).toBeDefined())

        expect(view.emitted('finished')?.[0]).toEqual([[first, expect.objectContaining({questionId: 8, proposal: null})], new Map()])
        expect(api.pollRegeneration).toHaveBeenCalledTimes(4)
    })

    it('shows that no key is set instead of starting', async () => {
        api.startRegeneration.mockClear()
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.OPENAI, model: '', available: false})
        view = mount(RegenerateBatchDialog, {attachTo: document.body, props: {show: false, questions, pollMillis: 0}})
        await view.setProps({show: true})
        await flushPromises()

        document.body.querySelector<HTMLElement>('[data-testid="regenerate-batch-start"]')!.click()
        await flushPromises()

        expect(api.startRegeneration).not.toHaveBeenCalled()
        expect(document.body.textContent).toContain('quiz.ai.noKeyConfigured')
    })

    it('offers the parts per selected type and writes a type with the parts chosen for it', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.startRegeneration.mockReset().mockResolvedValue('job-2')
        api.pollRegeneration.mockReset().mockResolvedValue({results: [{questionId: 7, proposal: null, failure: 'offline'}], done: true})
        const mixed = [
            {id: 7, quizQuestionType: QuizQuestionType.ORDERING},
            {id: 8, quizQuestionType: QuizQuestionType.ORDERING},
            {id: 9, quizQuestionType: QuizQuestionType.TRUE_FALSE},
        ] as unknown as QuizQuestion[]
        view = mount(RegenerateBatchDialog, {attachTo: document.body, props: {show: false, questions: mixed, pollMillis: 0}})
        await view.setProps({show: true})
        await flushPromises()

        expect(view.findAllComponents(ToggleSetting)).toHaveLength(1)
        view.findComponent(ToggleSetting).vm.$emit('update:modelValue', false)
        await flushPromises()
        view.findComponent(GenerationShapeFields).vm.$emit('update:modelValue', {steps: {min: 6, max: 6}})
        await flushPromises()
        document.body.querySelector<HTMLElement>('[data-testid="regenerate-batch-start"]')!.click()
        await vi.waitFor(() => expect(view!.emitted('finished')).toBeDefined())

        expect(api.startRegeneration).toHaveBeenCalledWith(expect.objectContaining({shapes: {ORDERING: {steps: {min: 6, max: 6}}}}))
    })
})
