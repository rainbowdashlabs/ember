/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import ConvertQuestionDialog from './ConvertQuestionDialog.vue'
import {AiVendor, QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({convertQuestion: vi.fn()}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({ai: api}))
vi.mock('@/util/aiCredentials', () => credentials)

const question = {
    id: 7,
    catalogId: 2,
    categoryId: null,
    quizQuestionType: QuizQuestionType.FREE_ANSWER,
    title: 'Wofür steht PSA?',
    description: '',
    imageUrl: null,
    points: 2,
    autoPoints: true,
    position: 0,
    source: QuizQuestionSource.HUMAN,
    config: {answers: ['Persönliche Schutzausrüstung'], lines: 1, pointsPerCorrect: 2},
} as unknown as QuizQuestion

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
})

async function open(): Promise<VueWrapper> {
    view = mount(ConvertQuestionDialog, {attachTo: document.body, props: {show: false, question}})
    await view.setProps({show: true})
    await flushPromises()
    return view
}

function options(): string[] {
    return [...document.body.querySelectorAll('[data-testid="convert-target"] option')].map(option => option.getAttribute('value') ?? '')
}

async function start() {
    document.body.querySelector<HTMLElement>('[data-testid="convert-start"]')?.click()
    await flushPromises()
}

/** One question is rewritten by the AI as another type and handed on unsaved. */
describe('ConvertQuestionDialog', () => {
    it('offers every type an AI writes except the question\'s own', async () => {
        await open()

        expect(options()).toContain(QuizQuestionType.MULTIPLE_CHOICE)
        expect(options()).not.toContain(QuizQuestionType.FREE_ANSWER)
        expect(options()).not.toContain(QuizQuestionType.IMAGE_MATCH)
    })

    it('hands on the rewritten question for review', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        const proposal = {quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, title: 'Wofür steht PSA?', config: '{}'}
        api.convertQuestion.mockResolvedValue(proposal)
        const dialog = await open()

        await start()

        expect(api.convertQuestion).toHaveBeenCalledWith({
            questionId: 7, targetType: QuizQuestionType.MULTIPLE_CHOICE, provider: AiVendor.CLAUDE, model: null,
        })
        expect(dialog.emitted('proposed')?.[0]).toEqual([question, proposal])
    })

    it('drops a rewrite that arrives after the dialog was closed', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        let answer: (value: unknown) => void = () => {}
        api.convertQuestion.mockReturnValue(new Promise(resolve => { answer = resolve }))
        const dialog = await open()

        await start()
        await dialog.setProps({show: false})
        answer({quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, title: 'Spät', config: '{}'})
        await flushPromises()

        expect(dialog.emitted('proposed')).toBeUndefined()
    })

    it('points out that a picture question no longer shows its pictures', async () => {
        view = mount(ConvertQuestionDialog, {
            attachTo: document.body,
            props: {show: false, question: {...question, quizQuestionType: QuizQuestionType.IMAGE_MATCH} as QuizQuestion},
        })
        await view.setProps({show: true})
        await flushPromises()

        expect(document.body.querySelector('[data-testid="convert-picture-hint"]')).not.toBeNull()
    })

    it('shows that no key is set instead of asking the AI', async () => {
        api.convertQuestion.mockClear()
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.OPENAI, model: '', available: false})
        const dialog = await open()

        await start()

        expect(api.convertQuestion).not.toHaveBeenCalled()
        expect(document.body.textContent).toContain('quiz.ai.noKeyConfigured')
        expect(dialog.emitted('proposed')).toBeUndefined()
    })
})
