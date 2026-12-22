/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, RouterLinkStub} from '@vue/test-utils'
import type {QuizResultSummary} from '@/api/generated/schema'
import MemberResultList from './MemberResultList.vue'

const api = vi.hoisted(() => ({listResults: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => `${key}${values ? JSON.stringify(values) : ''}`})}))
vi.mock('@/api', () => ({quiz: api}))

const graded: QuizResultSummary = {
    attempt: {
        id: 9, testId: 6, memberId: 40, status: 'GRADED', startedAt: '2026-12-01T10:00:00Z', submittedAt: '2026-12-01T10:30:00Z',
        gradedAt: '2026-12-02T08:00:00Z', gradedBy: 1, totalPoints: 7.5, maxPoints: 10, onPaper: false, backgroundCount: 0, linkBound: false,
    },
    testTitle: 'Grundlehrgang',
    result: {
        theory: 7.5, theoryMax: 10, theoryGraded: true, practical: null, practicalMax: null, total: null, max: null,
        practicalOpen: false, passed: true, offeredEntry: null,
    },
} as QuizResultSummary

async function list(results: QuizResultSummary[]) {
    api.listResults.mockResolvedValue(results)
    const wrapper = mount(MemberResultList, {props: {memberId: 40}, global: {stubs: {NuxtLink: RouterLinkStub}}})
    await flushPromises()
    return wrapper
}

/** A member's results are listed with their points and open into the result; none shows an empty hint. */
describe('MemberResultList', () => {
    it('lists the graded results of the chosen member with points and a link into each', async () => {
        const wrapper = await list([graded])

        expect(api.listResults).toHaveBeenCalledWith(40)
        const row = wrapper.find('[data-testid="quiz-result-row"]')
        expect(row.text()).toContain('Grundlehrgang')
        expect(row.text()).toContain('"total":"7.5","max":"10"')
        expect(row.text()).toContain('75 %')
        expect(wrapper.findComponent(RouterLinkStub).props('to')).toEqual({name: 'quiz-result', params: {attemptId: 9}})
    })

    it('shows an empty hint while nothing is graded', async () => {
        const wrapper = await list([])

        expect(wrapper.find('[data-testid="quiz-results-empty"]').exists()).toBe(true)
    })
})
