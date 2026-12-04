/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import BatchPlaceModal from './BatchPlaceModal.vue'
import BatchFieldModal from './BatchFieldModal.vue'
import type {InventoryFieldDefinition} from '@/api/generated/schema'

const calls = vi.hoisted(() => ({
    placeBatch: vi.fn(),
    commonFields: vi.fn(),
    setFieldBatch: vi.fn(),
    listContainers: vi.fn(),
}))

vi.mock('@/api', () => ({
    inventory: {placeBatch: calls.placeBatch, commonFields: calls.commonFields, setFieldBatch: calls.setFieldBatch},
    inventoryContainers: {listContainers: calls.listContainers},
}))

vi.mock('../edititemmodal/EditItemCustomFields.vue', () => ({
    default: {name: 'EditItemCustomFields', props: ['modelValue', 'defs'], emits: ['update:modelValue'], template: '<div/>'},
}))

const stubs = {Modal: {template: '<div><slot/></div>'}}

const LENGTH = {key: 'length', label: 'Länge', fieldType: 'TEXT', required: false} as unknown as InventoryFieldDefinition

async function openedPlace(itemIds: number[]) {
    const wrapper = mount(BatchPlaceModal, {props: {modelValue: false, inventoryId: 22, itemIds}, global: {stubs}})
    await wrapper.setProps({modelValue: true})
    await flushPromises()
    return wrapper
}

async function openedField(itemIds: number[]) {
    const wrapper = mount(BatchFieldModal, {props: {modelValue: false, inventoryId: 22, itemIds}, global: {stubs}})
    await wrapper.setProps({modelValue: true})
    await flushPromises()
    return wrapper
}

/** Putting ticked pieces into one box, and giving them one field value. */
describe('batch place and field dialogs', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        calls.listContainers.mockResolvedValue([
            {id: 7, name: 'Kiste', parentId: 3},
            {id: 3, name: 'Halle', parentId: null},
        ])
        calls.placeBatch.mockResolvedValue({set: 2, skipped: 1})
        calls.setFieldBatch.mockResolvedValue({set: 2, skipped: 0})
    })

    it('offers the boxes by their path and puts the pieces into the one picked', async () => {
        const wrapper = await openedPlace([4, 5, 6])

        const options = wrapper.findAll('[data-testid="batch-place-select"] option').map(option => option.text())
        expect(options.slice(2)).toEqual(['Halle', 'Halle / Kiste'])
        await wrapper.find('[data-testid="batch-place-select"]').setValue('7')
        await wrapper.find('[data-testid="batch-place-apply"]').trigger('click')
        await flushPromises()

        expect(calls.placeBatch).toHaveBeenCalledWith(22, [4, 5, 6], 7)
        expect(wrapper.emitted('done')).toEqual([[{set: 2, skipped: 1}]])
    })

    it('sets the value typed for the field every piece has', async () => {
        calls.commonFields.mockResolvedValue([LENGTH])
        const wrapper = await openedField([4, 5])

        expect(calls.commonFields).toHaveBeenCalledWith(22, [4, 5])
        wrapper.findComponent({name: 'EditItemCustomFields'}).vm.$emit('update:modelValue', {length: '20 m'})
        await wrapper.find('[data-testid="batch-field-apply"]').trigger('click')
        await flushPromises()

        expect(calls.setFieldBatch).toHaveBeenCalledWith(22, [4, 5], 'length', {kind: 'TEXT', value: '20 m'})
        expect(wrapper.emitted('done')).toEqual([[{set: 2, skipped: 0}]])
    })

    it('empties the field when nothing is typed', async () => {
        calls.commonFields.mockResolvedValue([LENGTH])
        const wrapper = await openedField([4])

        await wrapper.find('[data-testid="batch-field-apply"]').trigger('click')
        await flushPromises()

        expect(calls.setFieldBatch).toHaveBeenCalledWith(22, [4], 'length', null)
    })

    it('shows that the pieces share no field', async () => {
        calls.commonFields.mockResolvedValue([])
        const wrapper = await openedField([4, 9])

        expect(wrapper.find('[data-testid="batch-field-none"]').exists()).toBe(true)
    })

    it('sends nothing until a box or no place is picked', async () => {
        const wrapper = await openedPlace([4, 5])

        await wrapper.find('[data-testid="batch-place-apply"]').trigger('click')
        await flushPromises()

        expect(calls.placeBatch).not.toHaveBeenCalled()
    })

    it('shows that the boxes could not be read and offers no save', async () => {
        calls.listContainers.mockRejectedValue(new Error('offline'))
        const wrapper = await openedPlace([4])
        await wrapper.find('[data-testid="batch-place-select"]').setValue('none')

        await wrapper.find('[data-testid="batch-place-apply"]').trigger('click')
        await flushPromises()

        expect(wrapper.findComponent({name: 'FailureAlert'}).props('failure')).not.toBeNull()
        expect(calls.placeBatch).not.toHaveBeenCalled()
    })

    it('takes the pieces out of their boxes when no place is picked', async () => {
        const wrapper = await openedPlace([4])
        await wrapper.find('[data-testid="batch-place-select"]').setValue('none')

        await wrapper.find('[data-testid="batch-place-apply"]').trigger('click')
        await flushPromises()

        expect(calls.placeBatch).toHaveBeenCalledWith(22, [4], null)
    })
})
