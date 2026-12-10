/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import LiveQuizStartDialog from './LiveQuizStartDialog.vue'
import {QuizQuestionType, type QuizCategory, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({startLiveQuiz: vi.fn()}))
const router = vi.hoisted(() => ({push: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => (values ? `${key} ${JSON.stringify(values)}` : key)})}))
vi.mock('vue-router', () => ({useRouter: () => router}))
vi.mock('@/api/liveQuiz', () => api)

const questions = [
    {id: 1, quizQuestionType: QuizQuestionType.TRUE_FALSE, categoryId: null},
    {id: 2, quizQuestionType: QuizQuestionType.FREE_ANSWER, categoryId: 9},
    {id: 3, quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, categoryId: 9},
] as unknown as QuizQuestion[]
const categories = [{id: 9, name: 'Stiche'}] as unknown as QuizCategory[]

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
    vi.resetAllMocks()
})

async function open(selected: QuizQuestion[]) {
    view = mount(LiveQuizStartDialog, {attachTo: document.body, props: {show: false, catalogId: 4, questions, categories, selected}})
    await view.setProps({show: true})
    await flushPromises()
}

function find(testId: string): HTMLElement | null {
    return document.body.querySelector<HTMLElement>(`[data-testid="${testId}"]`)
}

/** The dialog shows how many questions a live quiz asks and leaves out, and opens the projector once started. */
describe('LiveQuizStartDialog', () => {
    it('starts with the whole catalog and leaves out what cannot be graded', async () => {
        api.startLiveQuiz.mockResolvedValue({id: 'session-1'})
        await open([])

        expect(find('live-start-count')?.textContent).toContain('"count":2')
        expect(find('live-start-left-out')?.textContent).toContain('"count":1')
        find('live-start-go')!.click()
        await flushPromises()

        expect(api.startLiveQuiz).toHaveBeenCalledWith({
            catalogId: 4, categoryId: null, questionIds: null, secondsPerQuestion: 30, speedCounts: false,
        })
        expect(router.push).toHaveBeenCalledWith({name: 'quiz-live', params: {id: 'session-1'}})
    })

    it('starts from the selection when questions were selected', async () => {
        api.startLiveQuiz.mockResolvedValue({id: 'session-2'})
        await open([questions[0]!])

        expect(find('live-start-left-out')).toBeNull()
        find('live-start-go')!.click()
        await flushPromises()

        expect(api.startLiveQuiz).toHaveBeenCalledWith(expect.objectContaining({questionIds: [1], categoryId: null}))
    })

    it('offers no start when none of the selected questions can be graded', async () => {
        await open([questions[1]!])

        expect(find('live-start-none')).not.toBeNull()
        expect(find('live-start-go')?.hasAttribute('disabled')).toBe(true)
    })
})
