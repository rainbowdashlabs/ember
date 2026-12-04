/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {nextTick, ref} from 'vue'
import {StationModule, type InventoryDetail, type InventoryItem, type MemberWithName} from '@/api/generated/schema'
import {useItemListData} from './useItemListData'

const api = vi.hoisted(() => ({
    listContainers: vi.fn(),
    listArts: vi.fn(),
    listOpenMovements: vi.fn(),
    listDuplicateIdItems: vi.fn(),
    getLentOutByInventory: vi.fn(),
    enabled: new Set<string>(),
}))

vi.mock('@/api', () => ({
    inventory: {listDuplicateIdItems: api.listDuplicateIdItems},
    inventoryContainers: {listContainers: api.listContainers},
    inventoryArts: {listArts: api.listArts},
    movements: {listOpenMovements: api.listOpenMovements},
}))
vi.mock('@/api/lending', () => ({getLentOutByInventory: api.getLentOutByInventory}))
vi.mock('./useItemTable', () => ({useItemTable: (options: unknown) => ({options})}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({isModuleEnabled: (module: string) => api.enabled.has(module)}),
}))

function setUp(homogeneous: boolean) {
    const detail = ref<InventoryDetail | null>({id: 22, homogeneous} as InventoryDetail)
    const items = ref<InventoryItem[]>([{id: 1} as InventoryItem, {id: 2} as InventoryItem])
    const members = ref<ReadonlyMap<number, MemberWithName>>(new Map())
    return {detail, items, data: useItemListData(detail, items, members)}
}

beforeEach(() => {
    vi.resetAllMocks()
    api.enabled = new Set()
    api.listContainers.mockResolvedValue([{id: 5, name: 'Box', parentId: null}])
    api.listArts.mockResolvedValue([{id: 3, name: 'Zelt'}])
    api.listOpenMovements.mockResolvedValue([])
    api.getLentOutByInventory.mockResolvedValue([])
    api.listDuplicateIdItems.mockResolvedValue([])
})

/** What the item list needs beside its pieces, read once for both pages that show it. */
describe('useItemListData', () => {
    it('reads kinds only for an inventory of different things', async () => {
        const copies = setUp(true)
        await copies.data.load()
        expect(api.listArts).not.toHaveBeenCalled()

        const different = setUp(false)
        await different.data.load()
        expect(different.data.arts.value.map(art => art.name)).toEqual(['Zelt'])
    })

    it('reads loans and movements only where their module is on', async () => {
        const {data} = setUp(false)
        await data.load()
        expect(api.getLentOutByInventory).not.toHaveBeenCalled()
        expect(api.listOpenMovements).not.toHaveBeenCalled()

        api.enabled = new Set([StationModule.INVENTORY_LENDING, StationModule.INVENTORY_MOVEMENTS])
        await data.load()
        expect(api.getLentOutByInventory).toHaveBeenCalledWith(22)
        expect(api.listOpenMovements).toHaveBeenCalled()
    })

    it('keeps the other parts when one read fails', async () => {
        api.listArts.mockRejectedValue(new Error('down'))
        const {data} = setUp(false)

        await data.load()

        expect(data.arts.value).toEqual([])
        expect(data.containerPathById.value.get(5)).toBe('Box')
    })

    it('keeps only the latest of reads running at once', async () => {
        let finishFirst: (value: unknown[]) => void = () => {}
        api.listContainers
            .mockReturnValueOnce(new Promise(resolve => { finishFirst = resolve }))
            .mockResolvedValueOnce([{id: 6, name: 'Neu', parentId: null}])
        const {data} = setUp(false)

        const first = data.load()
        await data.load()
        finishFirst([{id: 5, name: 'Alt', parentId: null}])
        await first

        expect([...data.containerPathById.value.values()]).toEqual(['Neu'])
    })

    it('drops ticked pieces that are gone', async () => {
        const {items, data} = setUp(false)
        data.selection.setActive(true)
        data.selection.selectAll([1, 2])

        items.value = [{id: 2} as InventoryItem]
        await nextTick()

        expect(data.selection.selectedIds.value).toEqual([2])
    })

    it('tells the table which pieces carry a taken id', async () => {
        api.listDuplicateIdItems.mockResolvedValue([2])
        const {data} = setUp(false)

        await data.load()

        const options = (data.itemTable as unknown as {options: {hasDuplicateId: (item: InventoryItem) => boolean}}).options
        expect(options.hasDuplicateId({id: 2} as InventoryItem)).toBe(true)
        expect(options.hasDuplicateId({id: 1} as InventoryItem)).toBe(false)
    })
})
