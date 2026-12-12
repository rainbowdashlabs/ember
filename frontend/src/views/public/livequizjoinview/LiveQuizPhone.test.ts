/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, describe, expect, it, vi} from 'vitest'
import type {EventStreamHandlers} from '@/util/eventStream'
import LiveQuizPhone from './LiveQuizPhone.vue'
import type {LiveQuizPhoneState} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    liveQuizParticipantStream: vi.fn(() => ({url: '/events', headers: {}})),
    getLiveQuizParticipant: vi.fn(),
    answerLiveQuiz: vi.fn(),
    liveQuestionImageUrl: vi.fn(() => '/image'),
    livePictureUrl: vi.fn(() => '/picture'),
}))
const opened = vi.hoisted(() => ({handlers: [] as EventStreamHandlers[]}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api/publicLiveQuiz', () => api)
vi.mock('@/util/eventStream', () => ({
    openEventStream: (_url: string, _headers: Record<string, string>, handlers: EventStreamHandlers) => {
        opened.handlers.push(handlers)
        return () => undefined
    },
}))
vi.mock('./LiveQuizPhoneInput.vue', () => ({
    default: {emits: ['answer'], template: '<button data-testid="live-phone-input" @click="$emit(\'answer\', \'{&quot;order&quot;:[1,0]}\')"/>'},
}))

const CHOICE = {
    id: 21, title: 'Welcher Knoten hält?', description: 'Für eine Leine am Pfahl.', imageUrl: null, quizQuestionType: 'MULTIPLE_CHOICE',
    config: {options: [{text: 'Mastwurf'}, {text: 'Schotstek'}], multiSelect: false},
}

function state(overrides: Record<string, unknown>): LiveQuizPhoneState {
    return {
        version: 1, phase: 'LOBBY', index: -1, count: 3, secondsPerQuestion: 30, question: null, order: null,
        deadline: null, remainingMillis: null, answered: false, result: null, ...overrides,
    } as LiveQuizPhoneState
}

function phone(initial: Record<string, unknown>) {
    return mount(LiveQuizPhone, {props: {code: 'ABC234', token: 'device', name: 'Lena M.', initial: state(initial)}})
}

afterEach(() => {
    vi.resetAllMocks()
    opened.handlers = []
})

/** A phone waits, answers the open question once, waits for the reveal and shows its own result. */
describe('LiveQuizPhone', () => {
    it('waits in the lobby under its name', () => {
        expect(phone({}).find('[data-testid="live-join-waiting"]').exists()).toBe(true)
    })

    it('answers a single choice with one tap in the order shown', async () => {
        api.answerLiveQuiz.mockResolvedValue(state({version: 3, phase: 'QUESTION', index: 0, question: CHOICE, answered: true, remainingMillis: 20000}))
        const view = phone({phase: 'QUESTION', index: 0, question: CHOICE, order: {indices: [1, 0]}, remainingMillis: 30000})

        expect(view.find('[data-testid="live-phone-description"]').text()).toBe('Für eine Leine am Pfahl.')
        const tiles = view.findAll('[data-testid="live-phone-tile"]')
        expect(tiles.map(tile => tile.text())).toEqual(['ASchotstek', 'BMastwurf'])
        await tiles[1]!.trigger('click')
        await flushPromises()

        expect(api.answerLiveQuiz).toHaveBeenCalledWith('ABC234', 'device', 21, '{"selected":[0]}')
        expect(view.find('[data-testid="live-phone-answered"]').exists()).toBe(true)
    })

    it('marks several answers before sending them where several may be right', async () => {
        api.answerLiveQuiz.mockResolvedValue(state({version: 3, phase: 'QUESTION', question: CHOICE, answered: true}))
        const several = {...CHOICE, config: {...CHOICE.config, multiSelect: true}}
        const view = phone({phase: 'QUESTION', index: 0, question: several})

        const tiles = view.findAll('[data-testid="live-phone-tile"]')
        await tiles[0]!.trigger('click')
        await tiles[1]!.trigger('click')
        expect(api.answerLiveQuiz).not.toHaveBeenCalled()
        await view.find('[data-testid="live-phone-send"]').trigger('click')
        await flushPromises()

        expect(api.answerLiveQuiz).toHaveBeenCalledWith('ABC234', 'device', 21, '{"selected":[0,1]}')
    })

    it('answers true or false with one tap', async () => {
        api.answerLiveQuiz.mockResolvedValue(state({version: 2}))
        const trueFalse = {...CHOICE, quizQuestionType: 'TRUE_FALSE', config: {}}
        const view = phone({phase: 'QUESTION', index: 0, question: trueFalse})

        await view.findAll('[data-testid="live-phone-tile"]')[1]!.trigger('click')
        await flushPromises()

        expect(api.answerLiveQuiz).toHaveBeenCalledWith('ABC234', 'device', 21, '{"value":false}')
    })

    it('answers other types through their usual input', async () => {
        api.answerLiveQuiz.mockResolvedValue(state({version: 2}))
        const ordering = {...CHOICE, quizQuestionType: 'ORDERING', config: {items: ['a', 'b']}}
        const view = phone({phase: 'QUESTION', index: 0, question: ordering})

        expect(view.find('[data-testid="live-phone-tiles"]').exists()).toBe(false)
        await view.find('[data-testid="live-phone-input"]').trigger('click')
        await flushPromises()

        expect(api.answerLiveQuiz).toHaveBeenCalledWith('ABC234', 'device', 21, '{"order":[1,0]}')
    })

    it('asks for the state again when an answer comes too late', async () => {
        api.answerLiveQuiz.mockRejectedValue({response: {status: 409}})
        api.getLiveQuizParticipant.mockResolvedValue({state: state({version: 9, phase: 'REVEAL', question: CHOICE,
            result: {share: null, gained: 0, total: 0, place: 2, of: 2}})})
        const view = phone({phase: 'QUESTION', index: 0, question: CHOICE})

        await view.findAll('[data-testid="live-phone-tile"]')[0]!.trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="live-phone-outcome"]').attributes('data-outcome')).toBe('silent')
    })

    it('follows the stream to its own result and to the final place', async () => {
        const view = phone({phase: 'QUESTION', index: 0, question: CHOICE})

        opened.handlers[0]!.onEvent('state', JSON.stringify(state({version: 4, phase: 'REVEAL', question: CHOICE,
            result: {share: 1, gained: 1250, total: 1250, place: 1, of: 2}})))
        await flushPromises()
        expect(view.find('[data-testid="live-phone-outcome"]').attributes('data-outcome')).toBe('right')
        expect(view.find('[data-testid="live-phone-gained"]').text()).toBe('+1250')

        opened.handlers[0]!.onEvent('state', JSON.stringify(state({version: 6, phase: 'FINISHED', question: CHOICE,
            result: {share: 0.5, gained: 500, total: 1750, place: 1, of: 2}})))
        await flushPromises()
        expect(view.find('[data-testid="live-phone-outcome"]').exists()).toBe(false)
        expect(view.find('[data-testid="live-phone-place"]').exists()).toBe(true)

        opened.handlers[0]!.onEvent('ended', 'ok')
        await flushPromises()
        expect(view.find('[data-testid="live-phone-ended"]').exists()).toBe(true)
        expect(view.find('[data-testid="live-phone-place"]').exists()).toBe(true)
    })
})
