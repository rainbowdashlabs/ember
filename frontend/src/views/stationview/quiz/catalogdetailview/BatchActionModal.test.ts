/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import BatchActionModal from './BatchActionModal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {AiVendor, QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({batchConvert: vi.fn()}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({ai: api, quiz: {}}))
vi.mock('@/util/aiCredentials', () => credentials)

function question(id: number, type: QuizQuestionType): QuizQuestion {
    return {
        id, catalogId: 2, categoryId: null, quizQuestionType: type, title: `Frage ${id}`, description: '', imageUrl: null,
        points: 1, autoPoints: true, position: id, source: QuizQuestionSource.HUMAN, config: {},
    } as unknown as QuizQuestion
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
})

/** Converting a selection asks the server once per question, so each request stays short. */
describe('BatchActionModal conversion', () => {
    it('converts the selected questions one by one and skips those of the target type', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.batchConvert.mockResolvedValue({generatedCount: 1, errors: []})
        view = mount(BatchActionModal, {
            attachTo: document.body,
            props: {
                show: true,
                action: 'convert',
                questions: [question(7, QuizQuestionType.FREE_ANSWER), question(8, QuizQuestionType.MULTIPLE_CHOICE)],
                categories: [],
                catalogId: 2,
            },
        })
        await flushPromises()

        view.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()

        expect(api.batchConvert).toHaveBeenCalledTimes(1)
        expect(api.batchConvert).toHaveBeenCalledWith(2, {
            questionIds: [7], targetType: QuizQuestionType.MULTIPLE_CHOICE, provider: AiVendor.CLAUDE, model: null,
        })
        expect(view.emitted('done')).toHaveLength(1)
    })

    it('carries on after a request fails and reports it with the others', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.batchConvert.mockReset()
        api.batchConvert
            .mockRejectedValueOnce(new Error('gateway'))
            .mockResolvedValueOnce({generatedCount: 1, errors: []})
        view = mount(BatchActionModal, {
            attachTo: document.body,
            props: {
                show: true,
                action: 'convert',
                questions: [question(7, QuizQuestionType.FREE_ANSWER), question(8, QuizQuestionType.TRUE_FALSE)],
                categories: [],
                catalogId: 2,
            },
        })
        await flushPromises()

        view.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()

        expect(api.batchConvert).toHaveBeenCalledTimes(2)
        expect(view.emitted('done')).toHaveLength(1)
        const reported = view.emitted('error')?.[0]?.[0] as {message: string} | undefined
        expect(reported?.message).toContain('Frage 7')
    })

    it('shows a missing key on its own and converts nothing', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.OPENAI, model: '', available: false})
        api.batchConvert.mockReset()
        view = mount(BatchActionModal, {
            attachTo: document.body,
            props: {
                show: true,
                action: 'convert',
                questions: [question(7, QuizQuestionType.FREE_ANSWER)],
                categories: [],
                catalogId: 2,
            },
        })
        await flushPromises()

        view.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()

        expect(api.batchConvert).not.toHaveBeenCalled()
        expect(view.emitted('done')).toBeUndefined()
        const reported = view.emitted('error')?.[0]?.[0] as {message: string} | undefined
        expect(reported?.message).toBe('quiz.ai.noKeyConfigured')
    })

    it('reports the questions the server did not convert', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.batchConvert.mockResolvedValue({generatedCount: 0, errors: ['Frage 7: in use']})
        view = mount(BatchActionModal, {
            attachTo: document.body,
            props: {
                show: true,
                action: 'convert',
                questions: [question(7, QuizQuestionType.FREE_ANSWER)],
                categories: [],
                catalogId: 2,
            },
        })
        await flushPromises()

        view.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()

        const reported = view.emitted('error')?.[0]?.[0] as {message: string} | undefined
        expect(reported?.message).toContain('Frage 7: in use')
    })
})
