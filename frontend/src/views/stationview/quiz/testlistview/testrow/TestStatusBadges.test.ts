/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import {sampleTests} from '@/views/helpcenter/stationview/quiz/fixtures'
import TestStatusBadges from './TestStatusBadges.vue'

/** A member's own attempt entered from a paper sheet carries the paper badge in the test list. */
describe('TestStatusBadges', () => {
    it.each([
        {submitted: true, onPaper: true, shown: true},
        {submitted: true, onPaper: false, shown: false},
        {submitted: false, onPaper: false, shown: false},
    ])('shows the paper badge only on a paper attempt: %o', ({submitted, onPaper, shown}) => {
        const wrapper = shallowMount(TestStatusBadges, {props: {test: sampleTests[0]!, submitted, onPaper}})

        expect(wrapper.findComponent(PaperAttemptBadge).exists()).toBe(shown)
    })
})
