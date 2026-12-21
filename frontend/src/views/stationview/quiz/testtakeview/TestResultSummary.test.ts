/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import TestResultSummary from './TestResultSummary.vue'

vi.mock('vue-router', () => ({useRouter: () => ({push: vi.fn()})}))

/** A member's handed-in attempt shows the paper badge when its answers were entered from a sheet. */
describe('TestResultSummary', () => {
    it.each([true, false])('shows the paper badge when onPaper is %s', onPaper => {
        const wrapper = shallowMount(TestResultSummary, {props: {testId: 3, onPaper}, global: {renderStubDefaultSlot: true}})

        expect(wrapper.findComponent(PaperAttemptBadge).exists()).toBe(onPaper)
    })

    it('shows the pending hint while the attempt is not graded', () => {
        const wrapper = shallowMount(TestResultSummary, {props: {testId: 3, attemptId: 9, graded: false}, global: {renderStubDefaultSlot: true}})

        expect(wrapper.find('[data-testid="result-pending"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="result-open"]').exists()).toBe(false)
    })

    it('opens the result once the attempt is graded', () => {
        const wrapper = shallowMount(TestResultSummary, {props: {testId: 3, attemptId: 9, graded: true}, global: {renderStubDefaultSlot: true}})

        expect(wrapper.find('[data-testid="result-pending"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="result-open"]').exists()).toBe(true)
    })
})
