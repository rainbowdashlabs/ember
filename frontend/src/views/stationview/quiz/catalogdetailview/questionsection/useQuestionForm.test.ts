/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {defineComponent, ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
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
vi.mock('@/api', () => ({quiz: api, ai: {generatedConfig: (config: string) => JSON.parse(config) as Record<string, unknown>}}))
vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

function mountForm(catalogDifficulty: number | null = null) {
    let questionForm: ReturnType<typeof useQuestionForm> | null = null
    const onUpdated = vi.fn()
    const onSaveFailed = vi.fn()
    mount(defineComponent({
        setup() {
            questionForm = useQuestionForm(ref(3), onUpdated, onSaveFailed, ref(catalogDifficulty))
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
        form.questionConfig.value = {text: 'Ein C-Schlauch ist [15 Meter] lang.', distractors: []}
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

function storedQuestion(difficulty: number | null): QuizQuestion {
    return {
        id: 7, catalogId: 3, categoryId: null, quizQuestionType: QuizQuestionType.TRUE_FALSE, title: 'Wasser ist nass',
        description: '', imageUrl: null, points: 1, autoPoints: true, position: 0, source: QuizQuestionSource.HUMAN,
        config: {correctAnswer: true}, difficulty, explanation: '',
    } as unknown as QuizQuestion
}

/** A save sends the level only when it was changed, so a rating made elsewhere meanwhile stays. */
describe('useQuestionForm saving the difficulty', () => {
    it('sends no level when the editor left it as loaded', async () => {
        const {form} = mountForm()
        form.expandEditQuestion(storedQuestion(4))
        api.updateQuestion.mockResolvedValue({id: 7})

        await form.saveQuestion()

        expect(api.updateQuestion.mock.calls[0]?.[1]).toMatchObject({difficulty: null, clearDifficulty: null})
    })

    it('sends a changed level and clears one taken away', async () => {
        const {form} = mountForm()
        api.updateQuestion.mockResolvedValue({id: 7})
        form.expandEditQuestion(storedQuestion(4))
        form.questionDifficulty.value = 8
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({difficulty: 8, clearDifficulty: null})

        form.expandEditQuestion(storedQuestion(4))
        form.questionDifficulty.value = null
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({difficulty: null, clearDifficulty: true})
    })

    it('gives a question written again the catalog difficulty', () => {
        const {form} = mountForm(6)

        form.expandRegeneratedQuestion(storedQuestion(2), {questionId: 7, quizQuestionType: QuizQuestionType.TRUE_FALSE, title: 'Neu', config: '{"correctAnswer":true}', explanation: null, difficulty: null})

        expect(form.questionDifficulty.value).toBe(6)
    })
})

/** A save sends the explanation only when it was changed, and a question written again takes its new one. */
describe('useQuestionForm saving the explanation', () => {
    it('sends no explanation when the editor left it as loaded and the written one when changed', async () => {
        const {form} = mountForm()
        api.updateQuestion.mockResolvedValue({id: 7})
        form.expandEditQuestion({...storedQuestion(null), explanation: 'Weil.'})
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({explanation: null})

        form.expandEditQuestion({...storedQuestion(null), explanation: 'Weil.'})
        form.questionExplanation.value = ' Darum. '
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({explanation: 'Darum.'})
    })

    it('puts a drafted explanation into the editor unsaved', () => {
        const {form} = mountForm()

        form.expandWithExplanation(storedQuestion(null), 'Entwurf')
        expect(form.questionExplanation.value).toBe('Entwurf')
        form.expandRegeneratedQuestion(storedQuestion(null), {questionId: 7, quizQuestionType: QuizQuestionType.TRUE_FALSE, title: 'Neu', config: '{"correctAnswer":true}', explanation: 'Neue Erklärung', difficulty: null})
        expect(form.questionExplanation.value).toBe('Neue Erklärung')
    })
    it('saves a question with an AI explanation or AI answers as an unchecked AI question once, not on later edits', async () => {
        const {form} = mountForm()
        api.updateQuestion.mockResolvedValue({id: 7})

        form.expandWithExplanation(storedQuestion(null), 'Entwurf')
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({editedByAi: true})

        form.expandEditQuestion(storedQuestion(null))
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({editedByAi: null})

        form.expandEditQuestion(storedQuestion(null))
        form.questionAiEdited.value = true
        await form.saveQuestion()
        expect(api.updateQuestion.mock.calls.at(-1)?.[1]).toMatchObject({editedByAi: true})
    })
})
