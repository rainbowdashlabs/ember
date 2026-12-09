/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {computed, defineComponent, h} from 'vue'
import {provideQuizCatalog} from '@/components/quiz/quizCatalogScope'
import {provideAiEditMark} from '@/components/quiz/aiEditScope'
import ConnectConfigEditor from './ConnectConfigEditor.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import {AiVendor} from '@/api/generated/schema'

const api = vi.hoisted(() => ({connectDistractors: vi.fn()}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({ai: api}))
vi.mock('@/util/aiCredentials', () => credentials)

const pairs = [{left: 'LF', right: 'Löschfahrzeug'}, {left: '', right: ''}]

function editor(config: Record<string, unknown>) {
    return mount(ConnectConfigEditor, {props: {config, questionTitle: 'Ordne zu'}})
}

/** Distractors stand on the side picked and can be suggested by the AI from the filled-in pairs. */
describe('ConnectConfigEditor', () => {
    it('switches the side the distractors stand on', () => {
        const view = editor({pairs, distractors: ['RW']})

        view.findComponent(ToggleSwitch).vm.$emit('update:modelValue', 'LEFT')

        expect(view.emitted('update:config')?.at(-1)).toEqual([{pairs, distractors: ['RW'], distractorSide: 'LEFT'}])
    })

    it('adds the suggested distractors after the ones already there', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.connectDistractors.mockResolvedValue(['ELW'])
        const view = editor({pairs, distractors: ['RW'], distractorSide: 'RIGHT'})

        await view.find('[data-testid="connect-distractors-ai"]').trigger('click')
        await flushPromises()

        expect(api.connectDistractors).toHaveBeenCalledWith({
            provider: AiVendor.CLAUDE, model: null, title: 'Ordne zu', pairs: [pairs[0]],
            distractors: ['RW'], distractorSide: 'RIGHT', count: 2, catalogId: null,
        })
        expect(view.emitted('update:config')?.at(-1)).toEqual([{pairs, distractors: ['RW', 'ELW'], distractorSide: 'RIGHT'}])
    })

    it('sends the catalog of the surrounding page along', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.connectDistractors.mockResolvedValue([])
        const page = defineComponent({
            setup() {
                provideQuizCatalog(computed(() => 12))
                return () => h(ConnectConfigEditor, {config: {pairs, distractors: []}, questionTitle: 'Ordne zu'})
            },
        })
        const view = mount(page)

        await view.find('[data-testid="connect-distractors-ai"]').trigger('click')
        await flushPromises()

        expect(api.connectDistractors).toHaveBeenLastCalledWith(expect.objectContaining({catalogId: 12}))
    })
    it('notes that an AI filled part of the question once it adds distractors', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.connectDistractors.mockResolvedValue(['ELW'])
        const mark = vi.fn()
        const page = defineComponent({
            setup() {
                provideAiEditMark(mark)
                return () => h(ConnectConfigEditor, {config: {pairs, distractors: []}, questionTitle: 'Ordne zu'})
            },
        })
        const view = mount(page)

        await view.find('[data-testid="connect-distractors-ai"]').trigger('click')
        await flushPromises()

        expect(mark).toHaveBeenCalledOnce()
    })
})
