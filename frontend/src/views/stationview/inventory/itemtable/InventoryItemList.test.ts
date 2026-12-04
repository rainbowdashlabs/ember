/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {shallowMount} from '@vue/test-utils'
import InventoryItemList from './InventoryItemList.vue'
import ItemsByArt from '../detailview/ItemsByArt.vue'
import InventoryItemTable from './InventoryItemTable.vue'
import BatchActionBar from '../detailview/BatchActionBar.vue'
import ItemListControls from './ItemListControls.vue'
import {useItemSelection} from './useItemSelection'
import type {InventoryArt, InventoryDetail, InventoryItem} from '@/api/generated/schema'
import type {ItemTableApi} from './useItemTable'

const detail = {id: 22, homogeneous: false} as InventoryDetail
const items = [{id: 1, artId: 3}] as InventoryItem[]
const arts = [{id: 3, name: 'Zelt'}] as InventoryArt[]
const itemTable = {table: {rows: [{id: 1}]}} as unknown as ItemTableApi

function mounted(withArts: InventoryArt[], selecting = false, canEdit = true) {
    const selection = useItemSelection()
    selection.setActive(selecting)
    return shallowMount(InventoryItemList, {
        props: {
            detail,
            items,
            arts: withArts,
            memberMap: new Map(),
            lentItemStationMap: new Map(),
            containerPathById: new Map(),
            itemTable,
            selection,
            canEdit,
        },
        global: {renderStubDefaultSlot: true},
    })
}

/** The item list both the detail and the edit page show. */
describe('InventoryItemList', () => {
    it('groups the pieces by kind where the inventory has kinds', () => {
        const list = mounted(arts)

        expect(list.findComponent(ItemsByArt).exists()).toBe(true)
        expect(list.findComponent(InventoryItemTable).exists()).toBe(false)
    })

    it('shows one flat table without kinds', () => {
        const list = mounted([])

        expect(list.findComponent(InventoryItemTable).exists()).toBe(true)
    })

    it('offers the batch bar while selecting', () => {
        expect(mounted(arts).findComponent(BatchActionBar).exists()).toBe(false)
        expect(mounted(arts, true).findComponent(BatchActionBar).exists()).toBe(true)
    })

    it('offers neither selection nor row actions to a reader who may not edit', () => {
        const list = mounted([], false, false)

        expect(list.findComponent(ItemListControls).props('showSelect')).toBe(false)
        expect(list.findComponent(InventoryItemTable).props('showActions')).toBe(false)
    })
})
