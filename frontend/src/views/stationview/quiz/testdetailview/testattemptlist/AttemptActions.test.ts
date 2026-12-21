/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, describe, expect, it, vi} from 'vitest'
import type {QuizTestAttempt} from '@/api/generated/schema'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import AttemptActions from './AttemptActions.vue'

const api = vi.hoisted(() => ({reopenAttempt: vi.fn(), deleteAttempt: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: api}))

const session = vi.hoisted(() => ({manager: true}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => permission !== 'TEST_MANAGER' || session.manager}),
}))

function attempt(status: QuizTestAttempt['status']): QuizTestAttempt {
    return {
        id: 7, testId: 3, memberId: 4, status, startedAt: '2026-03-05T18:00:00Z', submittedAt: null,
        gradedAt: null, gradedBy: null, totalPoints: 0, maxPoints: 10, onPaper: false, backgroundCount: 0, linkBound: false,
    }
}

function actions(status: QuizTestAttempt['status'], onChanged = vi.fn()) {
    return mount(AttemptActions, {
        props: {attempt: attempt(status), memberName: 'Alex', onChanged},
        attachTo: document.body,
    })
}

async function choose(testId: string) {
    const trigger = document.querySelector<HTMLElement>('[data-testid="attempt-actions-7-trigger"]')
    trigger?.click()
    await flushPromises()
    document.querySelector<HTMLElement>(`[data-testid="${testId}"]`)?.click()
    await flushPromises()
}

/** A reviewer opens a handed in attempt again or deletes it, each after a question. */
describe('AttemptActions', () => {
    afterEach(() => {
        document.body.innerHTML = ''
        session.manager = true
    })

    it('offers reopening only to a test manager', async () => {
        session.manager = false
        actions('GRADED')

        document.querySelector<HTMLElement>('[data-testid="attempt-actions-7-trigger"]')?.click()
        await flushPromises()

        expect(document.querySelector('[data-testid="attempt-reopen"]')).toBeNull()
        expect(document.querySelector('[data-testid="attempt-delete"]')).not.toBeNull()
    })

    it('opens a handed in attempt again and reads the attempts anew', async () => {
        api.reopenAttempt.mockResolvedValue(attempt('IN_PROGRESS'))
        const onChanged = vi.fn()
        const view = actions('GRADED', onChanged)

        await choose('attempt-reopen')
        view.findAllComponents(ConfirmDeleteModal)[0]!.vm.$emit('confirm')
        await flushPromises()

        expect(api.reopenAttempt).toHaveBeenCalledWith(7)
        expect(onChanged).toHaveBeenCalled()
    })

    it('deletes an attempt and reads the attempts anew', async () => {
        api.deleteAttempt.mockResolvedValue(undefined)
        const onChanged = vi.fn()
        const view = actions('SUBMITTED', onChanged)

        await choose('attempt-delete')
        view.findAllComponents(ConfirmDeleteModal)[1]!.vm.$emit('confirm')
        await flushPromises()

        expect(api.deleteAttempt).toHaveBeenCalledWith(7)
        expect(onChanged).toHaveBeenCalled()
    })

    it('offers no reopening for an attempt still being written', async () => {
        actions('IN_PROGRESS')

        document.querySelector<HTMLElement>('[data-testid="attempt-actions-7-trigger"]')?.click()
        await flushPromises()

        expect(document.querySelector('[data-testid="attempt-reopen"]')).toBeNull()
        expect(document.querySelector('[data-testid="attempt-delete"]')).not.toBeNull()
    })
})
