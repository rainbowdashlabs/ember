/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import QuestionAiMenu from './QuestionAiMenu.vue'
import {QuizQuestionType} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

afterEach(() => {
    document.body.innerHTML = ''
})

async function entries(type: QuizQuestionType): Promise<string[]> {
    const menu = mount(QuestionAiMenu, {attachTo: document.body, props: {type}})
    await menu.get('[data-testid="question-ai-menu-trigger"]').trigger('click')
    await flushPromises()
    const found = [...document.body.querySelectorAll('[data-testid^="question-ai-"]')]
        .map(entry => entry.getAttribute('data-testid') ?? '')
        .filter(id => id !== 'question-ai-menu-trigger' && id !== 'question-ai-menu')
    menu.unmount()
    return found
}

/** Writing a question again is offered for the types the AI writes; converting for every question. */
describe('QuestionAiMenu', () => {
    it('offers both for a text question and only converting for a picture question', async () => {
        expect(await entries(QuizQuestionType.MULTIPLE_CHOICE)).toEqual(['question-ai-regenerate', 'question-ai-check', 'question-ai-rate', 'question-ai-explain', 'question-ai-convert'])
        expect(await entries(QuizQuestionType.IMAGE_MATCH)).toEqual(['question-ai-convert'])
    })
})
