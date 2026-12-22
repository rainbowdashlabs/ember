/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {StationModule, StationPermission} from '@/api/generated/schema'
import QuestionSectionToolbar from './QuestionSectionToolbar.vue'

const access = vi.hoisted(() => ({permissions: [] as string[], modules: [] as string[]}))
const router = vi.hoisted(() => ({push: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRouter: () => router}))
vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({
        hasPermission: (permission: string) => access.permissions.includes(permission),
        isModuleEnabled: (module: string) => access.modules.includes(module),
    }),
}))

function toolbar(permissions: string[], modules: string[]) {
    access.permissions = permissions
    access.modules = modules
    return mount(QuestionSectionToolbar, {props: {catalogId: 5}})
}

/** The agent is offered to whoever may start it, and only where the wiki it reads runs. */
describe('QuestionSectionToolbar', () => {
    it('offers the agent with its permission and the wiki', async () => {
        const bar = toolbar([StationPermission.AI_AGENT_QUESTIONS], [StationModule.KNOWLEDGE_BASE])

        await bar.get('[data-testid="quiz-agent-open"]').trigger('click')

        expect(router.push).toHaveBeenCalledWith({name: 'quiz-catalog-agent', params: {id: 5}})
    })

    it('leaves the agent out without the wiki or without the permission', () => {
        expect(toolbar([StationPermission.AI_AGENT_QUESTIONS], []).find('[data-testid="quiz-agent-open"]').exists()).toBe(false)
        expect(toolbar([], [StationModule.KNOWLEDGE_BASE]).find('[data-testid="quiz-agent-open"]').exists()).toBe(false)
    })
})
