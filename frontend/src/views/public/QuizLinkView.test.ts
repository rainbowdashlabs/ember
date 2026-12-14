/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import QuizLinkView from './QuizLinkView.vue'

const api = vi.hoisted(() => ({
    getQuizLink: vi.fn(),
    claimQuizLink: vi.fn(),
    getLinkAttempt: vi.fn(),
}))
const storage = vi.hoisted(() => ({values: new Map<string, string>()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {token: 'link'}})}))
vi.mock('@/api/publicQuizLink', () => api)
vi.mock('@/api/storage', () => ({
    getItem: (key: string) => storage.values.get(key) ?? null,
    setItem: (key: string, value: string) => storage.values.set(key, value),
}))
vi.mock('@/views/stationview/quiz/testtakeview/PracticalNoteCallout.vue', () => ({default: {template: '<div/>'}}))
vi.mock('./SharedLinkShell.vue', () => ({default: {template: '<div><slot/></div>'}}))
vi.mock('@/views/stationview/quiz/testtakeview/TestTakeRunner.vue', () => ({
    default: {name: 'TestTakeRunner', props: ['source'], template: '<div data-testid="runner"><slot name="finished" :sheet="null"/></div>'},
}))

function page() {
    return mount(QuizLinkView, {global: {stubs: {Modal: {props: ['modelValue'], template: '<div v-if="modelValue"><slot/></div>'}}}})
}

/** A device picks a name once, confirms it is really theirs and then writes; a reload goes on with the test. */
describe('QuizLinkView', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        storage.values.clear()
    })

    it('lists the names, asks before taking one and keeps the device token', async () => {
        api.getQuizLink.mockResolvedValue({
            title: 'Wissenstest', description: '', timeLimit: null,
            names: [{memberId: 7, name: 'Lena M.', taken: false}, {memberId: 8, name: 'Tom W.', taken: true}],
        })
        api.claimQuizLink.mockResolvedValue({attemptToken: 'device'})
        const view = page()
        await flushPromises()

        const names = view.findAll('[data-testid="quiz-link-name"]')
        expect(names.map(name => name.text())).toEqual(['Lena M.', 'Tom W.quiz.linkTake.taken'])

        await names[0]?.trigger('click')
        expect(api.claimQuizLink).not.toHaveBeenCalled()
        await view.find('[data-testid="quiz-link-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(api.claimQuizLink).toHaveBeenCalledWith('link', 7, false)
        expect(JSON.parse(storage.values.get('quizLink.attempts') ?? '{}')).toEqual({link: 'device'})
        expect(view.find('[data-testid="runner"]').exists()).toBe(true)
    })

    it('takes over a name writing on another device once that is confirmed', async () => {
        api.getQuizLink.mockResolvedValue({
            title: 'Wissenstest', description: '', timeLimit: null,
            names: [{memberId: 8, name: 'Tom W.', taken: true}],
        })
        api.claimQuizLink.mockResolvedValue({attemptToken: 'moved'})
        const view = page()
        await flushPromises()

        await view.find('[data-testid="quiz-link-name"]').trigger('click')
        expect(view.find('[data-testid="quiz-link-take-over"]').exists()).toBe(true)
        await view.find('[data-testid="quiz-link-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(api.claimQuizLink).toHaveBeenCalledWith('link', 8, true)
        expect(view.find('[data-testid="runner"]').exists()).toBe(true)
    })

    it('goes on with the attempt the device holds instead of asking again', async () => {
        storage.values.set('quizLink.attempts', JSON.stringify({link: 'device'}))
        api.getLinkAttempt.mockResolvedValue({})
        const view = page()
        await flushPromises()

        expect(api.getQuizLink).not.toHaveBeenCalled()
        expect(view.find('[data-testid="runner"]').exists()).toBe(true)
    })

    it('keeps the device token after a passing failure and offers to try again', async () => {
        storage.values.set('quizLink.attempts', JSON.stringify({link: 'device'}))
        api.getLinkAttempt.mockRejectedValueOnce({response: {status: 503}}).mockResolvedValue({})
        const view = page()
        await flushPromises()

        expect(JSON.parse(storage.values.get('quizLink.attempts') ?? '{}')).toEqual({link: 'device'})
        await view.find('[data-testid="quiz-link-retry"]').trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="runner"]').exists()).toBe(true)
    })

    it('reloads the names after a pick is refused', async () => {
        api.getQuizLink.mockResolvedValue({
            title: 'Wissenstest', description: '', timeLimit: null, names: [{memberId: 7, name: 'Lena M.', taken: false}],
        })
        api.claimQuizLink.mockRejectedValue({response: {status: 409}})
        const view = page()
        await flushPromises()

        await view.find('[data-testid="quiz-link-name"]').trigger('click')
        await view.find('[data-testid="quiz-link-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(api.getQuizLink).toHaveBeenCalledTimes(2)
    })

    it('forgets an attempt token that no longer leads anywhere and shows the names', async () => {
        storage.values.set('quizLink.attempts', JSON.stringify({link: 'gone'}))
        api.getLinkAttempt.mockRejectedValue({response: {status: 404}})
        api.getQuizLink.mockResolvedValue({title: 'Wissenstest', description: '', timeLimit: null, names: []})
        const view = page()
        await flushPromises()

        expect(JSON.parse(storage.values.get('quizLink.attempts') ?? '{}')).toEqual({})
        expect(view.find('[data-testid="runner"]').exists()).toBe(false)
    })

    it('lets a device that handed in pick another name', async () => {
        storage.values.set('quizLink.attempts', JSON.stringify({link: 'device'}))
        api.getLinkAttempt.mockResolvedValue({})
        api.getQuizLink.mockResolvedValue({title: 'Wissenstest', description: '', timeLimit: null, names: []})
        const view = page()
        await flushPromises()

        await view.find('[data-testid="quiz-link-pick-another"]').trigger('click')
        await flushPromises()

        expect(JSON.parse(storage.values.get('quizLink.attempts') ?? '{}')).toEqual({})
        expect(view.find('[data-testid="runner"]').exists()).toBe(false)
        expect(api.getQuizLink).toHaveBeenCalled()
    })
})
