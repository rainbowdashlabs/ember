/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import ExplainBatchDialog from './ExplainBatchDialog.vue'
import {AiVendor, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    ai: {startExplaining: vi.fn(), pollExplaining: vi.fn()},
    quiz: {saveExplanation: vi.fn()},
}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => (values ? `${key} ${JSON.stringify(values)}` : key)})}))
vi.mock('@/api', () => api)
vi.mock('@/util/aiCredentials', () => credentials)

const questions = [
    {id: 7, title: 'Frage 7', explanation: 'Alt'},
    {id: 8, title: 'Frage 8', explanation: ''},
    {id: 9, title: 'Frage 9', explanation: ''},
] as unknown as QuizQuestion[]

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
})

/** Drafts are shown for review; only the ticked ones are saved, as corrected, and a failed one is named. */
describe('ExplainBatchDialog', () => {
    it('saves only the ticked drafts as corrected, as written by an AI', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.ai.startExplaining.mockResolvedValue('explain-1')
        api.ai.pollExplaining.mockResolvedValueOnce({
            results: [
                {questionId: 7, explanation: 'Neu sieben', failure: null},
                {questionId: 8, explanation: 'Neu acht', failure: null},
                {questionId: 9, explanation: null, failure: 'offline'},
            ],
            done: true,
        })
        api.quiz.saveExplanation.mockResolvedValue({})
        view = mount(ExplainBatchDialog, {attachTo: document.body, props: {show: false, questions, pollMillis: 0}})
        await view.setProps({show: true})
        await flushPromises()

        document.body.querySelector<HTMLElement>('[data-testid="explain-batch-start"]')!.click()
        await vi.waitFor(() => expect(document.body.querySelector('[data-testid="explain-batch-save"]')).not.toBeNull())
        expect(api.ai.startExplaining).toHaveBeenCalledWith({questionIds: [7, 8, 9], provider: AiVendor.CLAUDE, model: null})
        expect(document.body.querySelector('[data-testid="explain-batch-failures"]')?.textContent).toContain('Frage 9: offline')

        const rows = document.body.querySelectorAll('[data-testid="explanation-draft"]')
        const firstDraft = rows[0]!.querySelector('textarea')!
        firstDraft.value = 'Korrigiert sieben'
        firstDraft.dispatchEvent(new Event('input'))
        rows[1]!.querySelector<HTMLInputElement>('input[type="checkbox"]')!.click()
        await flushPromises()

        document.body.querySelector<HTMLElement>('[data-testid="explain-batch-save"]')!.click()
        await vi.waitFor(() => expect(view!.emitted('saved')).toBeDefined())

        expect(api.quiz.saveExplanation).toHaveBeenCalledTimes(1)
        expect(api.quiz.saveExplanation).toHaveBeenCalledWith(7, 'Korrigiert sieben', true)
    })
})
