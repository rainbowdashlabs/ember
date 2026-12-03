/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {PaperEntry} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import PaperEntryForm from './PaperEntryForm.vue'
import PaperQuestionBlock from './PaperQuestionBlock.vue'
import PaperWriterPicker from './PaperWriterPicker.vue'

const api = vi.hoisted(() => ({enterPaperSheet: vi.fn()}))
const push = vi.hoisted(() => vi.fn())
vi.mock('@/api', () => ({quiz: api}))
vi.mock('vue-router', () => ({useRouter: () => ({push})}))

function sheet(memberId: number | null): PaperEntry {
    return {
        code: 'K7Q2', testId: 3, testTitle: 'Grundlagen', memberId, memberName: memberId ? 'Anna Weber' : null,
        attemptId: null, voided: false, attempts: [],
        questions: [
            {number: 1, questionId: 11, type: 'TRUE_FALSE', title: 'Wasser leitet Strom', points: 1, hasImage: false,
                printed: {kind: 'trueFalse', correct: true}, key: {kind: 'trueFalse', correct: true}},
            {number: 2, questionId: 12, type: 'FREE_ANSWER', title: 'Was ist ein Verteiler?', points: 2, hasImage: false,
                printed: {kind: 'freeAnswer', answers: [], lines: 3}, key: {kind: 'freeAnswer', answers: [], lines: 3}},
        ],
    }
}

function mounted(memberId: number | null) {
    return shallowMount(PaperEntryForm, {props: {sheet: sheet(memberId), members: []}})
}

/** A sheet is sent once as a whole and opens the attempt it became; a blank one needs its writer. */
describe('PaperEntryForm', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        api.enterPaperSheet.mockResolvedValue({attemptId: 41})
    })

    it('holds back a blank sheet until somebody is chosen as its writer', async () => {
        const wrapper = mounted(null)
        expect(wrapper.findComponent(PrimaryButton).attributes('disabled')).toBeDefined()

        await wrapper.find('form').trigger('submit')
        await flushPromises()
        expect(api.enterPaperSheet).not.toHaveBeenCalled()

        wrapper.findComponent(PaperWriterPicker).vm.$emit('update:modelValue', '5')
        wrapper.findAllComponents(PaperQuestionBlock)[0]?.vm.$emit('update:modelValue', {value: false})
        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(api.enterPaperSheet).toHaveBeenCalledWith('K7Q2', {memberId: 5, answers: {1: {value: false}}})
        expect(push).toHaveBeenCalledWith({name: 'quiz-test-evaluate', params: {id: 3, attemptId: 41}})
    })

    it('sends a named sheet without asking for a writer', async () => {
        const wrapper = mounted(8)
        expect(wrapper.findComponent(PaperWriterPicker).exists()).toBe(false)

        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(api.enterPaperSheet).toHaveBeenCalledWith('K7Q2', {answers: {}})
    })

    it('stays on the form when the sheet is refused', async () => {
        api.enterPaperSheet.mockRejectedValue(new Error('refused'))
        const wrapper = mounted(8)
        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(push).not.toHaveBeenCalled()
        expect(wrapper.findComponent({name: 'FailureAlert'}).exists()).toBe(true)
    })
})
