/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import type {InventoryFieldDefinition, InventoryItem} from '@/api/generated/schema'
import ItemFieldValues from './ItemFieldValues.vue'

const listItemFields = vi.hoisted(() => vi.fn())

vi.mock('@/api', () => ({inventoryFields: {listItemFields}}))

function field(key: string, label: string, config: InventoryFieldDefinition['config']): InventoryFieldDefinition {
    return {id: key.length, inventoryId: 1, key, label, fieldType: config.kind, required: false, sortOrder: 0, config,
        sharedInLending: false} as InventoryFieldDefinition
}

const RADIO = {
    id: 5,
    inventoryId: 1,
    name: 'Funkgerät',
    metadata: {fields: {
        band: {kind: 'CHOICE', value: 'two'},
        length: {kind: 'NUMBER', value: 2.2},
        gone: {kind: 'TEXT', value: 'von einer alten Art'},
    }},
} as unknown as InventoryItem

/** The custom field values on a piece's own page. */
describe('ItemFieldValues', () => {
    it('shows label and value per field, a choice by its label and a number with its unit', async () => {
        listItemFields.mockResolvedValue([
            field('band', 'Band', {kind: 'CHOICE', options: [{value: 'two', label: '2-m-Band'}]}),
            field('length', 'Länge', {kind: 'NUMBER', min: null, max: null, step: null, unit: 'm'}),
            field('note', 'Notiz', {kind: 'TEXT', multiline: false, maxLength: 200}),
        ])
        const wrapper = mount(ItemFieldValues, {props: {item: RADIO}})
        await flushPromises()

        expect(listItemFields).toHaveBeenCalledWith(5)
        expect(wrapper.text()).toContain('Band')
        expect(wrapper.text()).toContain('2-m-Band')
        expect(wrapper.text()).toContain('2.2 m')
        expect(wrapper.text()).not.toContain('Notiz')
        expect(wrapper.text()).not.toContain('alten Art')
    })

    it('shows nothing where no field holds a value', async () => {
        listItemFields.mockResolvedValue([field('note', 'Notiz', {kind: 'TEXT', multiline: false, maxLength: 200})])
        const wrapper = mount(ItemFieldValues, {props: {item: {...RADIO, metadata: {fields: {}}}}})
        await flushPromises()

        expect(wrapper.find('[data-testid="item-field-values"]').exists()).toBe(false)
    })
})
