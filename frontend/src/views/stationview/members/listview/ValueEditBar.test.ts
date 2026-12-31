/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {nextTick, ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import ValueEditBar from './ValueEditBar.vue'
import type {MemberListConfig} from './useMemberListConfig'

type LeaveGuard = (to: string) => boolean

const router = vi.hoisted(() => ({guard: (() => true) as (to: string) => boolean}))
vi.mock('vue-router', async original => ({
    ...await original<typeof import('vue-router')>(),
    onBeforeRouteLeave: (guard: LeaveGuard) => { router.guard = guard },
}))

function editing(changedValues: number) {
    return {
        active: ref(true), saving: ref(false), failure: ref(null), dirty: ref(changedValues > 0),
        changedValues: ref(changedValues), changedMembers: ref(changedValues),
        turnedAway: ref([] as {key: string, memberId: number, fieldName: string, reason: string}[]),
        ticked: ref(new Set<number>()), tickedWriting: () => [],
        save: vi.fn(), stop: vi.fn(), discard: vi.fn(),
    }
}

async function bar(state: ReturnType<typeof editing>, showsWritableColumn = true) {
    const showWritableColumns = vi.fn()
    const config = {
        editing: state, members: ref([{id: 7, name: 'Tim Berger'}]), showsWritableColumn: ref(showsWritableColumn),
        showWritableColumns, writableTabFields: ref([]),
    } as unknown as MemberListConfig
    return {wrapper: await mountSuspended(ValueEditBar, {props: {config}}), showWritableColumns}
}

describe('ValueEditBar', () => {
    beforeEach(() => { router.guard = () => true })

    it('saves only where something changed and is left only where nothing is', async () => {
        const untouched = await bar(editing(0))
        expect(untouched.wrapper.get('[data-testid="value-edit-save"]').attributes('disabled')).toBeDefined()
        expect(untouched.wrapper.find('[data-testid="value-edit-done"]').exists()).toBe(true)

        const state = editing(2)
        const changed = await bar(state)
        expect(changed.wrapper.find('[data-testid="value-edit-done"]').exists()).toBe(false)
        await changed.wrapper.get('[data-testid="value-edit-save"]').trigger('click')
        expect(state.save).toHaveBeenCalledOnce()
    })

    it('lists every value turned away with whose it is, since its cell may be hidden', async () => {
        const state = editing(1)
        state.turnedAway.value = [{key: '7:1', memberId: 7, fieldName: 'Schuhgröße', reason: 'Passt nicht'}]

        const {wrapper} = await bar(state)

        expect(wrapper.get('[data-testid="value-edit-problems"]').text()).toBe('Tim Berger, Schuhgröße: Passt nicht')
    })

    it('offers the writable columns where none shows', async () => {
        const {wrapper, showWritableColumns} = await bar(editing(0), false)

        await wrapper.get('[data-testid="value-edit-show-columns"]').trigger('click')

        expect(showWritableColumns).toHaveBeenCalledOnce()
    })

    it('offers to set one value only once somebody is ticked', async () => {
        const state = editing(0)
        const {wrapper} = await bar(state)
        expect(wrapper.find('[data-testid="value-set-open"]').exists()).toBe(false)

        state.ticked.value = new Set([7, 8])
        await nextTick()

        expect(wrapper.get('[data-testid="value-set-open"]').text()).toContain('2')
    })

    it('asks before the page is left with changes', async () => {
        const state = editing(0)
        await bar(state)
        expect(router.guard('/org/news')).toBe(true)

        state.dirty.value = true
        expect(router.guard('/org/news')).toBe(false)
        await nextTick()
        expect(document.body.textContent).toContain('ungespeicherte Werte')
    })
})
