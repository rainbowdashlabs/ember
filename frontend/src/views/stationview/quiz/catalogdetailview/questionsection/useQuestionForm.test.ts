/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {defineComponent, ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {useQuestionForm} from './useQuestionForm'

const api = vi.hoisted(() => ({
    createQuestion: vi.fn(),
    updateQuestion: vi.fn(),
    uploadQuestionImage: vi.fn(),
    deleteQuestionImage: vi.fn(),
    questionImageUrl: vi.fn(() => '/image'),
    uploadQuestionPicture: vi.fn(),
    listQuestionPictures: vi.fn(),
    deleteQuestionPicture: vi.fn(),
}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

function mountForm() {
    let questionForm: ReturnType<typeof useQuestionForm> | null = null
    const onUpdated = vi.fn()
    const onSaveFailed = vi.fn()
    mount(defineComponent({
        setup() {
            questionForm = useQuestionForm(ref(3), onUpdated, onSaveFailed)
            return () => null
        },
    }))
    return {form: questionForm as unknown as ReturnType<typeof useQuestionForm>, onUpdated, onSaveFailed}
}

function matchingQuestion(form: ReturnType<typeof useQuestionForm>) {
    form.expandNewQuestion()
    form.onQuestionTypeChange(QuizQuestionType.IMAGE_MATCH)
    form.questionTitle.value = 'Schläuche'
    form.questionConfig.value = {
        items: [{id: 'i1', pictureKey: null, termId: 't1'}, {id: 'i2', pictureKey: null, termId: 't2'}],
        terms: [{id: 't1', text: 'B'}, {id: 't2', text: 'C'}],
        pointsPerCorrect: 1,
    }
}

beforeEach(() => {
    vi.resetAllMocks()
    URL.createObjectURL = vi.fn(() => 'blob:preview')
    URL.revokeObjectURL = vi.fn()
})

describe('useQuestionForm saving a matching question', () => {
    it('updates the created question on retry after a picture upload failed, keeping the stored picture', async () => {
        const {form, onUpdated, onSaveFailed} = mountForm()
        matchingQuestion(form)
        form.matchPictures.pick('i1', new File(['a'], 'a.png'))
        form.matchPictures.pick('i2', new File(['b'], 'b.png'))
        api.createQuestion.mockResolvedValue({id: 42})
        api.uploadQuestionPicture.mockResolvedValueOnce({key: 'k1'}).mockRejectedValueOnce(new Error('quota'))

        expect(form.questionExists.value).toBe(false)
        await form.saveQuestion()
        expect(onSaveFailed).toHaveBeenCalledTimes(1)
        expect(form.questionExists.value).toBe(true)
        expect(onUpdated).not.toHaveBeenCalled()

        api.updateQuestion.mockResolvedValue({id: 42})
        api.uploadQuestionPicture.mockResolvedValueOnce({key: 'k2'})
        api.listQuestionPictures.mockResolvedValue([{key: 'k1'}, {key: 'k2'}, {key: 'stray'}])
        await form.saveQuestion()

        expect(api.createQuestion).toHaveBeenCalledTimes(1)
        expect(api.uploadQuestionPicture).toHaveBeenCalledTimes(3)
        const lastUpdate = api.updateQuestion.mock.calls.at(-1)
        expect(lastUpdate?.[0]).toBe(42)
        expect((lastUpdate?.[1] as {config: {items: {pictureKey: string}[]}}).config.items.map(item => item.pictureKey)).toEqual(['k1', 'k2'])
        expect(api.deleteQuestionPicture.mock.calls.map(call => call[0])).toEqual(['stray'])
        expect(onUpdated).toHaveBeenCalledTimes(1)
    })

    it('starts a new question with its type open again', () => {
        const {form} = mountForm()
        form.expandNewQuestion()
        expect(form.questionExists.value).toBe(false)
    })
})

describe('useQuestionForm saving a gap question', () => {
    it('creates a new gap question without a title, which the server sets', async () => {
        const {form, onUpdated} = mountForm()
        form.expandNewQuestion()
        form.onQuestionTypeChange(QuizQuestionType.FILL_IN_THE_BLANK)
        form.questionTitle.value = ''
        form.questionConfig.value = {text: 'Ein C-Schlauch ist [15 Meter] lang.', distractors: [], useDropdown: false}
        api.createQuestion.mockResolvedValue({id: 43})

        await form.saveQuestion()

        expect(api.createQuestion).toHaveBeenCalledTimes(1)
        expect(api.createQuestion.mock.calls[0]?.[1]).toMatchObject({
            title: '', quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK, config: {text: 'Ein C-Schlauch ist [15 Meter] lang.'},
        })
        expect(onUpdated).toHaveBeenCalledTimes(1)
    })

    it('still holds back any other question without a title', async () => {
        const {form} = mountForm()
        form.expandNewQuestion()
        form.onQuestionTypeChange(QuizQuestionType.TRUE_FALSE)
        form.questionTitle.value = '  '

        await form.saveQuestion()

        expect(api.createQuestion).not.toHaveBeenCalled()
    })
})
