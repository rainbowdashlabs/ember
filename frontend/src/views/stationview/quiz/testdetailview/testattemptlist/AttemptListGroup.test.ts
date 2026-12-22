/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {QuizTestAttempt} from '@/api/generated/schema'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import AttemptResultSummary from './AttemptResultSummary.vue'
import AttemptListGroup from './AttemptListGroup.vue'

function attempt(id: number, onPaper: boolean): QuizTestAttempt {
    return {
        id, testId: 3, memberId: id, status: 'SUBMITTED', startedAt: '2026-03-05T18:00:00Z',
        submittedAt: '2026-03-05T18:24:00Z', gradedAt: null, gradedBy: null, totalPoints: 0, maxPoints: 10, onPaper,
        backgroundCount: 0, linkBound: false,
    }
}

/** Attempts entered from a paper sheet carry the paper badge, the others do not. */
describe('AttemptListGroup', () => {
    it.each([false, true])('marks paper attempts with isMobile %s', isMobile => {
        const wrapper = shallowMount(AttemptListGroup, {
            props: {title: 'Offen', testId: 3, attempts: [attempt(1, true), attempt(2, false)], members: [], graded: false, isMobile},
            global: {renderStubDefaultSlot: true},
        })

        expect(wrapper.findAllComponents(PaperAttemptBadge)).toHaveLength(1)
    })
    it.each([false, true])('shows the combined result of the attempts that have one with isMobile %s', isMobile => {
        const result = {
            theory: 8, theoryMax: 10, practical: null, practicalMax: null, total: null, max: 30,
            practicalOpen: true, passed: null, offeredEntry: null, theoryGraded: false, practicalExempt: false,
        }
        const wrapper = shallowMount(AttemptListGroup, {
            props: {
                title: 'Offen', testId: 3, attempts: [attempt(1, false), attempt(2, false)], members: [], graded: false, isMobile,
                resultOf: (attemptId: number) => attemptId === 2 ? result : null,
            },
            global: {renderStubDefaultSlot: true},
        })

        expect(wrapper.findAllComponents(AttemptResultSummary)).toHaveLength(1)
    })
})
