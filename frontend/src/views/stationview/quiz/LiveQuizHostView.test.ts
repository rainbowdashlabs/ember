/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, describe, expect, it, vi} from 'vitest'
import type {EventStreamHandlers} from '@/util/eventStream'
import LiveQuizHostView from './LiveQuizHostView.vue'

const api = vi.hoisted(() => ({
    getLiveQuiz: vi.fn(), endLiveQuiz: vi.fn(), goOnLiveQuiz: vi.fn(), revealLiveQuiz: vi.fn(),
    liveQuizQrUrl: vi.fn(() => '/qr'), liveQuizStream: vi.fn(() => ({url: '/events', headers: {}})),
}))
const router = vi.hoisted(() => ({push: vi.fn()}))
const opened = vi.hoisted(() => ({handlers: [] as EventStreamHandlers[]}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {id: 'session-1'}}), useRouter: () => router}))
vi.mock('@/api/liveQuiz', () => api)
vi.mock('@/api/quiz', () => ({questionImageUrl: () => '/image'}))
vi.mock('@/components/display/AuthImage.vue', () => ({default: {template: '<img/>'}}))
vi.mock('./catalogdetailview/ReadonlyQuestionAnswers.vue', () => ({default: {template: '<div data-testid="readonly-answers"/>'}}))
vi.mock('@/components/quiz/QuestionExplanation.vue', () => ({default: {template: '<div/>'}}))
vi.mock('@/util/eventStream', () => ({
    openEventStream: (_url: string, _headers: Record<string, string>, handlers: EventStreamHandlers) => {
        opened.handlers.push(handlers)
        return () => undefined
    },
}))

const QUESTION = {
    id: 21, title: 'Welcher Knoten hält?', description: '', imageUrl: null, quizQuestionType: 'MULTIPLE_CHOICE',
    config: {options: [{text: 'Mastwurf', correct: true}, {text: 'Schotstek', correct: false}]}, explanation: '',
}
const STANDINGS = [
    {memberId: 7, name: 'Lena M.', total: 1250, gained: 1250, place: 1},
    {memberId: 8, name: 'Tom W.', total: 0, gained: 0, place: 2},
]

function state(overrides: Record<string, unknown>) {
    return {
        version: 1, phase: 'LOBBY', index: -1, count: 2, secondsPerQuestion: 30, question: null, order: null,
        deadline: null, remainingMillis: null, answered: 0,
        participants: [{memberId: 7, name: 'Lena M.'}, {memberId: 8, name: 'Tom W.'}],
        reveal: null, ranking: [], ...overrides,
    }
}

function session(overrides: Record<string, unknown> = {}) {
    return {
        id: 'session-1', code: 'ABC234', joinUrl: 'https://ember.test/live/ABC234', joinAddress: 'https://ember.test/live',
        title: 'Knoten', questionCount: 2, secondsPerQuestion: 30, speedCounts: false, state: state(overrides),
    }
}

async function page() {
    const view = mount(LiveQuizHostView)
    await flushPromises()
    return view
}

afterEach(() => {
    vi.resetAllMocks()
    opened.handlers = []
})

/** The projector follows the quiz through its stream and offers the host the next step of each phase. */
describe('LiveQuizHostView', () => {
    it('shows the lobby and starts the quiz', async () => {
        api.getLiveQuiz.mockResolvedValue(session())
        api.goOnLiveQuiz.mockResolvedValue(state({version: 2, phase: 'QUESTION', index: 0, question: QUESTION, remainingMillis: 30000}))
        const view = await page()

        expect(view.find('[data-testid="live-lobby-code"]').text()).toBe('ABC234')
        expect(view.find('[data-testid="live-lobby-names"]').text()).toContain('Lena M.')
        await view.find('[data-testid="live-host-go-on"]').trigger('click')
        await flushPromises()

        expect(api.goOnLiveQuiz).toHaveBeenCalledWith('session-1')
        expect(view.find('[data-testid="live-question"]').exists()).toBe(true)
    })

    it('shows an open question without its solution and reveals it on request', async () => {
        api.getLiveQuiz.mockResolvedValue(session({phase: 'QUESTION', index: 0, question: QUESTION, remainingMillis: 30000, answered: 1}))
        api.revealLiveQuiz.mockResolvedValue(state({version: 2, phase: 'REVEAL', index: 0, question: QUESTION}))
        const view = await page()

        expect(view.findAll('[data-testid="live-tile"]').map(tile => tile.text())).toEqual(['AMastwurf', 'BSchotstek'])
        expect(view.find('[data-testid="live-tile-right"]').exists()).toBe(false)
        expect(view.find('[data-testid="live-countdown-seconds"]').text()).toBe('30')
        await view.find('[data-testid="live-host-reveal"]').trigger('click')
        await flushPromises()

        expect(api.revealLiveQuiz).toHaveBeenCalledWith('session-1')
    })

    it('follows the stream to the reveal with the right answer, the counts and the top five', async () => {
        api.getLiveQuiz.mockResolvedValue(session())
        const view = await page()

        opened.handlers[0]!.onEvent('state', JSON.stringify(state({
            version: 5, phase: 'REVEAL', index: 1, question: QUESTION, ranking: STANDINGS,
            reveal: {choices: [1, 1], right: 1, partly: 0, wrong: 1, silent: 0},
        })))
        await flushPromises()

        expect(view.findAll('[data-testid="live-tile-count"]').map(count => count.text())).toEqual(['1', '1'])
        expect(view.findAll('[data-testid="live-tile-right"]')).toHaveLength(1)
        expect(view.findAll('[data-testid="live-ranking-row"]')).toHaveLength(2)
        expect(view.find('[data-testid="live-host-go-on"]').text()).toBe('quiz.live.host.result')
    })

    it('shows answers without tiles from the solution of the question', async () => {
        const ordering = {...QUESTION, quizQuestionType: 'ORDERING', config: {items: ['a', 'b']}}
        api.getLiveQuiz.mockResolvedValue(session({phase: 'REVEAL', index: 0, question: ordering, ranking: STANDINGS,
            reveal: {choices: [], right: 0, partly: 0, wrong: 0, silent: 2}}))
        const view = await page()

        expect(view.find('[data-testid="readonly-answers"]').exists()).toBe(true)
        expect(view.find('[data-testid="live-tiles"]').exists()).toBe(false)
    })

    it('ends on a podium with the whole ranking', async () => {
        api.getLiveQuiz.mockResolvedValue(session({phase: 'FINISHED', index: 1, question: QUESTION, ranking: STANDINGS}))
        const view = await page()

        expect(view.findAll('[data-testid="live-podium-step"]').map(step => step.text())).toEqual([
            expect.stringContaining('Tom W.'), expect.stringContaining('Lena M.'),
        ])
        expect(view.find('[data-testid="live-host-go-on"]').exists()).toBe(false)
    })

    it('shows that the quiz is gone, when the server no longer knows it or the stream ends', async () => {
        api.getLiveQuiz.mockRejectedValue({response: {status: 404}})
        expect((await page()).find('[data-testid="live-host-gone"]').exists()).toBe(true)

        api.getLiveQuiz.mockResolvedValue(session())
        const view = await page()
        opened.handlers.at(-1)!.onEvent('ended', 'ok')
        await flushPromises()
        expect(view.find('[data-testid="live-host-gone"]').exists()).toBe(true)
    })

    it('lets two who share first place both stand on the highest step', async () => {
        const tied = [{...STANDINGS[0]!, place: 1}, {...STANDINGS[1]!, total: 1250, place: 1}]
        api.getLiveQuiz.mockResolvedValue(session({phase: 'FINISHED', index: 1, question: QUESTION, ranking: tied}))
        const view = await page()

        const steps = view.findAll('[data-testid="live-podium-step"] div')
        expect(steps.map(step => step.classes()).every(classes => classes.includes('h-56'))).toBe(true)
    })

    it('shows that the quiz cannot be hosted any more when the stream is refused', async () => {
        api.getLiveQuiz.mockResolvedValue(session())
        const view = await page()

        opened.handlers[0]!.onClose(403)
        await flushPromises()

        expect(view.find('[data-testid="live-host-refused"]').exists()).toBe(true)
    })

    it('ends the quiz after asking once', async () => {
        api.getLiveQuiz.mockResolvedValue(session())
        api.endLiveQuiz.mockResolvedValue(undefined)
        const view = await page()

        await view.find('[data-testid="live-host-end"]').trigger('click')
        expect(api.endLiveQuiz).not.toHaveBeenCalled()
        await view.find('[data-testid="live-host-end-yes"]').trigger('click')
        await flushPromises()

        expect(api.endLiveQuiz).toHaveBeenCalledWith('session-1')
        expect(router.push).toHaveBeenCalledWith({name: 'quiz-catalogs'})
    })
})
