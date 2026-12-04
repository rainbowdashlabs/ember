/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {InventoryDetail, InventoryFieldDefinition} from '@/api/generated/schema'
import ItemModals from './ItemModals.vue'

const calls = vi.hoisted(() => ({
    listNewPieceFields: vi.fn(),
    createItem: vi.fn(),
}))

vi.mock('@/api', () => ({
    inventory: {createItem: calls.createItem},
    inventoryArts: {listArts: vi.fn(async () => [{id: 3, name: 'Funk'}, {id: 4, name: 'Licht'}]), ensureArt: vi.fn()},
    inventoryFields: {
        listNewPieceFields: calls.listNewPieceFields,
        hasInvalidFieldValues: () => false,
    },
}))

function field(key: string): InventoryFieldDefinition {
    return {id: key.length, inventoryId: 1, key, label: key, fieldType: 'TEXT', required: false, sortOrder: 0,
        config: {kind: 'TEXT', multiline: false, maxLength: 200}, sharedInLending: false} as InventoryFieldDefinition
}

const FIELDS_BY_KIND: Record<string, InventoryFieldDefinition[]> = {
    'null': [field('note')],
    '3': [field('note'), field('length')],
    '4': [field('note'), field('band')],
}

const DRAWER = {id: 1, name: 'Material', homogeneous: false, hasSizes: false, sizes: []} as unknown as InventoryDetail

async function openAdd() {
    const wrapper = shallowMount(ItemModals, {
        props: {detail: DRAWER, members: []},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    ;(wrapper.vm as unknown as {openAdd: () => void}).openAdd()
    await flushPromises()
    return wrapper
}

function customFields(wrapper: Awaited<ReturnType<typeof openAdd>>) {
    return wrapper.findAllComponents({name: 'EditItemCustomFields'})[0]!
}

async function chooseKind(wrapper: Awaited<ReturnType<typeof openAdd>>, kind: number) {
    wrapper.findComponent({name: 'AddItemFields'}).vm.$emit('update:artId', kind)
    await flushPromises()
}

/** Choosing a kind while creating a piece shows that kind's fields at once. */
describe('ItemModals creating a piece of a kind', () => {
    beforeEach(() => {
        calls.listNewPieceFields.mockReset()
            .mockImplementation(async (_inventory: number, kind: number | null) => FIELDS_BY_KIND[String(kind)])
        calls.createItem.mockReset().mockResolvedValue({id: 9})
    })

    it('starts with the fields of the inventory', async () => {
        const wrapper = await openAdd()

        expect(calls.listNewPieceFields).toHaveBeenCalledWith(1, null)
        expect(customFields(wrapper).props('modelValue')).toEqual({note: null})
    })

    it('reloads the fields for the chosen kind and keeps what was typed under a shared key', async () => {
        const wrapper = await openAdd()
        await chooseKind(wrapper, 3)
        customFields(wrapper).vm.$emit('update:modelValue', {note: 'Fach 2', length: '2 m'})

        await chooseKind(wrapper, 4)

        expect(calls.listNewPieceFields).toHaveBeenLastCalledWith(1, 4)
        expect(customFields(wrapper).props('defs').map((def: InventoryFieldDefinition) => def.key)).toEqual(['note', 'band'])
        expect(customFields(wrapper).props('modelValue')).toEqual({note: 'Fach 2', band: null})
    })

    it('creates the piece with the values of the fields it shows', async () => {
        const wrapper = await openAdd()
        await chooseKind(wrapper, 3)
        customFields(wrapper).vm.$emit('update:modelValue', {note: 'Fach 2', length: '2 m'})
        await flushPromises()

        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(calls.createItem).toHaveBeenCalledWith(1, expect.objectContaining({
            artId: 3,
            metadata: {fields: {note: {kind: 'TEXT', value: 'Fach 2'}, length: {kind: 'TEXT', value: '2 m'}}},
        }))
    })

    it('cannot create while the fields could not be read, and recovers with a retry', async () => {
        calls.listNewPieceFields.mockRejectedValueOnce(new Error('offline'))
        const wrapper = await openAdd()

        expect(customFields(wrapper).props('failed')).toBe(true)
        await wrapper.find('form').trigger('submit')
        await flushPromises()
        expect(calls.createItem).not.toHaveBeenCalled()

        customFields(wrapper).vm.$emit('retry')
        await flushPromises()
        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(calls.createItem).toHaveBeenCalledTimes(1)
    })

})

/** A refused id stays at the id field of the dialog, and several pieces never share one where ids are unique. */
describe('ItemModals ids of new pieces', () => {
    beforeEach(() => {
        calls.listNewPieceFields.mockReset().mockResolvedValue([field('note')])
        calls.createItem.mockReset().mockResolvedValue({id: 9})
    })

    function fields(wrapper: Awaited<ReturnType<typeof openAdd>>) {
        return wrapper.findComponent({name: 'AddItemFields'})
    }

    it('shows a refused id at the field and keeps it from the page until the dialog opens again', async () => {
        calls.createItem.mockRejectedValueOnce(Object.assign(new Error('taken'), {
            isAxiosError: true,
            response: {status: 409, data: {code: 'I-340', message: 'Another piece already carries this id'}},
        }))
        const wrapper = await openAdd()
        fields(wrapper).vm.$emit('update:internalId', 'FW-1')
        await flushPromises()

        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(fields(wrapper).props('idError')).toBeTruthy()
        expect(wrapper.emitted('error')).toBeUndefined()
        ;(wrapper.vm as unknown as {openAdd: () => void}).openAdd()
        await flushPromises()
        expect(fields(wrapper).props('idError')).toBeNull()
    })

    it('does not add several pieces under one id', async () => {
        const wrapper = await openAdd()
        fields(wrapper).vm.$emit('update:internalId', 'FW-1')
        fields(wrapper).vm.$emit('update:quantity', 3)
        await flushPromises()

        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(calls.createItem).not.toHaveBeenCalled()
        expect(fields(wrapper).props('idError')).toBeTruthy()
    })

    it('sends a refusal after pieces were written to the page', async () => {
        calls.createItem.mockResolvedValueOnce({id: 9}).mockRejectedValueOnce(Object.assign(new Error('taken'), {
            isAxiosError: true,
            response: {status: 409, data: {code: 'I-340', message: 'Another piece already carries this id'}},
        }))
        const wrapper = await shallowMount(ItemModals, {
            props: {detail: {...DRAWER, uniqueInternalIds: false} as unknown as InventoryDetail, members: []},
            global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
        })
        ;(wrapper.vm as unknown as {openAdd: () => void}).openAdd()
        await flushPromises()
        fields(wrapper).vm.$emit('update:internalId', 'FW-1')
        fields(wrapper).vm.$emit('update:quantity', 2)
        await flushPromises()

        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(wrapper.emitted('itemsChanged')).toHaveLength(1)
        expect(wrapper.emitted('error')).toHaveLength(1)
    })

    it('keeps the dialog open when nothing was written', async () => {
        calls.createItem.mockRejectedValueOnce(new Error('offline'))
        const wrapper = await openAdd()

        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(wrapper.emitted('itemsChanged')).toBeUndefined()
        expect(wrapper.emitted('error')).toHaveLength(1)
        expect(wrapper.findAll('[modelvalue]')[0]!.attributes('modelvalue')).toBe('true')
    })
})
