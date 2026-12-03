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
})
