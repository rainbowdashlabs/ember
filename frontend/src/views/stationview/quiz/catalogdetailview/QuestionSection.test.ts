/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {defineComponent, ref} from 'vue'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import QuestionSection from './QuestionSection.vue'
import QuestionFilterBar from './questionsection/QuestionFilterBar.vue'
import QuestionSectionToolbar from './questionsection/QuestionSectionToolbar.vue'
import ReadonlyQuestionAnswers from './ReadonlyQuestionAnswers.vue'
import {useQuestionForm} from './questionsection/useQuestionForm'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {acceptStorage, StorageNecessity} from '@/api/storage'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/composables/useBreakpoint', () => ({useBreakpoint: () => ({isMobile: ref(false)})}))
vi.mock('@/api', () => ({quiz: {deleteQuestion: vi.fn(), updateQuestion: vi.fn(), createQuestion: vi.fn()}}))

const STORAGE_KEY = 'quizCatalog.showAnswers'

function choiceQuestion(id: number, title: string, wrong: string): QuizQuestion {
    return {
        id,
        catalogId: 2,
        categoryId: null,
        quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE,
        title,
        description: '',
        imageUrl: null,
        points: 1,
        autoPoints: true,
        position: id,
        config: {
            options: [
                {text: `${title} richtig`, correct: true},
                {text: wrong, correct: false},
            ],
            pointsPerCorrect: 1,
        },
    } as unknown as QuizQuestion
}

const psa = choiceQuestion(7, 'Wofür steht PSA?', 'Pflicht-Schutzanzug')
const uvv = choiceQuestion(8, 'Wofür steht UVV?', 'Umwelt- und Verkehrsvorschrift')

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    window.localStorage.clear()
    document.body.innerHTML = ''
})

async function mountSection(): Promise<VueWrapper> {
    view = mount(QuestionSection, {
        attachTo: document.body,
        props: {catalogId: 2, questions: [psa, uvv], reports: [], categories: [], isFederated: false},
    })
    await flushPromises()
    return view
}

async function openEditor(section: VueWrapper, index = 0) {
    await section.findAll('[aria-label="common.edit"]').at(index)?.trigger('click')
    await flushPromises()
}

async function changeTitle(section: VueWrapper) {
    await section.find('input[placeholder="quiz.questions.questionTitle"]').setValue('Geänderter Fragetext')
}

function titleInput(section: VueWrapper): HTMLInputElement | null {
    return section.find('input[placeholder="quiz.questions.questionTitle"]').element as HTMLInputElement | null
}

function discardDialogShown(): boolean {
    return document.body.querySelector('[data-testid="question-discard-confirm"]') !== null
}

async function pressInDialog(selector: string) {
    document.body.querySelector<HTMLElement>(selector)?.click()
    await flushPromises()
}

/** The catalog list shows each question with its answers and asks before an opened question loses changes. */
describe('QuestionSection', () => {
    it('shows the answers of a folded question, wrong ones included, until they are switched off', async () => {
        acceptStorage(undefined, [StorageNecessity.COMFORT])
        const section = await mountSection()
        expect(section.text()).toContain('Pflicht-Schutzanzug')

        section.findComponent(QuestionFilterBar).vm.$emit('update:showAnswers', false)
        await flushPromises()

        expect(section.text()).toContain('Wofür steht PSA?')
        expect(section.text()).not.toContain('Pflicht-Schutzanzug')
        expect(window.localStorage.getItem(STORAGE_KEY)).toBe('false')
    })

    it('keeps the answers hidden where the browser remembers them switched off', async () => {
        window.localStorage.setItem(STORAGE_KEY, 'false')
        const section = await mountSection()

        expect(section.text()).toContain('Wofür steht PSA?')
        expect(section.text()).not.toContain('Pflicht-Schutzanzug')
    })

    it('closes an untouched question by its header without asking', async () => {
        const section = await mountSection()
        await openEditor(section)

        await section.find('[data-testid="question-editor-close"]').trigger('click')
        await flushPromises()

        expect(discardDialogShown()).toBe(false)
        expect(section.find('[data-testid="question-editor-close"]').exists()).toBe(false)
    })

    it('asks before closing a question with changes and closes it once they are discarded', async () => {
        const section = await mountSection()
        await openEditor(section)
        await changeTitle(section)

        await section.find('[data-testid="question-editor-close"]').trigger('click')
        await flushPromises()
        expect(discardDialogShown()).toBe(true)

        await pressInDialog('[data-testid="question-discard-confirm"]')
        expect(section.find('[data-testid="question-editor-close"]').exists()).toBe(false)
        expect(section.emitted('updated')).toHaveLength(1)
    })

    it('keeps the question open with its changes when the dialog is cancelled', async () => {
        const section = await mountSection()
        await openEditor(section)
        await changeTitle(section)

        await section.find('[data-testid="question-editor-close"]').trigger('click')
        await flushPromises()
        await pressInDialog('[data-cancel]')

        expect(titleInput(section)?.value).toBe('Geänderter Fragetext')
    })

    it('asks before opening another question and opens it once the changes are discarded', async () => {
        const section = await mountSection()
        await openEditor(section, 0)
        await changeTitle(section)

        await section.find('[aria-label="common.edit"]').trigger('click')
        await flushPromises()
        expect(discardDialogShown()).toBe(true)
        expect(titleInput(section)?.value).toBe('Geänderter Fragetext')

        await pressInDialog('[data-testid="question-discard-confirm"]')
        expect(titleInput(section)?.value).toBe('Wofür steht UVV?')
    })

    it('asks before starting a new question while another holds changes', async () => {
        const section = await mountSection()
        await openEditor(section)
        await changeTitle(section)

        section.findComponent(QuestionSectionToolbar).vm.$emit('create')
        await flushPromises()

        expect(discardDialogShown()).toBe(true)
    })
})

describe('useQuestionForm', () => {
    it('counts a picture waiting for a matching question as a change', async () => {
        let form: ReturnType<typeof useQuestionForm> | null = null
        view = mount(defineComponent({
            setup() {
                form = useQuestionForm(ref(2), () => {}, () => {})
                return () => null
            },
        }))
        form!.expandEditQuestion(psa)
        await flushPromises()
        expect(form!.questionDirty.value).toBe(false)

        form!.matchPictures.pick('item-1', new File(['x'], 'bild.png', {type: 'image/png'}))

        expect(form!.questionDirty.value).toBe(true)
    })
})

describe('ReadonlyQuestionAnswers', () => {
    it('labels the wrong words of a gap question before listing them', () => {
        const gap = {
            ...psa,
            quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK,
            config: {text: 'Die [Würde] des Menschen ist unantastbar.', answers: ['Würde'], distractors: ['Freiheit'], useDropdown: true, pointsPerCorrect: 1},
        } as unknown as QuizQuestion
        const answers = mount(ReadonlyQuestionAnswers, {props: {question: gap, showPictures: true}})
        view = answers

        const text = answers.text()
        expect(text).toContain('quiz.questions.config.distractors:')
        expect(text.indexOf('quiz.questions.config.distractors:')).toBeLessThan(text.indexOf('Freiheit'))
    })
})
