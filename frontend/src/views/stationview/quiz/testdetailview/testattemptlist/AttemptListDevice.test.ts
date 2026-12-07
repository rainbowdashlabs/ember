/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import type {QuizTestAttempt} from '@/api/generated/schema'
import AttemptListGroup from './AttemptListGroup.vue'

const api = vi.hoisted(() => ({releaseLinkAttempt: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => values ? `${key}:${JSON.stringify(values)}` : key})}))
vi.mock('@/api', () => ({quiz: api}))

function running(id: number, linkBound: boolean, backgroundCount: number): QuizTestAttempt {
    return {
        id, testId: 3, memberId: id, status: 'IN_PROGRESS', startedAt: '2026-03-05T18:00:00Z', submittedAt: null,
        gradedAt: null, gradedBy: null, totalPoints: 0, maxPoints: 10, onPaper: false, backgroundCount, linkBound,
    }
}

function list(canRelease: boolean) {
    return mount(AttemptListGroup, {
        props: {
            title: 'Offen', testId: 3, attempts: [running(1, true, 2), running(2, false, 0)], members: [],
            graded: false, isMobile: false, canRelease,
        },
        global: {stubs: {RowLink: {template: '<div><slot/></div>'}}},
    })
}

/** An attempt running on a device by link can be freed from it, and every digital attempt shows its background count. */
describe('AttemptListGroup devices', () => {
    it('frees an attempt from its device and drops the mark', async () => {
        api.releaseLinkAttempt.mockResolvedValue(undefined)
        const view = list(true)

        expect(view.findAll('[data-testid="attempt-on-device"]')).toHaveLength(1)
        await view.find('[data-testid="attempt-release"]').trigger('click')
        expect(api.releaseLinkAttempt).not.toHaveBeenCalled()
        await view.find('[data-testid="attempt-release"]').trigger('click')
        await flushPromises()

        expect(api.releaseLinkAttempt).toHaveBeenCalledWith(3, 1)
        expect(view.findAll('[data-testid="attempt-on-device"]')).toHaveLength(0)
    })

    it('keeps the mark and shows the failure when freeing does not go through', async () => {
        api.releaseLinkAttempt.mockRejectedValue(new Error('offline'))
        const view = list(true)

        await view.find('[data-testid="attempt-release"]').trigger('click')
        await view.find('[data-testid="attempt-release"]').trigger('click')
        await flushPromises()

        expect(view.findAll('[data-testid="attempt-on-device"]')).toHaveLength(1)
        expect(view.findComponent({name: 'FailureAlert'}).props('failure')).not.toBeNull()
    })

    it('offers no release to somebody who may not free attempts', () => {
        expect(list(false).find('[data-testid="attempt-release"]').exists()).toBe(false)
    })

    it('shows the background count from once on', () => {
        const counts = list(false).findAll('[data-testid="background-count-badge"]').map(badge => badge.text())

        expect(counts).toHaveLength(1)
        expect(counts[0]).toContain('"count":2')
    })
})
