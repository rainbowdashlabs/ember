/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {QuizTest} from '@/api/generated/schema'
import {sampleTests} from '@/views/helpcenter/stationview/quiz/fixtures'
import TestList from './TestList.vue'
import TestRow from './TestRow.vue'

/** The list hands every row whether the reader's own attempt at it came from paper. */
describe('TestList', () => {
    it('passes the paper mark on per test', () => {
        const wrapper = shallowMount(TestList, {
            props: {
                tests: sampleTests,
                isMobile: false,
                canConfigure: false,
                canReadResults: false,
                submittedFor: () => true,
                onPaperFor: (test: QuizTest) => test.id === sampleTests[1]!.id,
                attemptCountFor: () => 0,
                attemptStartedAtFor: () => null,
                attemptSubmittedAtFor: () => null,
            },
        })

        expect(wrapper.findAllComponents(TestRow).map(row => row.props('onPaper'))).toEqual([false, true, false])
    })
})
