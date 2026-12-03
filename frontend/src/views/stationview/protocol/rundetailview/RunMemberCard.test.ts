/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {RunAttempt, RunMemberWithProgress} from '@/api/generated/schema'
import RunMemberCard from './RunMemberCard.vue'
import RunMemberTestLink from './RunMemberTestLink.vue'

const ENTRY: RunMemberWithProgress = {
    member: {id: 5, runId: 2, memberId: 9, totalScore: 12, completed: false, locked: false, lockedAt: null, lockedBy: null},
    sectionsDone: 1, sectionsTotal: 3, doneSectionIds: [],
}

function mounted(attempt: RunAttempt | null) {
    return shallowMount(RunMemberCard, {
        props: {entry: ENTRY, name: 'Anna Weber', lockedBy: '', sections: [], examinerNames: () => [], canGrade: false, attempt},
        global: {renderStubDefaultSlot: true},
    })
}

/** A member of a run whose entry counts in a quiz attempt leads to the grading of that attempt. */
describe('RunMemberCard', () => {
    it('links to the attempt where there is one', () => {
        const wrapper = mounted({memberId: 9, testId: 3, attemptId: 41})

        expect(wrapper.findComponent(RunMemberTestLink).props('attempt')).toEqual({memberId: 9, testId: 3, attemptId: 41})
    })

    it('shows no link without an attempt', () => {
        expect(mounted(null).findComponent(RunMemberTestLink).exists()).toBe(false)
    })
})
