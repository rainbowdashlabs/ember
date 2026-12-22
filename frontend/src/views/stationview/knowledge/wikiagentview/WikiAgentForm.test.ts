/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import WikiAgentForm from './WikiAgentForm.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({knowledgeBase: {search: vi.fn()}}))

const CONVENTION = {ref: 'wiki:3', title: 'Schreibregeln', stationName: null}

function form(updating: string | null) {
    return mount(WikiAgentForm, {props: {
        folders: [{id: 4, parentId: null, name: 'Ausbildung', level: 'WRITE' as const}],
        initialFolderId: 4,
        updating,
        initialConvention: CONVENTION,
        canSetDefault: false,
        starting: false,
        failure: null,
    }})
}

/** The start dialog needs a topic or documents for a new article and hands on the folder and the convention. */
describe('WikiAgentForm', () => {
    it('starts a new article with the topic, the folder and the preselected convention', async () => {
        const view = form(null)
        expect(view.get('[data-testid="agent-start"]').attributes('disabled')).toBeDefined()

        await view.get('[data-testid="agent-topic"]').setValue('Atemschutz')
        await view.get('[data-testid="wiki-agent-form"]').trigger('submit')

        expect(view.emitted('start')![0]).toEqual([{topic: 'Atemschutz', documents: [], folderId: 4, convention: 'wiki:3', note: null}])
    })

    it('revises an article without a topic and names it instead of a folder', async () => {
        const view = form('Hydranten')

        expect(view.get('[data-testid="wiki-agent-updating"]').text()).toBe('Hydranten')
        expect(view.get('[data-testid="agent-start"]').attributes('disabled')).toBeUndefined()
    })
})
