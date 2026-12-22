/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {CombinedResult} from '@/api/generated/schema'
import PracticalResultBlock from './PracticalResultBlock.vue'

const api = vi.hoisted(() => ({getAttemptPractical: vi.fn(), takeOverPractical: vi.fn()}))
const granted = vi.hoisted(() => ({permissions: [] as string[]}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => granted.permissions.includes(permission)}),
}))

function result(overrides: Partial<CombinedResult>): CombinedResult {
    return {
        theory: 18, theoryMax: 20, practical: null, practicalMax: null, total: null, max: null,
        practicalOpen: false, passed: null, offeredEntry: null, theoryGraded: true, practicalExempt: false, ...overrides,
    }
}

async function mounted() {
    const wrapper = mount(PracticalResultBlock, {props: {attemptId: 41}})
    await flushPromises()
    return wrapper
}

/** The grading page shows both parts, the total and the verdict, and lets a reviewer count a run result in. */
describe('PracticalResultBlock', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        granted.permissions = ['TEST_RESULT_READ']
        api.takeOverPractical.mockResolvedValue(undefined)
    })

    it('shows the practice as open with no verdict yet', async () => {
        api.getAttemptPractical.mockResolvedValue(result({practicalOpen: true, max: 50}))
        const wrapper = await mounted()

        const text = wrapper.text()
        expect(text).toContain('18 / 20')
        expect(text).toContain('Offen')
        expect(text).toContain('offen, von 50')
        expect(wrapper.find('[data-testid="result-passed"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="result-failed"]').exists()).toBe(false)
    })

    it.each([
        {passed: true, shown: 'result-passed'},
        {passed: false, shown: 'result-failed'},
    ])('shows the total and the verdict once the practice is done: passed $passed', async ({passed, shown}) => {
        api.getAttemptPractical.mockResolvedValue(result({practical: 25.5, practicalMax: 30, total: 43.5, max: 50, passed}))
        const wrapper = await mounted()

        expect(wrapper.text()).toContain('25.5 / 30')
        expect(wrapper.text()).toContain('43.5 / 50')
        expect(wrapper.find(`[data-testid="${shown}"]`).exists()).toBe(true)
    })

    it('shows the practice but no total or verdict while the theory is not graded', async () => {
        api.getAttemptPractical.mockResolvedValue(result({theoryGraded: false, practical: 25, practicalMax: 30, max: 50}))
        const wrapper = await mounted()

        expect(wrapper.text()).toContain('25 / 30')
        expect(wrapper.find('[data-testid="theory-ungraded"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="result-passed"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="result-failed"]').exists()).toBe(false)
    })

    it('reads the result again once the attempt is graded on the page', async () => {
        api.getAttemptPractical.mockResolvedValue(result({practicalOpen: true, max: 50}))
        const wrapper = mount(PracticalResultBlock, {props: {attemptId: 41, refreshKey: false}})
        await flushPromises()
        await wrapper.setProps({refreshKey: true})
        await flushPromises()

        expect(api.getAttemptPractical).toHaveBeenCalledTimes(2)
    })

    it('shows nothing for a test without a practical part or threshold', async () => {
        api.getAttemptPractical.mockResolvedValue(result({}))
        const wrapper = await mounted()

        expect(wrapper.find('[data-testid="practical-result"]').exists()).toBe(false)
    })

    it('shows only the theory verdict for a test with a threshold and no practical part', async () => {
        api.getAttemptPractical.mockResolvedValue(result({passed: true}))
        const wrapper = await mounted()

        expect(wrapper.find('[data-testid="result-passed"]').exists()).toBe(true)
        expect(wrapper.text()).not.toContain('Praxis')
    })

    it('offers the run result only to reviewers', async () => {
        api.getAttemptPractical.mockResolvedValue(result({practicalOpen: true, max: 50, offeredEntry: 7}))
        const reader = await mounted()
        expect(reader.find('[data-testid="practical-offer"]').exists()).toBe(false)

        granted.permissions = ['TEST_RESULT_READ', 'TEST_REVIEW']
        const reviewer = await mounted()
        expect(reviewer.find('[data-testid="practical-offer"]').exists()).toBe(true)
    })

    it('counts the offered run result in and reads the result again', async () => {
        granted.permissions = ['TEST_REVIEW']
        api.getAttemptPractical
            .mockResolvedValueOnce(result({practicalOpen: true, max: 50, offeredEntry: 7}))
            .mockResolvedValue(result({practical: 30, practicalMax: 30, total: 48, max: 50, passed: true}))
        const wrapper = await mounted()

        await wrapper.find('[data-testid="practical-offer"] button').trigger('click')
        await flushPromises()

        expect(api.takeOverPractical).toHaveBeenCalledWith(41, 7)
        expect(api.getAttemptPractical).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[data-testid="practical-offer"]').exists()).toBe(false)
        expect(wrapper.text()).toContain('48 / 50')
    })
})
