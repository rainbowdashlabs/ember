/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import type {CombinedResult} from '@/api/generated/schema'
import AttemptResultSummary from './AttemptResultSummary.vue'

function result(overrides: Partial<CombinedResult>): CombinedResult {
    return {
        theory: 18, theoryMax: 20, practical: null, practicalMax: null, total: null, max: null,
        practicalOpen: false, passed: null, offeredEntry: null, theoryGraded: true, practicalExempt: false, ...overrides,
    }
}

/** A row of the attempt list shows the total or that the practice is open, and the verdict once decided. */
describe('AttemptResultSummary', () => {
    it('marks a waived practical part instead of the practice', () => {
        const wrapper = mount(AttemptResultSummary, {props: {result: result({practicalExempt: true, passed: true})}})

        expect(wrapper.find('[data-testid="attempt-practical-waived"]').exists()).toBe(true)
        expect(wrapper.text()).not.toContain('Praxis offen')
        expect(wrapper.find('[data-testid="result-passed"]').exists()).toBe(true)
    })

    it('shows that the practice is still open', () => {
        const wrapper = mount(AttemptResultSummary, {props: {result: result({practicalOpen: true, max: 50})}})

        expect(wrapper.text()).toContain('Praxis offen')
        expect(wrapper.find('[data-testid="result-passed"]').exists()).toBe(false)
    })

    it('shows the total and whether it passed', () => {
        const wrapper = mount(AttemptResultSummary, {
            props: {result: result({practical: 30, practicalMax: 30, total: 48, max: 50, passed: false})},
        })

        expect(wrapper.text()).toContain('Gesamt 48 / 50')
        expect(wrapper.find('[data-testid="result-failed"]').exists()).toBe(true)
    })
    it('shows neither total nor verdict while the theory is not graded', () => {
        const wrapper = mount(AttemptResultSummary, {
            props: {result: result({theoryGraded: false, practical: 30, practicalMax: 30, max: 50})},
        })

        expect(wrapper.text()).not.toContain('Gesamt')
        expect(wrapper.find('[data-testid="result-passed"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="result-failed"]').exists()).toBe(false)
    })

    it('still shows an open practice while the theory is not graded', () => {
        const wrapper = mount(AttemptResultSummary, {props: {result: result({theoryGraded: false, practicalOpen: true, max: 50})}})

        expect(wrapper.text()).toContain('Praxis offen')
    })
})
