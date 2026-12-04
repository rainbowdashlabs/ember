/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import ItemMetadataPanel from './ItemMetadataPanel.vue'
import type {InventoryItem} from '@/api/generated/schema'

const calls = vi.hoisted(() => ({
    updateItem: vi.fn(),
    getInventory: vi.fn(),
    listArts: vi.fn(),
    itemTags: vi.fn(),
    listTags: vi.fn(),
    setItemTags: vi.fn(),
    listItemFieldsForKind: vi.fn(async (_item: unknown, _kind: number | null): Promise<unknown[]> => []),
    hasInvalidFieldValues: vi.fn((_defs: unknown, _values: unknown) => false),
}))

vi.mock('@/api', () => ({
    inventory: {updateItem: calls.updateItem, getInventory: calls.getInventory},
    inventoryArts: {listArts: calls.listArts, ensureArt: vi.fn()},
    inventoryFields: {
        listItemFieldsForKind: calls.listItemFieldsForKind,
        hasInvalidFieldValues: calls.hasInvalidFieldValues,
        listItemFields: async () => [],
    },
    inventoryTags: {itemTags: calls.itemTags, listTags: calls.listTags, setItemTags: calls.setItemTags},
}))

vi.mock('../ItemTagPicker.vue', () => ({
    default: {name: 'ItemTagPicker', props: ['names', 'tags'], emits: ['update:names'], template: '<div/>'},
}))

vi.mock('../ArtPicker.vue', () => ({default: {name: 'ArtPicker', template: '<div/>'}}))

vi.mock('../detailview/edititemmodal/EditItemCustomFields.vue', () => ({
    default: {name: 'EditItemCustomFields', props: ['modelValue', 'defs', 'loading', 'failed'], emits: ['update:modelValue', 'retry'], template: '<div/>'},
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

const item = {id: 607, inventoryId: 22, name: 'Bierbank', metadata: null, artId: null} as unknown as InventoryItem

function panel() {
    return mount(ItemMetadataPanel, {
        props: {item, sizes: [], members: [], location: null, canEditItem: true},
        global: {stubs: {ItemOwnerField: true, 'router-link': true}},
    })
}

/** Tags are shown and changed on the piece's own page, not only in the dialog of its inventory. */
describe('ItemMetadataPanel tags', () => {
    it('shows the tags the piece carries', async () => {
        calls.listArts.mockResolvedValue([])
        calls.itemTags.mockResolvedValue([{id: 1, name: 'Zeltlager'}])
        const wrapper = panel()
        await flushPromises()

        expect(wrapper.text()).toContain('Zeltlager')
    })

    it('writes the tags back when the piece is saved', async () => {
        calls.listArts.mockResolvedValue([])
        calls.itemTags.mockResolvedValue([{id: 1, name: 'Zeltlager'}])
        calls.listTags.mockResolvedValue([])
        calls.updateItem.mockResolvedValue(item)
        calls.setItemTags.mockResolvedValue([{id: 1, name: 'Zeltlager'}, {id: 2, name: 'Fest'}])
        const wrapper = panel()
        await flushPromises()

        await wrapper.find('[data-testid="item-edit"]').trigger('click')
        wrapper.findComponent({name: 'ItemTagPicker'}).vm.$emit('update:names', ['Zeltlager', 'Fest'])
        await wrapper.find('[data-testid="item-edit-save"]').trigger('click')
        await flushPromises()

        expect(calls.setItemTags).toHaveBeenCalledWith(607, ['Zeltlager', 'Fest'])
        expect(wrapper.text()).toContain('Fest')
    })

    it('draws the piece with the picture of its kind before that of the inventory', async () => {
        calls.listArts.mockResolvedValue([{id: 3, name: 'Bierbank', icon: 'ph:park', color: '#15803d'}])
        calls.getInventory.mockResolvedValue({id: 22, icon: 'tent', color: null, homogeneous: false})
        calls.itemTags.mockResolvedValue([])
        const wrapper = mount(ItemMetadataPanel, {
            props: {item: {...item, artId: 3}, sizes: [], members: [], location: null, canEditItem: false},
            global: {stubs: {ItemOwnerField: true, 'router-link': true, GearGlyph: true}},
        })
        await flushPromises()

        expect(wrapper.findComponent({name: 'GearGlyph'}).props('glyph')).toEqual({icon: 'ph:park', color: '#15803d'})
    })

    it('shows the photo of the kind before that of the inventory', async () => {
        calls.listArts.mockResolvedValue([{id: 3, name: 'Bierbank', icon: null, color: null, pictureKey: 'kind-photo'}])
        calls.getInventory.mockResolvedValue({id: 22, icon: null, color: null, homogeneous: false, pictureKey: 'inventory-photo'})
        calls.itemTags.mockResolvedValue([])
        const wrapper = mount(ItemMetadataPanel, {
            props: {item: {...item, artId: 3}, sizes: [], members: [], location: null, canEditItem: false},
            global: {stubs: {ItemOwnerField: true, 'router-link': true, AuthImage: {props: ['src'], template: '<img :src="src">'}}},
        })
        await flushPromises()

        expect(wrapper.find('img').attributes('src')).toContain('v=kind-photo')
    })
})

function textField(key: string) {
    return {id: key.length, inventoryId: 22, key, label: key, fieldType: 'TEXT', required: false, sortOrder: 0,
        config: {kind: 'TEXT', multiline: false, maxLength: 200}, sharedInLending: false}
}

/** The piece's own edit shows the fields of the kind chosen in it, before anything is saved. */
describe('ItemMetadataPanel fields of a kind', () => {
    const radio = {
        ...item,
        artId: 3,
        metadata: {fields: {note: {kind: 'TEXT', value: 'alt'}, band: {kind: 'TEXT', value: '2m-Band'}}},
    } as unknown as InventoryItem

    async function editing(firstLoadFails = false) {
        calls.listArts.mockResolvedValue([{id: 3, name: 'Funk'}, {id: 4, name: 'Licht'}])
        calls.itemTags.mockResolvedValue([])
        calls.listTags.mockResolvedValue([])
        calls.listItemFieldsForKind.mockReset().mockImplementation(async (_item: unknown, kind: number | null) =>
            kind === 3 ? [textField('note'), textField('length')] : [textField('note'), textField('band')])
        if (firstLoadFails) calls.listItemFieldsForKind.mockRejectedValueOnce(new Error('offline'))
        const wrapper = mount(ItemMetadataPanel, {
            props: {item: radio, sizes: [], members: [], location: null, canEditItem: true},
            global: {stubs: {ItemOwnerField: true, 'router-link': true}},
        })
        await flushPromises()
        await wrapper.find('[data-testid="item-edit"]').trigger('click')
        await flushPromises()
        return wrapper
    }

    it('reloads the fields when another kind is chosen and keeps what was typed under a shared key', async () => {
        const wrapper = await editing()
        const fields = () => wrapper.findComponent({name: 'EditItemCustomFields'})
        expect(fields().props('modelValue')).toEqual({note: 'alt', length: null})

        fields().vm.$emit('update:modelValue', {note: 'neu', length: '2 m'})
        wrapper.findComponent({name: 'ArtPicker'}).vm.$emit('update:artId', 4)
        await flushPromises()

        expect(calls.listItemFieldsForKind).toHaveBeenLastCalledWith(radio, 4)
        expect(fields().props('modelValue')).toEqual({note: 'neu', band: '2m-Band'})
    })

    it('saves the values of the fields it shows', async () => {
        calls.updateItem.mockReset().mockResolvedValue(radio)
        calls.setItemTags.mockResolvedValue([])
        const wrapper = await editing()
        wrapper.findComponent({name: 'ArtPicker'}).vm.$emit('update:artId', 4)
        await flushPromises()

        await wrapper.find('[data-testid="item-edit-save"]').trigger('click')
        await flushPromises()

        expect(calls.updateItem).toHaveBeenCalledWith(607, expect.objectContaining({
            artId: 4,
            metadata: {fields: {note: {kind: 'TEXT', value: 'alt'}, band: {kind: 'TEXT', value: '2m-Band'}}},
        }))
    })

    it('shows a refused id at the id field and not on the page', async () => {
        calls.updateItem.mockReset().mockRejectedValueOnce(Object.assign(new Error('taken'), {
            isAxiosError: true,
            response: {status: 409, data: {code: 'I-340', message: 'Another piece already carries this id'}},
        }))
        calls.setItemTags.mockResolvedValue([])
        const wrapper = await editing()

        await wrapper.find('[data-testid="item-edit-save"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="item-id-error"]').exists()).toBe(true)
        expect(wrapper.emitted('error')).toBeUndefined()
    })

    it('cannot save while the fields could not be read, and recovers with a retry', async () => {
        calls.updateItem.mockReset().mockResolvedValue(radio)
        const wrapper = await editing(true)
        const save = () => wrapper.find('[data-testid="item-edit-save"]')

        expect(wrapper.findComponent({name: 'EditItemCustomFields'}).props('failed')).toBe(true)
        expect(save().attributes('disabled')).toBeDefined()
        await save().trigger('click')
        await flushPromises()
        expect(calls.updateItem).not.toHaveBeenCalled()

        wrapper.findComponent({name: 'EditItemCustomFields'}).vm.$emit('retry')
        await flushPromises()

        expect(save().attributes('disabled')).toBeUndefined()
    })

    it('cannot save values the fields do not accept', async () => {
        calls.updateItem.mockReset().mockResolvedValue(radio)
        calls.hasInvalidFieldValues.mockReturnValue(true)
        const wrapper = await editing()

        await wrapper.find('[data-testid="item-edit-save"]').trigger('click')
        await flushPromises()

        expect(calls.updateItem).not.toHaveBeenCalled()
        calls.hasInvalidFieldValues.mockReturnValue(false)
    })
})
