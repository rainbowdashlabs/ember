/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {ref} from 'vue'
import FormWizardView from './FormWizardView.vue'

const calls = vi.hoisted(() => ({
    createForm: vi.fn(),
    setFormVisibility: vi.fn(),
    saveLayout: vi.fn(),
    setRestrictions: vi.fn(),
    push: vi.fn(),
    query: {} as Record<string, string>,
}))

vi.mock('@/api', () => ({
    forms: {
        createForm: calls.createForm, setFormVisibility: calls.setFormVisibility,
        saveLayout: calls.saveLayout, setRestrictions: calls.setRestrictions,
    },
    memberGroups: {listGroups: () => Promise.resolve([])},
    userTags: {listChoosableTags: () => Promise.resolve([])},
    stationMembers: {listMembers: () => Promise.resolve([])},
}))
vi.mock('@/composables/useStations', () => ({useStations: () => ({currentStationId: ref('st-1')})}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({push: calls.push}),
    useRoute: () => ({query: calls.query}),
}))

function mountView() {
    return mount(FormWizardView, {
        global: {stubs: {ViewContent: {template: '<div><slot/></div>'}, MarkdownEditor: true, FormQuestionsSection: true}},
        attachTo: document.body,
    })
}

type View = ReturnType<typeof mountView>
type Setup = {$: {setupState: {
    layout: {addQuestion: (page: number, type: string) => void, pages: {value: {questions: {title: string}[]}[]}}
    set: (key: string, value: unknown) => void
}}}

const next = (wrapper: View) => wrapper.get('[data-testid="wizard-next"]').trigger('click')
const title = (wrapper: View) => wrapper.get('[data-testid="wizard-step-title"]').text()

async function walkToSummary(wrapper: View, purposeTestId: string | null) {
    if (purposeTestId) await wrapper.get(`[data-testid="${purposeTestId}"]`).trigger('click')
    await next(wrapper)
    await wrapper.find('input[placeholder="Titel"]').setValue('Kleidergrößen')
    await next(wrapper)
    expect(title(wrapper)).toBe('Was wird gefragt?')
    const setup = (wrapper.vm as unknown as Setup).$.setupState
    setup.layout.addQuestion(0, 'TEXT')
    setup.layout.pages.value[0]!.questions[0]!.title = 'Welche Größe?'
    await flushPromises()
    await next(wrapper)
    await next(wrapper)
    expect(title(wrapper)).toBe('Alles richtig?')
}

/** A form or poll created one question at a time, then its builder. */
describe('FormWizardView', () => {
    enableAutoUnmount(afterEach)

    beforeEach(() => {
        localStorage.clear()
        for (const call of [calls.createForm, calls.setFormVisibility, calls.saveLayout, calls.setRestrictions, calls.push]) call.mockReset()
        calls.query = {}
        calls.createForm.mockResolvedValue({id: 8})
        calls.saveLayout.mockResolvedValue({pages: [], questions: []})
    })

    it("creates a members' form with its questions and who may answer, then opens the builder", async () => {
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper, 'form-wizard-purpose-INTERNAL')
        ;(wrapper.vm as unknown as Setup).$.setupState.set('restriction', {userTypes: [], groupIds: [4], tagIds: [], memberIds: [], mode: 'OR'})
        await flushPromises()

        expect(wrapper.get('[data-testid="wizard-summary-questions"]').text()).toContain('Eine Frage')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.createForm).toHaveBeenCalledWith(expect.objectContaining({title: 'Kleidergrößen', purpose: 'INTERNAL'}))
        expect(calls.setFormVisibility).not.toHaveBeenCalled()
        expect(calls.saveLayout).toHaveBeenCalledWith(8, expect.objectContaining({
            questions: [expect.objectContaining({questionType: 'TEXT', title: 'Welche Größe?'})],
        }))
        expect(calls.setRestrictions).toHaveBeenCalledWith(8, {userTypes: [], groupIds: [4], tagIds: [], memberIds: [], mode: null})
        expect(calls.push).toHaveBeenCalledWith({name: 'forms-edit', params: {id: 8}, query: {created: '1'}})
    })

    it('starts a poll from the poll list with its purpose chosen, sets its reach and asks nobody to narrow who answers', async () => {
        calls.query = {purpose: 'POLL'}
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper, null)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.setFormVisibility).toHaveBeenCalledWith(8, 'PUBLIC')
        expect(calls.setRestrictions).not.toHaveBeenCalled()
        expect(calls.push).toHaveBeenCalledWith({name: 'pages-polls-edit', params: {id: 8}, query: {created: '1'}})
    })

    it('shows what failed once the form exists and leads to the builder', async () => {
        calls.saveLayout.mockRejectedValue(new Error('refused'))
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper, 'form-wizard-purpose-CONTACT')

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(wrapper.get('[data-testid="wizard-partly-created"]').text()).toContain('Das Formular wurde angelegt')
        await wrapper.get('[data-testid="wizard-open-editor"]').trigger('click')
        expect(calls.push).toHaveBeenCalledWith({name: 'pages-forms-edit', params: {id: 8}, query: {created: '1'}})
    })

    it('holds back a question the newly chosen purpose does not offer', async () => {
        const wrapper = mountView()
        await flushPromises()
        await wrapper.get('[data-testid="form-wizard-purpose-POLL"]').trigger('click')
        await next(wrapper)
        await wrapper.find('input[placeholder="Titel"]').setValue('Abstimmung')
        await next(wrapper)
        ;(wrapper.vm as unknown as Setup).$.setupState.layout.addQuestion(0, 'RATING')
        await flushPromises()
        await wrapper.findAll('[role="button"]').at(0)?.trigger('click')
        await wrapper.get('[data-testid="form-wizard-purpose-CONTACT"]').trigger('click')
        await next(wrapper)
        await next(wrapper)

        expect(wrapper.find('[data-testid="form-wizard-unfitting"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()
    })

    it('resumes a draft with its questions and creates the form with them', async () => {
        localStorage.setItem('storage_consent', 'accepted')
        const question = {
            id: 'temp-1', questionType: 'TEXT', title: 'Aus dem Entwurf', description: '', required: false, shuffle: false,
            config: {}, branch: null,
        }
        localStorage.setItem('creation_wizard_drafts', JSON.stringify({
            'form:st-1': {
                answers: {
                    purpose: 'INTERNAL',
                    settings: {title: 'Entwurf', description: '', shuffleQuestions: false, allowEdit: true, forced: false,
                        startAt: '', endAt: '', completionMessage: '', completionLinkLabel: ''},
                    completionLink: '', visibility: 'PUBLIC',
                    restriction: {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: 'OR'},
                    pages: [{key: 'p0', title: '', description: '', after: {kind: 'NEXT'}, questions: [question]}],
                },
                stepId: 'summary',
                visited: ['purpose', 'basics', 'questions', 'after', 'summary'],
                savedAt: Date.now(),
            },
        }))
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="wizard-draft-resume"]').trigger('click')
        await flushPromises()
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.saveLayout).toHaveBeenCalledWith(8, expect.objectContaining({
            questions: [expect.objectContaining({title: 'Aus dem Entwurf'})],
        }))
    })

    it('keeps a moved start and moves the end along in the wizard', async () => {
        const wrapper = mountView()
        await flushPromises()
        await wrapper.get('[data-testid="form-wizard-purpose-INTERNAL"]').trigger('click')
        await next(wrapper)
        const moments = () => wrapper.findAll('[data-moment] input')
        await moments().at(0)?.setValue('2027-03-01')
        await moments().at(1)?.setValue('10:00')
        await moments().at(2)?.setValue('2027-03-01')
        await moments().at(3)?.setValue('12:00')

        await moments().at(0)?.setValue('2027-03-05')
        await flushPromises()

        const settings = (wrapper.vm as unknown as {$: {setupState: {settings: {startAt: string, endAt: string}}}}).$.setupState.settings
        expect(settings.startAt).toBe('2027-03-05T10:00')
        expect(settings.endAt).toBe('2027-03-05T12:00')
    })
})
