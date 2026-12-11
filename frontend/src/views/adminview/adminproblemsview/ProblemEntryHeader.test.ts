/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount, type VueWrapper} from '@vue/test-utils'
import {afterEach, describe, expect, it} from 'vitest'
import {menuEntry, openMenu} from '@/test/actionsMenu'
import {ProblemLevel, ProblemState, type StoredProblem} from '@/api/generated/schema'
import ProblemEntryHeader from './ProblemEntryHeader.vue'

function problem(state: ProblemState, level: ProblemLevel = ProblemLevel.ERROR, reopenedCount = 0): StoredProblem {
    return {
        id: 7, fingerprint: 'abc', level, logger: 'dev.chojo.ember.api.ExceptionMapping', message: 'broken',
        exceptionClass: null, exceptionMessage: null, stacktrace: null, distinctMessages: ['broken'], count: 3,
        firstSeen: '2026-11-01T08:00:00Z', lastSeen: '2026-11-01T09:00:00Z', state, stateChangedAt: null,
        reopenedCount,
    }
}

/**
 * The actions on a problem's card: each offered only from the state it starts from, and the beacon
 * never offered for a refusal.
 */
describe('ProblemEntryHeader', () => {
    const mounted: VueWrapper[] = []

    afterEach(() => mounted.splice(0).forEach(wrapper => wrapper.unmount()))

    function header(entry: StoredProblem, canSend = true) {
        const wrapper = mount(ProblemEntryHeader, {props: {entry, expanded: false, canSend}})
        mounted.push(wrapper)
        return wrapper
    }

    function shown(testId: string): boolean {
        return document.body.querySelector(`[data-testid="${testId}"]`) !== null
    }

    async function offered(wrapper: ReturnType<typeof header>) {
        await openMenu(wrapper, 'problem-menu-7')
        return ['resolve', 'mute', 'unmute', 'delete']
            .filter(action => wrapper.find(`[data-testid="problem-${action}-7"]`).exists() || shown(`problem-${action}-7`))
    }

    it('offers resolve, mute and delete on an open problem', async () => {
        expect(await offered(header(problem(ProblemState.OPEN)))).toEqual(['resolve', 'mute', 'delete'])
    })

    it('offers mute but not resolve on a resolved problem', async () => {
        expect(await offered(header(problem(ProblemState.RESOLVED)))).toEqual(['mute', 'delete'])
    })

    it('offers only unmute and delete on a muted problem', async () => {
        expect(await offered(header(problem(ProblemState.MUTED)))).toEqual(['unmute', 'delete'])
    })

    it('says what an action asks for with the problem it is on', async () => {
        const wrapper = header(problem(ProblemState.MUTED))

        await (await menuEntry(wrapper, 'problem-menu-7', 'problem-unmute-7')).trigger('click')

        expect(wrapper.emitted('act')).toEqual([['unmute', 7]])
    })

    it('never offers to send a refusal to the beacon', async () => {
        await openMenu(header(problem(ProblemState.OPEN, ProblemLevel.REFUSAL)), 'problem-menu-7')
        expect(shown('beacon-send-7')).toBe(false)
        mounted.splice(0).forEach(wrapper => wrapper.unmount())

        expect((await menuEntry(header(problem(ProblemState.OPEN, ProblemLevel.ERROR)), 'problem-menu-7', 'beacon-send-7')).exists()).toBe(true)
    })

    it('marks a problem that came back and one that is not open', () => {
        const wrapper = header(problem(ProblemState.RESOLVED, ProblemLevel.WARN, 2))

        expect(wrapper.text()).toContain('2-mal wieder aufgetreten')
        expect(wrapper.find('[data-testid="problem-state-7"]').text()).toBe('Erledigt')
    })
})
