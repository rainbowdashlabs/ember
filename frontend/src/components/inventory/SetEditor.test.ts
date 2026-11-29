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

const createSet = vi.fn()
const updateSet = vi.fn()

vi.mock('@/api', () => ({inventorySets: {
    createSet: (...args: unknown[]) => createSet(...args),
    updateSet: (...args: unknown[]) => updateSet(...args),
    uploadSetPicture: vi.fn(),
    removeSetPicture: vi.fn(),
}}))

const kinds = [{id: 3, name: 'Bierbank'}]
const pieces = [{id: 9, name: 'Lampe'}]

function editor(set: InventorySet | null = null) {
    return mount(SetEditor, {props: {inventoryId: 1, set, kinds, pieces, position: 20}})
}

/** The set editor sends a name and what one set holds, and offers the photo once the set exists. */
describe('SetEditor', () => {
    beforeEach(() => {
        createSet.mockReset()
        updateSet.mockReset()
    })

    it('makes a new set from a number of a kind and a chosen piece', async () => {
        const saved: InventorySet = {id: 5, inventoryId: 1, name: 'Zeltpaket', description: '', pictureKey: null, position: 20, parts: []}
        createSet.mockResolvedValue(saved)
        const view = editor()

        await view.find('[data-testid="set-name"] input, input[data-testid="set-name"]').setValue('Zeltpaket')
        await view.find('[data-testid="set-kind-3"] input').setValue('4')
        await view.find('[data-testid="set-piece-9"] button').trigger('click')
        await view.find('[data-testid="set-save"]').trigger('click')
        await flushPromises()

        expect(createSet).toHaveBeenCalledWith(1, {
            name: 'Zeltpaket', description: '', position: 20,
            parts: [{artId: 3, itemId: null, quantity: 4}, {artId: null, itemId: 9, quantity: 1}],
        })
        expect(view.emitted('saved')).toEqual([[saved]])
    })

    it('holds a new set back while it holds nothing, and asks for the photo only after saving', () => {
        const view = editor()

        expect(view.find('[data-testid="set-save"]').attributes('disabled')).toBeDefined()
        expect(view.findComponent({name: 'InventoryPictureField'}).exists()).toBe(false)
    })

    it('changes an existing set in place, keeping its position', async () => {
        const set: InventorySet = {id: 5, inventoryId: 1, name: 'Zeltpaket', description: 'Für Feste', pictureKey: null, position: 10,
            parts: [{artId: 3, itemId: null, quantity: 2}]}
        updateSet.mockResolvedValue(set)
        const view = editor(set)

        await view.find('[data-testid="set-save"]').trigger('click')
        await flushPromises()

        expect(updateSet).toHaveBeenCalledWith(1, 5, {name: 'Zeltpaket', description: 'Für Feste', position: 10,
            parts: [{artId: 3, itemId: null, quantity: 2}]})
        expect(view.findComponent({name: 'InventoryPictureField'}).exists()).toBe(true)
    })
})
