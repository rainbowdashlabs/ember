/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {InventoryFieldDefinition, InventoryItem} from '@/api/generated/schema'
import EditItemModal from './EditItemModal.vue'

const calls = vi.hoisted(() => ({
    listItemFieldsForKind: vi.fn(),
    updateItem: vi.fn(),
}))

vi.mock('@/api', () => ({
    inventory: {updateItem: calls.updateItem},
    inventoryArts: {listArts: vi.fn(async () => []), ensureArt: vi.fn()},
    inventoryContainers: {listContainers: vi.fn(async () => []), setItemContainer: vi.fn()},
    inventoryFields: {
        listItemFieldsForKind: calls.listItemFieldsForKind,
        hasInvalidFieldValues: () => false,
    },
    inventoryTags: {listTags: vi.fn(async () => []), itemTags: vi.fn(async () => []), setItemTags: vi.fn()},
}))

vi.mock('../useItemOwnerChoice', async () => {
    const {ref} = await import('vue')
    return {useItemOwnerChoice: () => ({
        owner: ref(null),
        offered: ref(false),
        atRest: ref(true),
        reset: () => undefined,
        apply: () => Promise.resolve(null),
    })}
})

function field(key: string): InventoryFieldDefinition {
    return {id: key.length, inventoryId: 1, key, label: key, fieldType: 'TEXT', required: false, sortOrder: 0,
        config: {kind: 'TEXT', multiline: false, maxLength: 200}, sharedInLending: false} as InventoryFieldDefinition
}

const FIELDS_BY_KIND: Record<string, InventoryFieldDefinition[]> = {
    '3': [field('note'), field('length')],
    '4': [field('note'), field('band')],
    'null': [field('note')],
}

const RADIO = {
    id: 5,
    inventoryId: 1,
    name: 'Funkgerät',
    artId: 3,
    metadata: {fields: {
        note: {kind: 'TEXT', value: 'alt'},
        length: {kind: 'TEXT', value: '2 m'},
        band: {kind: 'TEXT', value: '2m-Band'},
    }},
} as unknown as InventoryItem

async function openOn(item: InventoryItem) {
    const wrapper = shallowMount(EditItemModal, {
        props: {item: null, hasSizes: false, sizes: [], heterogeneous: true},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await wrapper.setProps({item})
    await flushPromises()
    return wrapper
}

function customFields(wrapper: Awaited<ReturnType<typeof openOn>>) {
    return wrapper.findComponent({name: 'EditItemCustomFields'})
}

/** Choosing another kind in the edit form shows that kind's fields at once, before anything is saved. */
describe('EditItemModal fields of a kind', () => {
    beforeEach(() => {
        calls.listItemFieldsForKind.mockReset()
            .mockImplementation(async (_item: unknown, kind: number | null) => FIELDS_BY_KIND[String(kind)])
        calls.updateItem.mockReset().mockResolvedValue(RADIO)
    })

    it('opens with the fields of the piece and what it stores', async () => {
        const wrapper = await openOn(RADIO)

        expect(calls.listItemFieldsForKind).toHaveBeenCalledWith(RADIO, 3)
        expect(customFields(wrapper).props('modelValue')).toEqual({note: 'alt', length: '2 m'})
    })

    it('reloads the fields for another kind and keeps what was typed under a shared key', async () => {
        const wrapper = await openOn(RADIO)
        customFields(wrapper).vm.$emit('update:modelValue', {note: 'neu', length: '2 m'})

        wrapper.findComponent({name: 'EditItemFields'}).vm.$emit('update:artId', 4)
        await flushPromises()

        expect(calls.listItemFieldsForKind).toHaveBeenLastCalledWith(RADIO, 4)
        expect(customFields(wrapper).props('defs').map((def: InventoryFieldDefinition) => def.key)).toEqual(['note', 'band'])
        expect(customFields(wrapper).props('modelValue')).toEqual({note: 'neu', band: '2m-Band'})
    })

    it('shows no fields of a kind only typed into the picker', async () => {
        const wrapper = await openOn(RADIO)

        wrapper.findComponent({name: 'EditItemFields'}).vm.$emit('update:artDraft', 'Neue Art')
        await flushPromises()

        expect(calls.listItemFieldsForKind).toHaveBeenLastCalledWith(RADIO, null)
        expect(customFields(wrapper).props('modelValue')).toEqual({note: 'alt'})
    })

    it('saves only the fields it shows', async () => {
        const wrapper = await openOn(RADIO)
        wrapper.findComponent({name: 'EditItemFields'}).vm.$emit('update:artId', 4)
        await flushPromises()

        await (wrapper.findComponent({name: 'EditItemFooter'}).props('save') as () => Promise<void>)()

        expect(calls.updateItem).toHaveBeenCalledWith(5, expect.objectContaining({
            artId: 4,
            metadata: {fields: {note: {kind: 'TEXT', value: 'alt'}, band: {kind: 'TEXT', value: '2m-Band'}}},
        }))
    })

    it('cannot save while the fields could not be read, and recovers with a retry', async () => {
        calls.listItemFieldsForKind.mockRejectedValueOnce(new Error('offline'))
        const wrapper = await openOn(RADIO)
        const footer = wrapper.findComponent({name: 'EditItemFooter'})

        expect(customFields(wrapper).props('failed')).toBe(true)
        expect(footer.props('saveDisabled')).toBe(true)
        await (footer.props('save') as () => Promise<void>)()
        expect(calls.updateItem).not.toHaveBeenCalled()

        customFields(wrapper).vm.$emit('retry')
        await flushPromises()

        expect(customFields(wrapper).props('failed')).toBe(false)
        expect(wrapper.findComponent({name: 'EditItemFooter'}).props('saveDisabled')).toBe(false)
        expect(customFields(wrapper).props('modelValue')).toEqual({note: 'alt', length: '2 m'})
    })

    it('shows a refused id at the id field instead of above the form', async () => {
        calls.updateItem.mockRejectedValueOnce(Object.assign(new Error('taken'), {
            isAxiosError: true,
            response: {status: 409, data: {code: 'I-340', message: 'Another piece already carries this id'}},
        }))
        const wrapper = await openOn(RADIO)

        await (wrapper.findComponent({name: 'EditItemFooter'}).props('save') as () => Promise<void>)().catch(() => undefined)
        await flushPromises()

        expect(wrapper.findComponent({name: 'EditItemFields'}).props('idError')).toBeTruthy()
        expect(wrapper.findComponent({name: 'FailureAlert'}).props('failure')).toBeNull()
    })
})
