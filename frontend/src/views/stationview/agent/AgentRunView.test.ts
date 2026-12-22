/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import AgentRunView from './AgentRunView.vue'

const agent = vi.hoisted(() => ({getRun: vi.fn(), stopRun: vi.fn(), confirmAction: vi.fn(), rejectAction: vi.fn()}))
const quiz = vi.hoisted(() => ({createQuestion: vi.fn(), listQuestions: vi.fn()}))
const router = vi.hoisted(() => ({push: vi.fn(), back: vi.fn()}))
const permissions = vi.hoisted(() => ({editsCatalogs: true}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {id: '9'}}), useRouter: () => router}))
vi.mock('@/api', () => ({
    agent, quiz,
    ai: {generatedConfig: (config: string) => JSON.parse(config)},
    knowledgeBase: {getTextContent: () => Promise.resolve('## Alt')},
}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true)})}))
vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({hasPermission: () => permissions.editsCatalogs})}))
vi.mock('@/components/layout/ViewContent.vue', () => ({default: {props: ['title'], template: '<div><slot/></div>'}}))

function run(status: string) {
    return {
        id: 9, toolset: 'QUESTIONS', status, limits: [], summary: status === 'FINISHED' ? 'Fertig.' : '',
        vendor: 'CLAUDE', model: 'claude-test', inputTokens: 100, outputTokens: 20,
        startedAt: '2026-12-22T10:00:00Z', finishedAt: null,
    }
}

function detail(status: string, input: Record<string, unknown>, steps: unknown[], actions: unknown[] = []) {
    return {run: run(status), input, steps, actions}
}

function proposal(position: number, title: string, extra: Record<string, unknown> = {}) {
    return {
        position, kind: 'PROPOSAL', tool: 'propose_question', createdAt: '',
        details: {
            type: 'TRUE_FALSE', title, config: {correctAnswer: false}, difficulty: 4, categoryId: null,
            generalKnowledge: false,
            sources: [{ref: 'wiki:12', fileId: 12, partnerStationUid: null, partnerFileId: null, title: 'Merkblatt', version: 3, stationName: null, excerpt: 'Mindestens 18 Jahre.'}],
            ...extra,
        },
    }
}

function action(state: string) {
    return {position: 2, tool: 'write_note', payload: {text: 'Leitern'}, state, result: null, decidedAt: state === 'PENDING' ? null : '2026-12-22T10:05:00Z'}
}

const SEARCH = {position: 1, kind: 'TOOL_RESULT', tool: 'wiki_search', createdAt: '', details: {query: 'Atemschutz', hits: 3}}
const ASKED = {position: 2, kind: 'PENDING_ACTION', tool: 'write_note', createdAt: '', details: {text: 'Leitern'}}

function saveButton(view: ReturnType<typeof mount>) {
    return view.findAll('button').find(button => button.text().includes('quiz.ai.acceptSelected'))
}

beforeEach(() => {
    permissions.editsCatalogs = true
    quiz.listQuestions.mockResolvedValue([])
    quiz.createQuestion.mockResolvedValue({})
})
afterEach(() => {
    vi.clearAllMocks()
    vi.useRealTimers()
})

/** The run page polls the trace, stops a run, decides on its changes, and saves the accepted proposals once. */
describe('AgentRunView', () => {
    it('saves the accepted proposals with their sources, general knowledge without any', async () => {
        agent.getRun.mockResolvedValue(detail('FINISHED', {catalogId: 5, count: 3},
            [SEARCH, proposal(2, 'Erste?'), proposal(3, 'Zweite?'), proposal(4, 'Wissen?', {generalKnowledge: true, sources: []})]))
        const view = mount(AgentRunView)
        await flushPromises()

        expect(view.get('[data-testid="agent-timeline"]').text()).toContain('agent.steps.wikiSearch')
        expect(view.get('[data-testid="agent-run-summary"]').text()).toBe('Fertig.')
        await view.findAll('[role="checkbox"]')[1]!.trigger('click')
        await saveButton(view)!.trigger('click')
        await flushPromises()

        expect(quiz.createQuestion).toHaveBeenCalledTimes(2)
        expect(quiz.createQuestion.mock.calls[0]).toEqual([5, expect.objectContaining({
            title: 'Erste?',
            sources: [{fileId: 12, partnerStationUid: null, partnerFileId: null, title: 'Merkblatt', version: 3, stationName: null, excerpt: 'Mindestens 18 Jahre.'}],
        })])
        expect(quiz.createQuestion.mock.calls[1]).toEqual([5, expect.objectContaining({title: 'Wissen?', sources: []})])
        expect(router.push).toHaveBeenCalledWith({name: 'quiz-catalog-detail', params: {id: 5}})
    })

    it('polls the steps behind the last one it holds until the run is over', async () => {
        vi.useFakeTimers()
        agent.getRun
            .mockResolvedValueOnce(detail('RUNNING', {catalogId: 5, count: 3}, [SEARCH]))
            .mockResolvedValueOnce(detail('FINISHED', {catalogId: 5, count: 3}, [proposal(2, 'Erste?')]))
        const view = mount(AgentRunView)
        await flushPromises()

        await vi.advanceTimersByTimeAsync(3000)
        await vi.advanceTimersByTimeAsync(10000)

        expect(agent.getRun.mock.calls).toEqual([[9, 0], [9, 1]])
        expect(view.findAll('[data-testid="agent-timeline"] li')).toHaveLength(2)
        view.unmount()
    })

    it('marks proposals the catalog holds already and saves nothing twice', async () => {
        quiz.listQuestions.mockResolvedValue([{title: 'Erste?', quizQuestionType: 'TRUE_FALSE', config: {}}])
        agent.getRun.mockResolvedValue(detail('FINISHED', {catalogId: 5, count: 1}, [proposal(2, 'Erste?')]))
        const view = mount(AgentRunView)
        await flushPromises()

        expect(view.find('[data-testid="preview-saved"]').exists()).toBe(true)
        expect(saveButton(view)!.attributes('disabled')).toBeDefined()
    })

    it('keeps the proposals for review when the catalog cannot be read and takes back a failure', async () => {
        quiz.listQuestions.mockRejectedValueOnce(new Error('offline'))
        agent.getRun.mockResolvedValue(detail('FINISHED', {catalogId: 5, count: 1}, [proposal(2, 'Erste?')]))
        const view = mount(AgentRunView)
        await flushPromises()

        expect(view.findAll('[role="checkbox"]')).toHaveLength(1)
        expect(view.find('[data-testid="preview-saved"]').exists()).toBe(false)
    })

    it('does not select a saved proposal again', async () => {
        quiz.listQuestions.mockResolvedValue([{title: 'Erste?', quizQuestionType: 'TRUE_FALSE', config: {}}])
        agent.getRun.mockResolvedValue(detail('FINISHED', {catalogId: 5, count: 1}, [proposal(2, 'Erste?')]))
        const view = mount(AgentRunView)
        await flushPromises()

        await view.get('[role="checkbox"]').trigger('click')

        expect(view.get('[role="checkbox"]').attributes('aria-checked')).toBe('false')
    })

    it('shows the proposals without saving to a reader who may not edit catalogs', async () => {
        permissions.editsCatalogs = false
        agent.getRun.mockResolvedValue(detail('FINISHED', {catalogId: 5, count: 1}, [proposal(2, 'Erste?')]))
        const view = mount(AgentRunView)
        await flushPromises()

        expect(view.find('[data-testid="agent-review-readonly"]').exists()).toBe(true)
        expect(saveButton(view)).toBeUndefined()
    })

    it('stops a running run', async () => {
        agent.getRun.mockResolvedValue(detail('RUNNING', {catalogId: 5}, []))
        agent.stopRun.mockResolvedValue(run('STOPPED'))
        const view = mount(AgentRunView)
        await flushPromises()

        await view.get('[data-testid="agent-run-stop"]').trigger('click')
        await flushPromises()

        expect(agent.stopRun).toHaveBeenCalledWith(9)
        expect(view.find('[data-testid="agent-run-stop"]').exists()).toBe(false)
        view.unmount()
    })

    it('confirms a change the run asked for and shows it as carried out', async () => {
        agent.getRun.mockResolvedValue(detail('FINISHED', {}, [ASKED], [action('PENDING')]))
        agent.confirmAction.mockResolvedValue(action('CONFIRMED'))
        const view = mount(AgentRunView)
        await flushPromises()

        expect(view.get('[data-testid="agent-timeline"]').text()).toContain('agent.steps.pendingAction')
        await view.get('[data-testid="agent-action-confirm"]').trigger('click')
        await flushPromises()

        expect(agent.confirmAction).toHaveBeenCalledWith(9, 2, undefined)
        expect(view.get('[data-testid="agent-action-state"]').text()).toBe('agent.actions.states.CONFIRMED')
        expect(view.find('[data-testid="agent-action-confirm"]').exists()).toBe(false)
    })

    it('confirms a wiki draft with the edit, which a poll in between keeps', async () => {
        vi.useFakeTimers()
        const draft = {position: 2, tool: 'wiki_draft_article', state: 'PENDING', result: null, decidedAt: null,
            payload: {title: 'Atemschutz', markdown: '## Alt', folderId: 4, fileId: 7, baseVersion: 3, sources: []}}
        agent.getRun.mockResolvedValue(detail('RUNNING', {}, [], [draft]))
        agent.confirmAction.mockResolvedValue({...draft, state: 'CONFIRMED', result: {fileId: 9}})
        const view = mount(AgentRunView)
        await flushPromises()

        expect(view.get('[data-testid="wiki-draft-preview"]').html()).toContain('Alt')
        await view.get('[data-testid="wiki-draft-markdown"]').setValue('## Neu')
        await vi.advanceTimersByTimeAsync(3000)
        await view.get('[data-testid="agent-action-confirm"]').trigger('click')
        await flushPromises()

        expect(agent.getRun.mock.calls.length).toBeGreaterThan(1)
        expect(agent.confirmAction).toHaveBeenCalledWith(9, 2, expect.objectContaining({markdown: '## Neu', fileId: 7, baseVersion: 3}))
        expect(view.find('[data-testid="wiki-draft-open"]').exists()).toBe(true)
        view.unmount()
    })

    it('rejects a change, and a refused decision leaves it waiting', async () => {
        agent.getRun.mockResolvedValue(detail('FINISHED', {}, [ASKED], [action('PENDING')]))
        agent.confirmAction.mockRejectedValueOnce(new Error('refused'))
        agent.rejectAction.mockResolvedValue(action('REJECTED'))
        const view = mount(AgentRunView)
        await flushPromises()

        await view.get('[data-testid="agent-action-confirm"]').trigger('click')
        await flushPromises()
        expect(view.get('[data-testid="agent-action-state"]').text()).toBe('agent.actions.states.PENDING')

        await view.get('[data-testid="agent-action-reject"]').trigger('click')
        await flushPromises()

        expect(agent.rejectAction).toHaveBeenCalledWith(9, 2)
        expect(view.get('[data-testid="agent-action-state"]').text()).toBe('agent.actions.states.REJECTED')
    })
})
