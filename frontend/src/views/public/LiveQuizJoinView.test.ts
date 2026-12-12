/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import LiveQuizJoinView from './LiveQuizJoinView.vue'

const api = vi.hoisted(() => ({
    getLiveQuizJoin: vi.fn(),
    joinLiveQuiz: vi.fn(),
    getLiveQuizParticipant: vi.fn(),
}))
const storage = vi.hoisted(() => ({values: new Map<string, string>()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {code: 'abc234'}})}))
vi.mock('@/api/publicLiveQuiz', () => api)
vi.mock('@/api/storage', () => ({
    getItem: (key: string) => storage.values.get(key) ?? null,
    setItem: (key: string, value: string) => storage.values.set(key, value),
}))
vi.mock('./SharedLinkShell.vue', () => ({default: {template: '<div><slot/></div>'}}))
vi.mock('./livequizjoinview/LiveQuizPhone.vue', () => ({default: {props: ['name'], template: '<div data-testid="live-join-waiting">{{ name }}</div>'}}))

const NAMES = {
    title: 'Knoten',
    names: [{memberId: 7, name: 'Lena M.', joined: false}, {memberId: 8, name: 'Tom W.', joined: true}],
}

function page() {
    return mount(LiveQuizJoinView, {global: {stubs: {Modal: {props: ['modelValue'], template: '<div v-if="modelValue"><slot/></div>'}}}})
}

function held(): Record<string, string> {
    return JSON.parse(storage.values.get('liveQuiz.participants') ?? '{}') as Record<string, string>
}

/** A phone picks a name once, confirms it is really theirs and waits; a reload rejoins. */
describe('LiveQuizJoinView', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        storage.values.clear()
    })

    it('lists the names, asks before joining and keeps the token under the code', async () => {
        api.getLiveQuizJoin.mockResolvedValue(NAMES)
        api.joinLiveQuiz.mockResolvedValue({participantToken: 'device'})
        api.getLiveQuizParticipant.mockResolvedValue({title: 'Knoten', name: 'Lena M.'})
        const view = page()
        await flushPromises()

        const names = view.findAll('[data-testid="live-join-name"]')
        expect(names.map(name => name.text())).toEqual(['Lena M.', 'Tom W.quiz.live.join.taken'])
        expect(names[1]?.attributes('disabled')).toBeDefined()
        expect(api.getLiveQuizJoin).toHaveBeenCalledWith('ABC234')

        await names[0]?.trigger('click')
        expect(api.joinLiveQuiz).not.toHaveBeenCalled()
        await view.find('[data-testid="live-join-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(api.joinLiveQuiz).toHaveBeenCalledWith('ABC234', 7)
        expect(held()).toEqual({ABC234: 'device'})
        expect(view.find('[data-testid="live-join-waiting"]').exists()).toBe(true)
    })

    it('narrows the names to the search', async () => {
        api.getLiveQuizJoin.mockResolvedValue(NAMES)
        const view = page()
        await flushPromises()

        await view.find('[data-testid="live-join-filter"] input').setValue('tom')

        expect(view.findAll('[data-testid="live-join-name"]').map(name => name.text())).toEqual(['Tom W.quiz.live.join.taken'])
    })

    it('rejoins with the token the phone holds instead of asking again', async () => {
        storage.values.set('liveQuiz.participants', JSON.stringify({ABC234: 'device'}))
        api.getLiveQuizParticipant.mockResolvedValue({title: 'Knoten', name: 'Lena M.'})
        const view = page()
        await flushPromises()

        expect(api.getLiveQuizJoin).not.toHaveBeenCalled()
        expect(view.find('[data-testid="live-join-waiting"]').exists()).toBe(true)
    })

    it('keeps the token after a passing failure and offers to try again', async () => {
        storage.values.set('liveQuiz.participants', JSON.stringify({ABC234: 'device'}))
        api.getLiveQuizParticipant.mockRejectedValueOnce({response: {status: 503}})
            .mockResolvedValue({title: 'Knoten', name: 'Lena M.'})
        const view = page()
        await flushPromises()

        expect(held()).toEqual({ABC234: 'device'})
        await view.find('[data-testid="live-join-retry"]').trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="live-join-waiting"]').exists()).toBe(true)
    })

    it('forgets a token that no longer leads anywhere and shows the names', async () => {
        storage.values.set('liveQuiz.participants', JSON.stringify({ABC234: 'gone'}))
        api.getLiveQuizParticipant.mockRejectedValue({response: {status: 404}})
        api.getLiveQuizJoin.mockResolvedValue(NAMES)
        const view = page()
        await flushPromises()

        expect(held()).toEqual({})
        expect(view.findAll('[data-testid="live-join-name"]')).toHaveLength(2)
    })

    it('reloads the names after a pick is refused', async () => {
        api.getLiveQuizJoin.mockResolvedValue(NAMES)
        api.joinLiveQuiz.mockRejectedValue({response: {status: 409}})
        const view = page()
        await flushPromises()

        await view.find('[data-testid="live-join-name"]').trigger('click')
        await view.find('[data-testid="live-join-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(api.getLiveQuizJoin).toHaveBeenCalledTimes(2)
    })
})
