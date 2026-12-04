/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, RouterLinkStub} from '@vue/test-utils'
import {defineComponent, h} from 'vue'
import type {InventoryItem} from '@/api/generated/schema'
import InventoryItemTable from './InventoryItemTable.vue'
import {useItemSelection, type ItemSelection} from './useItemSelection'
import {useItemTable, type ItemTableApi} from './useItemTable'

vi.mock('@/api/inventoryFields', () => ({listFields: async () => []}))
vi.mock('@/api/inventoryTags', () => ({inventoryItemTags: async () => []}))

const ITEMS = [
    {id: 1, inventoryId: 22, name: 'Bierbank 1'},
    {id: 2, inventoryId: 22, name: 'Bierbank 2'},
    {id: 3, inventoryId: 22, name: 'Biertisch'},
] as unknown as InventoryItem[]

async function tableWithSelection(duplicates: ReadonlySet<number> = new Set()) {
    let table: ItemTableApi | null = null
    let selection: ItemSelection | null = null
    const wrapper = mount(defineComponent({
        setup() {
            table = useItemTable({
                inventoryId: () => 22,
                items: () => ITEMS,
                sizes: () => [],
                hasSizes: () => false,
                isMixed: () => false,
                sizeLabel: () => '',
                assignedName: () => '',
                hasDuplicateId: item => duplicates.has(item.id),
            })
            selection = useItemSelection()
            selection.setActive(true)
            return () => h(InventoryItemTable, {items: table!, selection: selection!, memberIdentity: () => null})
        },
    }), {global: {stubs: {'router-link': true, ItemActions: true}}})
    await flushPromises()
    return {wrapper, table: table as unknown as ItemTableApi, selection: selection as unknown as ItemSelection}
}

/** The box in the head ticks what the table shows, not what the inventory holds. */
describe('InventoryItemTable selection', () => {
    beforeEach(() => localStorage.clear())

    it('ticks only the rows the search leaves', async () => {
        const {wrapper, table, selection} = await tableWithSelection()
        table.table.search = 'bank'
        await flushPromises()

        await wrapper.find('[data-testid="items-select-all"]').setValue(true)

        expect(selection.selectedIds.value.sort()).toEqual([1, 2])
    })

    it('ticks one row by its own box', async () => {
        const {wrapper, selection} = await tableWithSelection()

        await wrapper.findAll('[data-testid="item-select"]')[2]?.setValue(true)

        expect(selection.selectedIds.value).toEqual([3])
    })
})

/** A piece's place opens the box it lies in. */
describe('InventoryItemTable place', () => {
    beforeEach(() => localStorage.clear())

    it('links the place to the box', async () => {
        const placed = [{id: 9, inventoryId: 22, name: 'Zelt', containerId: 5}] as unknown as InventoryItem[]
        const wrapper = mount(defineComponent({
            setup() {
                const table = useItemTable({
                    inventoryId: () => 22,
                    items: () => placed,
                    sizes: () => [],
                    hasSizes: () => false,
                    isMixed: () => false,
                    sizeLabel: () => '',
                    assignedName: () => '',
                })
                return () => h(InventoryItemTable, {
                    items: table,
                    memberIdentity: () => null,
                    containerPathById: new Map([[5, 'Lager / Kiste 3']]),
                })
            },
        }), {global: {stubs: {'router-link': RouterLinkStub, ItemActions: true}}})
        await flushPromises()

        const place = wrapper.findAllComponents(RouterLinkStub)
            .find(link => (link.props('to') as {name?: string}).name === 'inventory-container-detail')
        expect(place?.props('to')).toEqual({name: 'inventory-container-detail', params: {id: '5'}})
        expect(place?.text()).toContain('Lager / Kiste 3')
    })
})

/** A piece whose id another piece carries too is marked where its id stands. */
describe('InventoryItemTable duplicate ids', () => {
    beforeEach(() => localStorage.clear())

    it('marks only the pieces with a taken id', async () => {
        const {wrapper} = await tableWithSelection(new Set([2]))

        expect(wrapper.find('[data-testid="item-duplicate-id-2"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="item-duplicate-id-1"]').exists()).toBe(false)
    })

    it('narrows the list to the pieces with a taken id', async () => {
        const {table} = await tableWithSelection(new Set([2]))

        expect(table.table.columns.some(column => column.key === 'duplicateId')).toBe(true)
        table.table.setFilter('duplicateId', new Set(['true']), false)
        await flushPromises()

        expect(table.table.rows.map(row => row.id)).toEqual([2])
    })
})
