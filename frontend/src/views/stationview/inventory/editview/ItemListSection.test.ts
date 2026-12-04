/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, shallowMount} from '@vue/test-utils'
import ItemListSection from './ItemListSection.vue'
import InventoryItemList from '../itemtable/InventoryItemList.vue'
import type {InventoryDetail} from '@/api/generated/schema'

const load = vi.hoisted(() => vi.fn())

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))
vi.mock('@/api', () => ({inventory: {markFound: vi.fn()}}))
vi.mock('../itemtable/useItemListData', async () => {
    const {ref, shallowRef} = await import('vue')
    return {
        useItemListData: () => ({
            arts: ref([]),
            containerPathById: ref(new Map()),
            lentItemStationMap: ref(new Map()),
            movementItemMap: ref(new Map()),
            selection: {active: ref(false), selectedIds: shallowRef([])},
            itemTable: {table: {rows: []}},
            load,
        }),
    }
})

function mounted(reloadKey: number) {
    return shallowMount(ItemListSection, {
        props: {detail: {id: 22, homogeneous: false} as InventoryDetail, items: [], members: [], reloadKey},
    })
}

/** The edit page shows its pieces through the same list as the detail page and keeps it current. */
describe('ItemListSection', () => {
    beforeEach(() => load.mockReset())

    it('reads the list data on opening and again after the kinds were written', async () => {
        const section = mounted(0)
        await flushPromises()
        expect(load).toHaveBeenCalledTimes(1)

        await section.setProps({reloadKey: 1})
        await flushPromises()
        expect(load).toHaveBeenCalledTimes(2)
    })

    it('reads the list data again after a batch change', async () => {
        const section = mounted(0)
        await flushPromises()

        section.findComponent(InventoryItemList).vm.$emit('batchChanged')
        await flushPromises()

        expect(load).toHaveBeenCalledTimes(2)
        expect(section.emitted('itemsChanged')).toHaveLength(1)
    })
})
