/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import type {QuizTestAttemptQuestion} from '@/api/generated/schema'
import QuestionNumberStrip from './QuestionNumberStrip.vue'

const questions = Array.from({length: 30}, (_, position) =>
    ({id: position + 1, attemptId: 9, questionId: 100 + position, sectionId: null, position})) as QuizTestAttemptQuestion[]

/** The numbers stay in one row, mark the answered ones and scroll the current one into the middle. */
describe('QuestionNumberStrip', () => {
    it('keeps every number in one row and marks the answered ones green', () => {
        const view = mount(QuestionNumberStrip, {props: {questions, currentIndex: 0, answered: new Set([101])}})

        const strip = view.find('[data-testid="question-number-strip"]')
        expect(strip.classes()).toContain('flex-nowrap')
        expect(strip.classes()).toContain('overflow-x-auto')
        expect(view.findAll('button')[1]?.classes()).toContain('bg-success')
    })

    it('marks a question kept for later yellow, even when it is answered', () => {
        const view = mount(QuestionNumberStrip, {
            props: {questions, currentIndex: 0, answered: new Set([101]), marked: new Set([101])},
        })

        expect(view.findAll('button')[1]?.classes()).toContain('bg-info')
        expect(view.findAll('button')[1]?.classes()).not.toContain('bg-success')
    })

    it('scrolls the row sideways to the current number', async () => {
        const scrollTo = vi.fn()
        const view = mount(QuestionNumberStrip, {
            props: {questions, currentIndex: 0, answered: new Set<number>()},
            attachTo: document.body,
        })
        const strip = view.find('[data-testid="question-number-strip"]').element as HTMLElement
        strip.scrollTo = scrollTo

        await view.setProps({currentIndex: 15})
        await flushPromises()

        expect(scrollTo).toHaveBeenCalledWith(expect.objectContaining({behavior: 'smooth'}))
        view.unmount()
    })

    it('opens a question by its number', async () => {
        const view = mount(QuestionNumberStrip, {props: {questions, currentIndex: 0, answered: new Set<number>()}})

        await view.findAll('button')[4]?.trigger('click')

        expect(view.emitted('navigate')?.[0]).toEqual([4])
    })
})
