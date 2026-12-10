/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import LiveQuizHostView from './LiveQuizHostView.vue'

const api = vi.hoisted(() => ({getLiveQuiz: vi.fn(), endLiveQuiz: vi.fn(), liveQuizQrUrl: vi.fn(() => '/qr')}))
const router = vi.hoisted(() => ({push: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {id: 'session-1'}}), useRouter: () => router}))
vi.mock('@/api/liveQuiz', () => api)
vi.mock('@/components/display/AuthImage.vue', () => ({default: {template: '<img/>'}}))

const SESSION = {
    id: 'session-1', code: 'ABC234', joinUrl: 'https://ember.test/live/ABC234', joinAddress: 'https://ember.test/live',
    title: 'Knoten', questionCount: 2, secondsPerQuestion: 30, speedCounts: false,
    state: {participants: [{memberId: 7, name: 'Lena M.'}]},
}

/** The projector shows the code and who joined, asks again every few seconds and stops once the quiz is gone. */
describe('LiveQuizHostView', () => {
    beforeEach(() => {
        vi.useFakeTimers()
    })

    afterEach(() => {
        vi.useRealTimers()
        vi.resetAllMocks()
    })

    it('shows the code, the address and who joined, and asks again', async () => {
        api.getLiveQuiz.mockResolvedValue(SESSION)
        const view = mount(LiveQuizHostView)
        await flushPromises()

        expect(view.find('[data-testid="live-lobby-code"]').text()).toBe('ABC234')
        expect(view.find('[data-testid="live-lobby-url"]').text()).toBe('https://ember.test/live')
        expect(view.find('[data-testid="live-lobby-names"]').text()).toContain('Lena M.')
        await vi.advanceTimersByTimeAsync(3000)

        expect(api.getLiveQuiz).toHaveBeenCalledTimes(2)
        view.unmount()
    })

    it('stops asking once the quiz is gone', async () => {
        api.getLiveQuiz.mockRejectedValue({response: {status: 404}})
        const view = mount(LiveQuizHostView)
        await flushPromises()
        await vi.advanceTimersByTimeAsync(9000)

        expect(view.find('[data-testid="live-host-gone"]').exists()).toBe(true)
        expect(api.getLiveQuiz).toHaveBeenCalledTimes(1)
        view.unmount()
    })

    it('ends the quiz after asking once', async () => {
        api.getLiveQuiz.mockResolvedValue(SESSION)
        api.endLiveQuiz.mockResolvedValue(undefined)
        const view = mount(LiveQuizHostView)
        await flushPromises()

        await view.find('[data-testid="live-host-end"]').trigger('click')
        expect(api.endLiveQuiz).not.toHaveBeenCalled()
        await view.find('[data-testid="live-host-end-yes"]').trigger('click')
        await flushPromises()

        expect(api.endLiveQuiz).toHaveBeenCalledWith('session-1')
        expect(router.push).toHaveBeenCalledWith({name: 'quiz-catalogs'})
        view.unmount()
    })
})
