/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {TemplateQuestionKind} from '@/api/generated/schema'
import {emptyDraft, type TemplateDraft} from './templateDraft'
import {newQuestion} from './templateQuestions'
import QuestionsPanel from './QuestionsPanel.vue'

function draftAsking(titlePattern: string, ...keys: string[]): TemplateDraft {
    return {
        ...emptyDraft(),
        titlePattern,
        questions: keys.map(key => ({...newQuestion(TemplateQuestionKind.TEXT, []), key, label: `Frage ${key}`})),
    }
}

async function mountPanel(draft: TemplateDraft) {
    return mountSuspended(QuestionsPanel, {
        props: {modelValue: draft, placeholders: []},
        global: {stubs: {QuestionRow: true}},
        attachTo: document.body,
    })
}

/** Questions no text names any more go together, after a confirmation that lists them. */
describe('QuestionsPanel', () => {
    it('offers no removal while every question is named', async () => {
        const panel = await mountPanel(draftAsking('{{ask.ort}}', 'ort'))

        expect(panel.find('[data-testid="template-questions-remove-unused"]').exists()).toBe(false)
    })

    it('lists the questions no text names and removes only those once confirmed', async () => {
        const draft = draftAsking('{{coalesce(ask.ort, station.city)}}', 'ort', 'alt', 'frei')
        const panel = await mountPanel(draft)

        await panel.find('[data-testid="template-questions-remove-unused"]').trigger('click')
        const confirm = panel.findComponent({name: 'ConfirmDeleteModal'})

        await flushPromises()

        expect(confirm.props('modelValue')).toBe(true)
        expect([...document.querySelectorAll('[data-testid="template-questions-unused"] li')].map(item => item.textContent))
            .toEqual(['Frage alt', 'Frage frei'])
        confirm.vm.$emit('confirm')
        await flushPromises()

        expect(draft.questions.map(question => question.key)).toEqual(['ort'])
        panel.unmount()
    })
})
