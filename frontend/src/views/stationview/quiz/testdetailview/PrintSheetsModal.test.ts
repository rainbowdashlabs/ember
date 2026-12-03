/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import PrintSheetsModal from './PrintSheetsModal.vue'

const api = vi.hoisted(() => ({printPaperSheets: vi.fn()}))
const present = vi.hoisted(() => vi.fn())
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/util/documentFile', () => ({presentFile: present}))

function opened() {
    return shallowMount(PrintSheetsModal, {
        props: {testId: 7, members: [], modelValue: true},
        global: {renderStubDefaultSlot: true},
    })
}

/** Printing asks for blank sheets by number or for one sheet per person chosen, and shows the PDF. */
describe('PrintSheetsModal', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        api.printPaperSheets.mockResolvedValue({blob: new Blob(), filename: 'sheets.pdf'})
    })

    it('prints the chosen number of blank sheets', async () => {
        const wrapper = opened()
        wrapper.findComponent(QuantityStepper).vm.$emit('update:modelValue', 4)
        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(api.printPaperSheets).toHaveBeenCalledWith(7, {count: 4})
        expect(present).toHaveBeenCalledOnce()
        expect(wrapper.emitted('printed')).toHaveLength(1)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([false])
    })

    it('prints one sheet for each person chosen', async () => {
        const wrapper = opened()
        wrapper.findComponent(ToggleSwitch).vm.$emit('update:modelValue', 'people')
        await wrapper.vm.$nextTick()
        wrapper.findComponent(MemberSelectInput).vm.$emit('update:selected', ['3', '5'])
        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(api.printPaperSheets).toHaveBeenCalledWith(7, {memberIds: [3, 5]})
    })

    it('keeps the dialog open when printing is refused', async () => {
        api.printPaperSheets.mockRejectedValue(new Error('refused'))
        const wrapper = opened()
        await wrapper.find('form').trigger('submit')
        await flushPromises()

        expect(present).not.toHaveBeenCalled()
        expect(wrapper.emitted('printed')).toBeUndefined()
        expect(wrapper.emitted('update:modelValue')).toBeUndefined()
        expect(wrapper.findComponent({name: 'FailureAlert'}).exists()).toBe(true)
    })
})
