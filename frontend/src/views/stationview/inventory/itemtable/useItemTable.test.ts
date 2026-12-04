/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {defineComponent, ref} from 'vue'
import type {InventoryItem} from '@/api/generated/schema'
import {useItemTable, type ItemTableApi} from './useItemTable'

const fields = vi.hoisted(() => ({list: [] as unknown[]}))

vi.mock('@/api/inventoryFields', () => ({listFields: async (inventoryId: number) => (inventoryId === 22 ? fields.list : [])}))
vi.mock('@/api/inventoryTags', () => ({
    inventoryItemTags: async () => [{itemId: 2, tags: [{id: 1, name: 'Zeltlager'}]}],
}))

const ITEMS = [
    {id: 1, inventoryId: 22, name: 'Teil A', artId: 7, metadata: {fields: {
        length: {kind: 'TEXT', value: '2 m'},
        note: {kind: 'TEXT', value: 'Fach 1'},
    }}},
    {id: 2, inventoryId: 22, name: 'Teil B', artId: null, metadata: {fields: {
        length: {kind: 'TEXT', value: 'von einer alten Art'},
        note: {kind: 'TEXT', value: 'Fach 2'},
    }}},
    {id: 3, inventoryId: 22, name: 'Teil C', artId: null},
] as unknown as InventoryItem[]

async function itemTable(inventoryId: () => number = () => 22): Promise<ItemTableApi> {
    let api: ItemTableApi | null = null
    mount(defineComponent({
        setup() {
            api = useItemTable({
                inventoryId,
                items: () => ITEMS,
                sizes: () => [],
                hasSizes: () => false,
                isMixed: () => false,
                sizeLabel: () => '',
                assignedName: () => '',
                artName: item => (item.artId === 7 ? 'Bierbank' : ''),
            })
            return () => null
        },
    }))
    await flushPromises()
    return api as unknown as ItemTableApi
}

/** A drawer of different things is looked through by what its pieces are and what they wear. */
describe('useItemTable search', () => {
    beforeEach(() => localStorage.clear())

    it('finds a piece by the name of its kind', async () => {
        const {table} = await itemTable()
        table.search = 'bierbank'

        expect(table.rows.map(row => row.id)).toEqual([1])
    })

    it('finds a piece by its tag', async () => {
        const {table} = await itemTable()
        table.search = 'zeltlager'

        expect(table.rows.map(row => row.id)).toEqual([2])
    })
})

function textField(key: string, level: {artId?: number, itemId?: number} = {}) {
    return {id: key.length, inventoryId: 22, artId: level.artId ?? null, itemId: level.itemId ?? null, key,
        label: key === 'length' ? 'Länge' : 'Notiz', fieldType: 'TEXT', required: false, sortOrder: 0,
        config: {kind: 'TEXT', multiline: false, maxLength: 200}, sharedInLending: false}
}

/** The fields of the kinds are columns of their own, filled only for the pieces of that kind. */
describe('useItemTable kind field columns', () => {
    beforeEach(() => {
        localStorage.clear()
        fields.list = [textField('note'), textField('length', {artId: 7})]
    })

    it('names the column after its kind and fills it only for pieces of that kind', async () => {
        const {table} = await itemTable()
        const column = table.columns.find(candidate => candidate.key === 'field:art:7:length')!

        expect(column.label).toBe('Länge (Bierbank)')
        expect(column.value(ITEMS[0]!)).toBe('2 m')
        expect(column.value(ITEMS[1]!)).toBeNull()
    })

    it('keeps the column of an inventory field under its old key', async () => {
        const {table} = await itemTable()
        const column = table.columns.find(candidate => candidate.key === 'field:note')!

        expect(column.value(ITEMS[1]!)).toBe('Fach 2')
    })

    it('lets a narrower field of the same key describe the piece in place of the wider one', async () => {
        fields.list = [textField('note'), textField('note', {artId: 7})]
        const {table} = await itemTable()

        expect(table.columns.find(candidate => candidate.key === 'field:note')!.value(ITEMS[0]!)).toBeNull()
        expect(table.columns.find(candidate => candidate.key === 'field:art:7:note')!.value(ITEMS[0]!)).toBe('Fach 1')
    })

    it('hides a kind field column until it is chosen', async () => {
        const {table} = await itemTable()

        expect(table.pickerOptions.some(option => option.key === 'field:art:7:length')).toBe(true)
        expect(table.columns.find(candidate => candidate.key === 'field:art:7:length')!.defaultVisible).toBe(false)
    })

    it('reads the fields once the inventory is known, as a page that loads it after the list does', async () => {
        const inventoryId = ref(0)
        const {table} = await itemTable(() => inventoryId.value)
        expect(table.columns.some(candidate => candidate.key === 'field:art:7:length')).toBe(false)

        inventoryId.value = 22
        await flushPromises()

        expect(table.pickerOptions.some(option => option.key === 'field:art:7:length')).toBe(true)
    })

    it('makes no column of a field of one single piece', async () => {
        fields.list = [textField('note'), textField('plate', {itemId: 1})]
        const {table} = await itemTable()

        expect(table.columns.some(candidate => candidate.key.includes('plate'))).toBe(false)
    })
})
