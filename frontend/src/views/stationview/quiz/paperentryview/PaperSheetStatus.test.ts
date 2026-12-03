/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {PaperEntry} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import PaperSheetStatus from './PaperSheetStatus.vue'

function sheet(overrides: Partial<PaperEntry>): PaperEntry {
    return {
        code: 'K7Q2', testId: 3, testTitle: 'Grundlagen', memberId: 8, memberName: 'Anna Weber',
        attemptId: null, voided: false, attempts: [], questions: [], ...overrides,
    }
}

/** An entered sheet leads to the grading of its attempt; a voided one leads nowhere. */
describe('PaperSheetStatus', () => {
    it('links an entered sheet to the grading page of its attempt', () => {
        const wrapper = shallowMount(PaperSheetStatus, {props: {sheet: sheet({attemptId: 41})}})

        expect(wrapper.findComponent(PrimaryButton).attributes('to')).toBeDefined()
        expect(wrapper.findComponent(PrimaryButton).vm.$attrs.to)
            .toEqual({name: 'quiz-test-evaluate', params: {id: 3, attemptId: 41}})
    })

    it('links a sheet printed for somebody with an attempt to that attempt', () => {
        const wrapper = shallowMount(PaperSheetStatus, {
            props: {sheet: sheet({attempts: [{memberId: 8, attemptId: 52}]})},
        })

        expect(wrapper.find('[data-testid="paper-sheet-writer-has-attempt"]').exists()).toBe(true)
        expect(wrapper.findComponent(PrimaryButton).vm.$attrs.to)
            .toEqual({name: 'quiz-test-evaluate', params: {id: 3, attemptId: 52}})
    })

    it('shows a voided sheet without a link', () => {
        const wrapper = shallowMount(PaperSheetStatus, {props: {sheet: sheet({voided: true})}})

        expect(wrapper.find('[data-testid="paper-sheet-voided"]').exists()).toBe(true)
        expect(wrapper.findComponent(PrimaryButton).exists()).toBe(false)
    })
})
