/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import ListView from './ListView.vue'
import NewsList, {type UnifiedNewsItem} from './listview/NewsList.vue'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'

const api = vi.hoisted(() => ({
    news: {listNews: vi.fn(), listFederatedNews: vi.fn(), deleteNews: vi.fn(), recordNewsView: vi.fn()},
    federationGroups: {overview: vi.fn(), detail: vi.fn()},
}))
vi.mock('@/api', () => api)
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true), hasPermission: () => false})}))

function federated(id: number, title: string, viaGroups: string[]) {
    return {
        id, title, contentHtml: '', authorName: 'A', publishedAt: `2026-12-0${id}T10:00:00Z`, commentCount: 0,
        visibilityRole: 'MEMBER', stationName: 'FF Nordstadt', stationId: 'nord', viaGroups,
    }
}

async function list() {
    const view = await mountSuspended(ListView, {shallow: true, global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return view
}

function titles(view: Awaited<ReturnType<typeof list>>) {
    return (view.findComponent(NewsList).props('items') as UnifiedNewsItem[]).map(item => item.title)
}

/** The news list filters a partner's entries by the federation group they came through. */
describe('news ListView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.news.listNews.mockResolvedValue([{
            id: 1, title: 'Eigene', contentHtml: '', authorName: 'B', author: null, publishedAt: '2026-12-01T09:00:00Z',
            commentCount: 0, restricted: false, publicBlog: false, systemEntry: false,
        }, {
            id: 2, title: 'System', contentHtml: '', authorName: 'C', author: null, publishedAt: '2026-12-02T09:00:00Z',
            commentCount: 0, restricted: false, publicBlog: false, systemEntry: true,
        }])
        api.news.listFederatedNews.mockResolvedValue([federated(3, 'Über Nord', ['g-north']), federated(4, 'Direkt', [])])
        api.federationGroups.overview.mockResolvedValue({groups: [{uid: 'g-north', name: 'Kreis Nord'}, {uid: 'g-idle', name: 'Ruhig'}], waiting: []})
    })

    it('offers only the groups some entry came through', async () => {
        const view = await list()

        expect(view.findComponent(GroupFilterChips).props('groups')).toEqual([{uid: 'g-north', name: 'Kreis Nord'}])
        expect(titles(view)).toEqual(['Direkt', 'Über Nord', 'System', 'Eigene'])
    })

    it('shows only the entries of the chosen group, the station\'s own and system entries hidden', async () => {
        const view = await list()

        view.findComponent(GroupFilterChips).vm.$emit('update:modelValue', 'g-north')
        await flushPromises()

        expect(titles(view)).toEqual(['Über Nord'])
    })
})
