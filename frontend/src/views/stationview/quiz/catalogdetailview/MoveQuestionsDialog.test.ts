/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, type VueWrapper} from '@vue/test-utils'
import MoveQuestionsDialog from './MoveQuestionsDialog.vue'
import type {QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({listCatalogs: vi.fn(), moveQuestions: vi.fn(), copyQuestions: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: api}))

const questions = [{id: 7, title: 'Frage 7'}, {id: 8, title: 'Frage 8'}] as unknown as QuizQuestion[]

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
    document.body.innerHTML = ''
})

async function open(mode: 'move' | 'copy') {
    api.listCatalogs.mockResolvedValue({catalogs: [{id: 2, name: 'Hier'}, {id: 3, name: 'Dort'}], sharedCatalogs: []})
    view = mount(MoveQuestionsDialog, {attachTo: document.body, props: {show: false, mode, catalogId: 2, questions}})
    await view.setProps({show: true})
    await flushPromises()
    const select = document.body.querySelector<HTMLSelectElement>('select[data-testid="move-target"], [data-testid="move-target"] select')!
    expect([...select.options].map(option => option.textContent?.trim())).not.toContain('Hier')
    select.value = '3'
    select.dispatchEvent(new Event('change'))
    await flushPromises()
    document.body.querySelector<HTMLElement>('[data-testid="move-start"]')!.click()
    await flushPromises()
}

/** The selection goes to another own catalog; questions an active test draws from are named with the test. */
describe('MoveQuestionsDialog', () => {
    it('moves into the chosen catalog and names the questions that stayed', async () => {
        api.moveQuestions.mockResolvedValue({moved: 1, held: [{questionId: 8, title: 'Frage 8', tests: ['Grundtest']}]})

        await open('move')

        expect(api.moveQuestions).toHaveBeenCalledWith(2, {questionIds: [7, 8], targetCatalogId: 3})
        expect(document.body.querySelector('[data-testid="move-held"]')?.textContent).toContain('Frage 8: Grundtest')
        expect(view!.emitted('done')).toBeDefined()
    })

    it('copies and closes when nothing stayed', async () => {
        api.copyQuestions.mockResolvedValue({copied: 2})

        await open('copy')

        expect(api.copyQuestions).toHaveBeenCalledWith(2, {questionIds: [7, 8], targetCatalogId: 3})
        expect(view!.emitted('update:show')?.at(-1)).toEqual([false])
    })
})
