/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import GenerationShapeFields from '@/components/quiz/GenerationShapeFields.vue'
import RegenerateQuestionDialog from './RegenerateQuestionDialog.vue'
import {AiVendor, QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({regenerateQuestion: vi.fn()}))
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

async function open(initialNote?: string): Promise<VueWrapper> {
    view = mount(RegenerateQuestionDialog, {attachTo: document.body, props: {show: false, question, initialNote}})
    await view.setProps({show: true})
    await flushPromises()
    return view
}

async function start() {
    document.body.querySelector<HTMLElement>('[data-testid="regenerate-start"]')?.click()
    await flushPromises()
}

/** One question is written again by the AI as its own type, with an optional correction, and handed on unsaved. */
describe('RegenerateQuestionDialog', () => {
    it('hands on the rewritten question with the correction asked for and the question\'s own size', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        const proposal = {questionId: 7, quizQuestionType: QuizQuestionType.FREE_ANSWER, title: 'Was heißt PSA?', config: '{}'}
        api.regenerateQuestion.mockResolvedValue(proposal)
        const dialog = await open('Gemeint ist die Schutzausrüstung')

        expect(document.body.querySelector<HTMLTextAreaElement>('[data-testid="regenerate-note"] textarea, textarea[data-testid="regenerate-note"]')?.value)
            .toBe('Gemeint ist die Schutzausrüstung')
        await start()

        expect(api.regenerateQuestion).toHaveBeenCalledWith({
            questionId: 7, provider: AiVendor.CLAUDE, model: null, note: 'Gemeint ist die Schutzausrüstung',
            shape: {samples: {min: 1, max: 1}}, difficulty: null,
        })
        expect(dialog.emitted('proposed')?.[0]).toEqual([question, proposal])
    })

    it('sends no note when none is written and drops a rewrite that arrives after closing', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        let answer: (value: unknown) => void = () => {}
        api.regenerateQuestion.mockReturnValue(new Promise(resolve => { answer = resolve }))
        const dialog = await open()

        await start()
        expect(api.regenerateQuestion).toHaveBeenLastCalledWith(expect.objectContaining({note: null}))
        await dialog.setProps({show: false})
        answer({questionId: 7, quizQuestionType: QuizQuestionType.FREE_ANSWER, title: 'Spät', config: '{}'})
        await flushPromises()

        expect(dialog.emitted('proposed')).toBeUndefined()
    })

    it('holds the start back while the parts are turned round', async () => {
        api.regenerateQuestion.mockReset()
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        const dialog = await open()
        dialog.findComponent(GenerationShapeFields).vm.$emit('update:modelValue', {samples: {min: 3, max: 1}})
        await flushPromises()

        expect(document.body.querySelector<HTMLButtonElement>('[data-testid="regenerate-start"]')?.disabled).toBe(true)
        await start()
        expect(api.regenerateQuestion).not.toHaveBeenCalled()
    })
})
