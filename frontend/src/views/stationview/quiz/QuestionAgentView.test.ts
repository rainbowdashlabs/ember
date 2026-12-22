/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import QuestionAgentView from './QuestionAgentView.vue'

const agent = vi.hoisted(() => ({startQuestionAgent: vi.fn(), listRuns: vi.fn(async () => [])}))
const quiz = vi.hoisted(() => ({getCatalog: vi.fn()}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))
const router = vi.hoisted(() => ({push: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {id: '5'}}), useRouter: () => router}))
vi.mock('@/api', () => ({agent, quiz, knowledgeBase: {search: vi.fn()}}))
vi.mock('@/util/aiCredentials', () => credentials)
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true)})}))
vi.mock('@/components/layout/ViewContent.vue', () => ({default: {props: ['title'], template: '<div><slot/></div>'}}))

const ORDER = {
    topic: 'Atemschutz', categoryId: 7, documents: ['wiki:12'], count: 4, difficultyMin: 2, difficultyMax: 6,
    types: ['ORDERING'], note: null, generalKnowledge: false,
}

async function page() {
    quiz.getCatalog.mockResolvedValue({id: 5, name: 'Atemschutz', aiDifficulty: {min: 2, max: 6}, categories: []})
    const view = mount(QuestionAgentView)
    await flushPromises()
    return view
}

afterEach(() => vi.clearAllMocks())

/** Starting the agent asks for the AI provider first and opens the run it started. */
describe('QuestionAgentView', () => {
    it('starts the run for the catalog with the provider and opens it', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: 'CLAUDE', model: 'claude-x', available: true})
        agent.startQuestionAgent.mockResolvedValue({id: 11})
        const view = await page()

        view.findComponent({name: 'QuestionAgentForm'}).vm.$emit('start', ORDER)
        await flushPromises()

        expect(agent.startQuestionAgent).toHaveBeenCalledWith({...ORDER, catalogId: 5, vendor: 'CLAUDE', model: 'claude-x'})
        expect(router.push).toHaveBeenCalledWith({name: 'agent-run', params: {id: 11}})
        expect(view.find('[data-testid="agent-data-hint"]').exists()).toBe(true)
    })

    it('starts nothing without an AI key', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: 'OPENAI', model: '', available: false})
        const view = await page()

        view.findComponent({name: 'QuestionAgentForm'}).vm.$emit('start', ORDER)
        await flushPromises()

        expect(agent.startQuestionAgent).not.toHaveBeenCalled()
        expect(router.push).not.toHaveBeenCalled()
    })
})
