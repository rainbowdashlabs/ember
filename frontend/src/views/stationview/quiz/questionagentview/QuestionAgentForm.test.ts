/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import QuestionAgentForm from './QuestionAgentForm.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({knowledgeBase: {search: vi.fn()}}))

/** The start dialog needs a topic or documents and hands on what the agent is asked for. */
describe('QuestionAgentForm', () => {
    it('starts with the topic, the count, the types left and the catalog difficulty', async () => {
        const form = mount(QuestionAgentForm, {props: {
            catalogDifficulty: {min: 3, max: 6},
            categories: [{id: 7, stationId: '00000000-0000-0000-0000-000000000001', name: 'Technik', description: '', position: 0}],
            starting: false,
            failure: null,
        }})
        expect(form.get('[data-testid="agent-start"]').attributes('disabled')).toBeDefined()

        await form.get('[data-testid="agent-topic"]').setValue('Atemschutz')
        await form.get('[data-testid="agent-type-FREE_ANSWER"]').setValue(false)
        await form.get('[data-testid="agent-category"]').setValue('7')
        await form.get('[data-testid="agent-start-form"]').trigger('submit')

        const [order] = form.emitted('start')![0] as [Record<string, unknown>]
        expect(order).toMatchObject({topic: 'Atemschutz', categoryId: 7, documents: [], count: 10, difficultyMin: 3, difficultyMax: 6, note: null, generalKnowledge: false})
        expect(order.types).not.toContain('FREE_ANSWER')
        expect(order.types).toContain('MULTIPLE_CHOICE')
    })
})
