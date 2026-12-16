/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {InventoryFieldDefinition} from '@/api/generated/schema'
import InventoryFieldsPanel from './InventoryFieldsPanel.vue'
import FieldDraftMetaForm from './fields/FieldDraftMetaForm.vue'
import type {DraftField} from './fields/types'

const calls = vi.hoisted(() => ({
    listFields: vi.fn(),
    createField: vi.fn(),
    updateField: vi.fn(),
    deleteField: vi.fn(),
}))

vi.mock('@/api', () => ({inventoryFields: calls}))

const LENGTH = {
    id: 11,
    inventoryId: 1,
    artId: 3,
    itemId: null,
    key: 'length',
    label: 'Länge',
    fieldType: 'TEXT',
    required: false,
    sortOrder: 0,
    config: {kind: 'TEXT', multiline: false, maxLength: 200},
    sharedInLending: true,
} as InventoryFieldDefinition

function draft(fieldType: DraftField['fieldType']): DraftField {
    return {
        artId: null,
        itemId: null,
        key: 'holder',
        label: 'Halter',
        fieldType,
        required: false,
        sortOrder: 0,
        config: {kind: 'TEXT', multiline: false, maxLength: 200},
        sharedInLending: false,
    }
}

/** The switch that shows a field's values to partner stations in lending. */
describe('field editor lending switch', () => {
    beforeEach(() => {
        calls.listFields.mockReset().mockResolvedValue([LENGTH])
        calls.createField.mockReset().mockResolvedValue(LENGTH)
        calls.updateField.mockReset().mockResolvedValue(LENGTH)
    })

    it('offers the switch with its hint for a field of a value', () => {
        const wrapper = mount(FieldDraftMetaForm, {props: {draft: draft('TEXT')}})

        expect(wrapper.find('[data-testid="field-shared-in-lending"]').exists()).toBe(true)
        expect(wrapper.text()).toContain('Partnerorganisationen')
    })

    it('offers no switch for a field naming members', () => {
        const wrapper = mount(FieldDraftMetaForm, {props: {draft: draft('MEMBER')}})

        expect(wrapper.find('[data-testid="field-shared-in-lending"]').exists()).toBe(false)
    })

    it('writes a new field with the switch turned on', async () => {
        const wrapper = mount(InventoryFieldsPanel, {props: {inventoryId: 1, artId: 3}})
        await flushPromises()
        await wrapper.find('[data-testid="add-field"]').trigger('click')
        await wrapper.find('[data-testid="field-label"]').setValue('Band')

        await wrapper.find('[data-testid="field-shared-in-lending"] button').trigger('click')
        await wrapper.find('[data-testid="field-save"]').trigger('click')
        await flushPromises()

        expect(calls.createField).toHaveBeenCalledWith(1, expect.objectContaining({artId: 3, key: 'band', sharedInLending: true}))
    })

    it('keeps a shared field shared when it is edited', async () => {
        const wrapper = mount(InventoryFieldsPanel, {props: {inventoryId: 1, artId: 3}})
        await flushPromises()
        wrapper.findComponent({name: 'FieldRow'}).vm.$emit('edit')
        await flushPromises()

        await wrapper.find('[data-testid="field-save"]').trigger('click')
        await flushPromises()

        expect(calls.updateField).toHaveBeenCalledWith(1, 11, expect.objectContaining({sharedInLending: true}))
    })
})
