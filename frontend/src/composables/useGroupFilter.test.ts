/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {defineComponent, nextTick, ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {useGroupFilter, type GroupFilter, type ReachedThroughGroups} from './useGroupFilter'

const api = vi.hoisted(() => ({federationGroups: {overview: vi.fn(), detail: vi.fn()}}))
vi.mock('@/api', () => api)

async function filterOver(items: ReturnType<typeof ref<ReachedThroughGroups[]>>, enabled = ref(true)) {
    let filter: GroupFilter | undefined
    mount(defineComponent({
        setup() {
            filter = useGroupFilter(() => items.value ?? [], {enabled: () => enabled.value})
            return () => null
        },
    }))
    await flushPromises()
    return filter!
}

/** The group filter of a list keeps its choice reachable and drops it where the list hides shared items. */
describe('useGroupFilter', () => {
    beforeEach(() => {
        api.federationGroups.overview.mockResolvedValue({
            groups: [{uid: 'a', name: 'A'}, {uid: 'b', name: 'B'}], waiting: [],
        })
    })

    it('keeps the chosen group offered once no item comes through it any more', async () => {
        const items = ref<ReachedThroughGroups[]>([{viaGroups: ['a']}, {viaGroups: ['b']}])
        const filter = await filterOver(items)
        filter.chosen.value = 'b'

        items.value = [{viaGroups: ['a']}]

        expect(filter.offered.value.map(group => group.uid)).toEqual(['a', 'b'])
        expect(filter.passes(['a'])).toBe(false)
    })

    it('drops the choice where shared items are no longer shown', async () => {
        const enabled = ref(true)
        const filter = await filterOver(ref<ReachedThroughGroups[]>([{viaGroups: ['a']}]), enabled)
        filter.chosen.value = 'a'

        enabled.value = false
        await nextTick()

        expect(filter.chosen.value).toBeNull()
        expect(filter.passes(null)).toBe(true)
    })
})
