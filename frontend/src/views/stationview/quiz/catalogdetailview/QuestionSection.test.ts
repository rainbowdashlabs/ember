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
import QuestionBatchBar from './questionsection/QuestionBatchBar.vue'
import QuestionInlineEditor from './QuestionInlineEditor.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import ConvertQuestionDialog from './ConvertQuestionDialog.vue'
import RegenerateQuestionDialog from './RegenerateQuestionDialog.vue'
import RegenerateBatchDialog from './RegenerateBatchDialog.vue'
import RegenerationReviewDialog from './RegenerationReviewDialog.vue'
import QuestionCard from './QuestionCard.vue'
import ReadonlyQuestionAnswers from './ReadonlyQuestionAnswers.vue'
import {useQuestionForm} from './questionsection/useQuestionForm'
import {AiVendor, QuizQuestionSource, QuizQuestionType, type QuizQuestion, type QuizQuestionReport} from '@/api/generated/schema'
import {acceptStorage, StorageNecessity} from '@/api/storage'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/composables/useBreakpoint', () => ({useBreakpoint: () => ({isMobile: ref(false)})}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))
const api = vi.hoisted(() => ({
    deleteQuestion: vi.fn(),
    updateQuestion: vi.fn(),
    createQuestion: vi.fn(),
    verifyQuestions: vi.fn(),
}))

const aiApi = vi.hoisted(() => ({checkQuestion: vi.fn()}))
const aiCredentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('@/api', () => ({
    quiz: api,
    ai: {generatedConfig: (config: string) => JSON.parse(config) as Record<string, unknown>, checkQuestion: aiApi.checkQuestion},
}))
vi.mock('@/util/aiCredentials', () => aiCredentials)
vi.mock('@/util/toast', () => ({showToast: vi.fn()}))
vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => true, isModuleEnabled: () => true}),
}))

const STORAGE_KEY = 'quizCatalog.showAnswers'

function choiceQuestion(id: number, title: string, wrong: string,
                        source: QuizQuestionSource = QuizQuestionSource.HUMAN): QuizQuestion {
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
        source,
        explanation: '',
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
const rtw = choiceQuestion(9, 'Wofür steht RTW?', 'Rüst- und Transportwagen', QuizQuestionSource.AI_GENERATED)
const dlk = choiceQuestion(10, 'Wofür steht DLK?', 'Drehleiter mit Kran', QuizQuestionSource.AI_GENERATED_VERIFIED)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    window.localStorage.clear()
    document.body.innerHTML = ''
})

async function mountSection(questions: QuizQuestion[] = [psa, uvv], reports: QuizQuestionReport[] = []): Promise<VueWrapper> {
    view = mount(QuestionSection, {
        attachTo: document.body,
        props: {catalogId: 2, questions, reports, categories: [], isFederated: false},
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

/** Questions an AI wrote carry a mark, can be filtered by it and are checked one by one or in a batch. */
describe('QuestionSection sources', () => {
    it('marks an unchecked AI question and leaves a person\'s question unmarked', async () => {
        const section = await mountSection([psa, rtw])

        const badges = section.findAll('[data-testid="question-source-badge"]')
        expect(badges).toHaveLength(1)
        expect(badges.at(0)?.text()).toContain('quiz.questions.source.AI_GENERATED')
    })

    it('lists only the questions of the chosen source', async () => {
        const section = await mountSection([psa, rtw])

        section.findComponent(QuestionFilterBar).vm.$emit('update:source', QuizQuestionSource.AI_GENERATED)
        await flushPromises()

        expect(section.text()).toContain('Wofür steht RTW?')
        expect(section.text()).not.toContain('Wofür steht PSA?')
    })

    it('offers the checked switch for an AI question only and saves it with the question', async () => {
        api.updateQuestion.mockResolvedValue(rtw)
        const section = await mountSection([psa, rtw])
        await openEditor(section, 0)
        expect(section.find('[data-testid="question-verified"]').exists()).toBe(false)

        await section.find('[data-testid="question-editor-close"]').trigger('click')
        await flushPromises()
        await openEditor(section, 1)
        const toggle = section.findAllComponents(ToggleInput)
            .find(candidate => candidate.attributes('data-testid') === 'question-verified')
        expect(toggle).toBeDefined()

        toggle?.vm.$emit('update:modelValue', true)
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()

        expect(api.updateQuestion).toHaveBeenCalledWith(9, expect.objectContaining({source: QuizQuestionSource.AI_GENERATED_VERIFIED}))
    })

    it('marks the selected AI questions as checked in one go', async () => {
        api.verifyQuestions.mockResolvedValue(1)
        const section = await mountSection([psa, rtw])
        await section.findAll('input[type="checkbox"]').at(1)?.setValue(true)
        await flushPromises()

        section.findComponent(QuestionBatchBar).vm.$emit('action', 'verify')
        await flushPromises()

        expect(api.verifyQuestions).toHaveBeenCalledWith(2, [9])
        expect(section.emitted('updated')).toHaveLength(1)
    })
})

async function selectEverything(section: VueWrapper) {
    await section.find('input[type="checkbox"]').setValue(true)
    await flushPromises()
    section.findComponent(QuestionBatchBar).vm.$emit('selectAll')
    await flushPromises()
}

describe('QuestionSection source edits', () => {
    async function saveAfterToggle(question: QuizQuestion, checked: boolean | null) {
        api.updateQuestion.mockResolvedValue(question)
        const section = await mountSection([question])
        await openEditor(section)
        if (checked !== null) {
            section.findAllComponents(ToggleInput)
                .find(candidate => candidate.attributes('data-testid') === 'question-verified')
                ?.vm.$emit('update:modelValue', checked)
        }
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()
        return api.updateQuestion.mock.calls.at(-1)?.[1]
    }

    it('takes the checked mark back when the switch is turned off', async () => {
        expect(await saveAfterToggle(dlk, false)).toEqual(expect.objectContaining({source: QuizQuestionSource.AI_GENERATED}))
    })

    it('sends no source when the editor did not change it, so a mark set elsewhere stays', async () => {
        expect(await saveAfterToggle(dlk, null)).toEqual(expect.objectContaining({source: null}))
    })

    it('sends every selected question and leaves picking the AI ones to the server', async () => {
        api.verifyQuestions.mockResolvedValue(1)
        const section = await mountSection([psa, rtw])
        await selectEverything(section)

        section.findComponent(QuestionBatchBar).vm.$emit('action', 'verify')
        await flushPromises()

        expect(api.verifyQuestions).toHaveBeenLastCalledWith(2, [7, 9])
    })

    it('offers marking as checked only where an unchecked AI question is selected', async () => {
        const section = await mountSection([psa, dlk])
        await selectEverything(section)

        expect(section.findComponent(QuestionBatchBar).props('hasUncheckedAi')).toBe(false)
    })

    it('reports a refused marking', async () => {
        api.verifyQuestions.mockRejectedValue(new Error('offline'))
        const section = await mountSection([rtw])
        await selectEverything(section)

        section.findComponent(QuestionBatchBar).vm.$emit('action', 'verify')
        await flushPromises()

        expect(section.emitted('error')).toHaveLength(1)
    })
})

/** A question an AI rewrote as another type opens unsaved in the editor and is saved as a conversion. */
describe('QuestionSection conversion', () => {
    const proposal = {
        quizQuestionType: QuizQuestionType.TRUE_FALSE,
        title: 'PSA steht für Persönliche Schutzausrüstung.',
        config: '{"correctAnswer":true}',
    }

    async function openProposal(): Promise<VueWrapper> {
        const section = await mountSection([psa])
        section.findComponent(ConvertQuestionDialog).vm.$emit('proposed', psa, proposal)
        await flushPromises()
        return section
    }

    it('opens the proposal in the editor with a hint to check it', async () => {
        const section = await openProposal()

        expect(section.find('[data-testid="question-converted-hint"]').exists()).toBe(true)
        expect(titleInput(section)?.value).toBe('PSA steht für Persönliche Schutzausrüstung.')
    })

    it('saves the proposal with its new type as rewritten by an AI', async () => {
        api.updateQuestion.mockResolvedValue(psa)
        const section = await openProposal()

        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()

        expect(api.updateQuestion).toHaveBeenLastCalledWith(7, expect.objectContaining({
            quizQuestionType: QuizQuestionType.TRUE_FALSE,
            config: {correctAnswer: true},
            rewrittenByAi: true,
            source: null,
        }))
    })

    it('offers no checked switch for an unsaved proposal of an AI question', async () => {
        const section = await mountSection([rtw])
        section.findComponent(ConvertQuestionDialog).vm.$emit('proposed', rtw, proposal)
        await flushPromises()

        expect(section.find('[data-testid="question-converted-hint"]').exists()).toBe(true)
        expect(section.find('[data-testid="question-verified"]').exists()).toBe(false)
    })

    it('saves a later plain edit without the rewrite mark', async () => {
        api.updateQuestion.mockResolvedValue(psa)
        const section = await openProposal()
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()

        await openEditor(section)
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()

        expect(api.updateQuestion).toHaveBeenLastCalledWith(7, expect.objectContaining({rewrittenByAi: null}))
    })

    it('asks before an unsaved proposal is thrown away', async () => {
        const section = await openProposal()

        await section.find('[data-testid="question-editor-close"]').trigger('click')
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
            config: {text: 'Die [Würde] des Menschen ist unantastbar.', answers: ['Würde'], distractors: ['Freiheit'], pointsPerCorrect: 1},
        } as unknown as QuizQuestion
        const answers = mount(ReadonlyQuestionAnswers, {props: {question: gap, showPictures: true}})
        view = answers

        const text = answers.text()
        expect(text).toContain('quiz.questions.config.distractors:')
        expect(text.indexOf('quiz.questions.config.distractors:')).toBeLessThan(text.indexOf('Freiheit'))
    })
})

/** A question an AI wrote again opens unsaved with its changes marked and is saved as rewritten by an AI. */
describe('QuestionSection regeneration', () => {
    const proposal = {
        questionId: 7,
        quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE,
        title: 'Wofür steht die Abkürzung PSA?',
        config: '{"options":[{"text":"Wofür steht PSA? richtig","correct":true},{"text":"Pflichtschutz","correct":false}],"pointsPerCorrect":1}',
    }

    async function openProposal(): Promise<VueWrapper> {
        const section = await mountSection([psa])
        section.findComponent(RegenerateQuestionDialog).vm.$emit('proposed', psa, proposal)
        await flushPromises()
        return section
    }

    it('sends the menu choice to the dialog it names', async () => {
        const section = await mountSection([psa])

        section.findComponent(QuestionCard).vm.$emit('ai', 'regenerate')
        await flushPromises()
        expect(section.findComponent(RegenerateQuestionDialog).props('show')).toBe(true)
        expect(section.findComponent(ConvertQuestionDialog).props('show')).toBe(false)
    })

    it('opens the proposal with its changes marked instead of the conversion hint', async () => {
        const section = await openProposal()

        expect(section.find('[data-testid="question-regenerated-hint"]').exists()).toBe(true)
        expect(section.find('[data-testid="question-converted-hint"]').exists()).toBe(false)
        expect(section.find('[data-testid="question-rewrite-diff"] [data-kind="added"]').text()).toContain('Abkürzung')
    })

    it('saves it as rewritten by an AI with its own type, and a later plain edit without the mark or the diff', async () => {
        api.updateQuestion.mockResolvedValue(psa)
        const section = await openProposal()

        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()
        expect(api.updateQuestion).toHaveBeenLastCalledWith(7, expect.objectContaining({
            quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE,
            rewrittenByAi: true,
            source: null,
        }))

        await openEditor(section)
        expect(section.find('[data-testid="question-rewrite-diff"]').exists()).toBe(false)
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()
        expect(api.updateQuestion).toHaveBeenLastCalledWith(7, expect.objectContaining({rewrittenByAi: null}))
    })
})

/** A batch the AI wrote again goes to a review, which can be closed and opened again before anything is saved. */
describe('QuestionSection batch regeneration', () => {
    const results = [{
        questionId: 7,
        proposal: {questionId: 7, quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, title: 'Wofür steht die Abkürzung PSA?', config: '{}'},
        failure: null,
    }]

    it('opens the batch dialog from the bar and the review once it is done', async () => {
        const section = await mountSection([psa])
        section.findComponent(QuestionCard).vm.$emit('toggleSelect')
        await flushPromises()

        section.findComponent(QuestionBatchBar).vm.$emit('action', 'regenerate')
        await flushPromises()
        expect(section.findComponent(RegenerateBatchDialog).props('show')).toBe(true)

        section.findComponent(RegenerateBatchDialog).vm.$emit('finished', results, new Map())
        await flushPromises()
        expect(section.findComponent(RegenerationReviewDialog).props('show')).toBe(true)
        expect(section.findComponent(RegenerationReviewDialog).props('items')).toHaveLength(1)
    })

    it('keeps the review when it is closed and offers to open it again', async () => {
        const section = await mountSection([psa])
        section.findComponent(RegenerateBatchDialog).vm.$emit('finished', results, new Map())
        await flushPromises()

        section.findComponent(RegenerationReviewDialog).vm.$emit('update:show', false)
        await flushPromises()
        expect(section.find('[data-testid="regeneration-pending"]').exists()).toBe(true)

        await section.find('[data-testid="regeneration-pending-open"]').trigger('click')
        expect(section.findComponent(RegenerationReviewDialog).props('show')).toBe(true)
    })
})

/** A reported question is written again with the report as its correction, and saving it closes the report. */
describe('QuestionSection regeneration from reports', () => {
    const report = {id: 31, questionId: 7, note: 'Die Abkürzung fehlt', reporterName: 'Mia', createdAt: '2026-12-01T10:00:00Z'} as unknown as QuizQuestionReport
    const proposal = {questionId: 7, quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, title: 'Wofür steht die Abkürzung PSA?', config: '{}'}

    it('opens the dialog with the report as the note and closes the report when the proposal is saved', async () => {
        api.updateQuestion.mockResolvedValue(psa)
        const section = await mountSection([psa], [report])

        section.findComponent(QuestionCard).vm.$emit('regenerateFromReport', report)
        await flushPromises()
        const dialog = section.findComponent(RegenerateQuestionDialog)
        expect(dialog.props('show')).toBe(true)
        expect(dialog.props('initialNote')).toBe('Die Abkürzung fehlt')

        dialog.vm.$emit('proposed', psa, proposal)
        await flushPromises()
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()

        expect(api.updateQuestion).toHaveBeenLastCalledWith(7, expect.objectContaining({rewrittenByAi: true, resolvesReports: [31]}))
    })

    it('writes all reported questions again in one batch, each with its reports as the note', async () => {
        const section = await mountSection([psa, uvv], [report])

        await section.find('[data-testid="reported-regenerate-all"]').trigger('click')
        await flushPromises()

        const batch = section.findComponent(RegenerateBatchDialog)
        expect(batch.props('show')).toBe(true)
        expect(batch.props('questions')).toEqual([psa])
        expect(batch.props('notes')).toEqual({7: 'Die Abkürzung fehlt'})
        expect(batch.props('reportIds')).toEqual(new Map([[7, [31]]]))
    })
})

/** One question is checked from its menu, and its findings show once the catalog is read again. */
describe('QuestionSection check', () => {
    it('checks a question from its menu and has the catalog read again', async () => {
        aiApi.checkQuestion.mockResolvedValue({questionId: 7, findings: 2, failure: null})
        aiCredentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        const section = await mountSection([psa])

        section.findComponent(QuestionCard).vm.$emit('ai', 'check')
        await flushPromises()

        expect(aiApi.checkQuestion).toHaveBeenCalledWith({questionId: 7, provider: AiVendor.CLAUDE, model: null})
        expect(section.emitted('updated')).toBeDefined()
    })
})

/** The difficulty is edited with the question and every save keeps it. */
describe('QuestionSection difficulty', () => {
    it('sends the level picked in the editor when the question is saved', async () => {
        api.updateQuestion.mockResolvedValue(psa)
        const section = await mountSection([{...psa, difficulty: 6}])

        await openEditor(section)
        await section.find('[data-testid="ai-difficulty-select"]').setValue('9')
        section.findComponent(QuestionInlineEditor).vm.$emit('save')
        await flushPromises()

        expect(api.updateQuestion).toHaveBeenLastCalledWith(7, expect.objectContaining({difficulty: 9}))
    })

    it('filters the list by a band of difficulty', async () => {
        const section = await mountSection([{...psa, difficulty: 2}, {...uvv, difficulty: 8}])

        await section.find('[data-testid="quiz-difficulty-filter"]').setValue('high')

        expect(section.findAllComponents(QuestionCard)).toHaveLength(1)
        expect(section.find('[data-testid="question-difficulty"]').text()).toContain('8')
    })
})
