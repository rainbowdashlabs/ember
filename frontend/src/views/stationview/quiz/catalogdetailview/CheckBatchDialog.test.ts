/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import CheckBatchDialog from './CheckBatchDialog.vue'
import {AiVendor, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({startCheck: vi.fn(), pollCheck: vi.fn()}))
const credentials = vi.hoisted(() => ({loadAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => (values ? `${key} ${JSON.stringify(values)}` : key)})}))
vi.mock('@/api', () => ({ai: api}))
vi.mock('@/util/aiCredentials', () => credentials)

const questions = [{id: 7, title: 'Frage 7'}, {id: 8, title: 'Frage 8'}] as unknown as QuizQuestion[]

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
})

/** The selected questions are checked in one job, and the dialog sums up the findings and names what failed. */
describe('CheckBatchDialog', () => {
    it('checks the selection and sums up what came of it', async () => {
        credentials.loadAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.startCheck.mockResolvedValue('check-1')
        api.pollCheck
            .mockResolvedValueOnce({results: [{questionId: 7, findings: 2, failure: null}], done: false})
            .mockResolvedValueOnce({results: [{questionId: 8, findings: 0, failure: 'offline'}], done: true})
        view = mount(CheckBatchDialog, {attachTo: document.body, props: {show: false, questions, pollMillis: 0}})
        await view.setProps({show: true})
        await flushPromises()

        document.body.querySelector<HTMLElement>('[data-testid="check-batch-start"]')!.click()
        await vi.waitFor(() => expect(view!.emitted('checked')).toBeDefined())
        await flushPromises()

        expect(api.startCheck).toHaveBeenCalledWith({questionIds: [7, 8], provider: AiVendor.CLAUDE, model: null})
        expect(document.body.querySelector('[data-testid="check-batch-summary"]')?.textContent).toContain('"checked":1,"findings":2')
        expect(document.body.querySelector('[data-testid="check-batch-failures"]')?.textContent).toContain('Frage 8: offline')
    })
})
