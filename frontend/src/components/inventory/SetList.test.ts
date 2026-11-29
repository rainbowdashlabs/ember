/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {InventorySet} from '@/api/generated/schema'
import SetEditor from './SetEditor.vue'
import SetList from './SetList.vue'

const deleteSet = vi.fn()

vi.mock('@/api', () => ({inventorySets: {
    deleteSet: (...args: unknown[]) => deleteSet(...args),
    createSet: vi.fn(),
    updateSet: vi.fn(),
    uploadSetPicture: vi.fn(),
    removeSetPicture: vi.fn(),
}}))

const tent: InventorySet = {id: 5, inventoryId: 1, name: 'Zeltpaket', description: '', pictureKey: null, position: 0,
    parts: [{artId: 3, itemId: null, quantity: 4}]}

function list(editable = true, markOf?: (set: InventorySet) => string | null) {
    return mount(SetList, {props: {inventoryId: 1, sets: [tent], kinds: [{id: 3, name: 'Bierbank'}], pieces: [], editable, markOf}})
}

/** The set list shows each set with what it holds and hands making, changing and removing to its owner. */
describe('SetList', () => {
    beforeEach(() => deleteSet.mockReset())

    it('shows each set with its contents and mark, and nothing to change where it is not editable', () => {
        const view = list(false, () => 'Als Ganzes angeboten')

        expect(view.get('[data-testid="set-row-Zeltpaket"]').text()).toContain('4× Bierbank')
        expect(view.get('[data-testid="set-row-Zeltpaket"]').text()).toContain('Als Ganzes angeboten')
        expect(view.find('[data-testid="add-set"]').exists()).toBe(false)
        expect(view.findComponent({name: 'EditButton'}).exists()).toBe(false)
    })

    it('keeps a new set open for its photo after saving, and closes the editor of a changed one', async () => {
        const view = list()

        await view.get('[data-testid="add-set"]').trigger('click')
        view.findComponent(SetEditor).vm.$emit('saved', tent)
        await flushPromises()
        expect(view.findComponent(SetEditor).props('set')).toEqual(tent)
        expect(view.emitted('changed')).toHaveLength(1)

        view.findComponent(SetEditor).vm.$emit('pictureChanged')
        expect(view.emitted('changed')).toHaveLength(2)

        view.findComponent(SetEditor).vm.$emit('saved', tent)
        await flushPromises()
        expect(view.findComponent(SetEditor).exists()).toBe(false)
    })

    it('removes a set once confirmed and asks the owner to read the sets again', async () => {
        deleteSet.mockResolvedValue(undefined)
        const view = list()

        await view.findComponent({name: 'DeleteButton'}).trigger('click')
        view.findComponent({name: 'ConfirmDeleteModal'}).vm.$emit('confirm')
        await flushPromises()

        expect(deleteSet).toHaveBeenCalledWith(1, 5)
        expect(view.emitted('changed')).toHaveLength(1)
    })
})
