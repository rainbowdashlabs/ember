/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it, vi} from 'vitest'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import BlockCoverPicker from '@/components/inventory/BlockCoverPicker.vue'
import CreateBlockModal from './CreateBlockModal.vue'

const createBlock = vi.fn()
vi.mock('@/api/lending', () => ({createBlock: (request: unknown) => createBlock(request)}))
const listItems = vi.fn()
vi.mock('@/api', () => ({inventory: {listItems: (id: number) => listItems(id)}}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

/** A drag's days are set aside with the reason given, for the whole station, a product or a kind. */
describe('CreateBlockModal', () => {
    it('sets the days aside with the reason and closes', async () => {
        createBlock.mockResolvedValue({})
        const wrapper = shallowMount(CreateBlockModal, {
            props: {modelValue: true, from: '2030-06-03', to: '2030-06-05', inventoryId: null, artId: null, kinds: [], label: 'die ganze Wache'},
            global: {plugins: [i18n], renderStubDefaultSlot: true},
        })

        await wrapper.findComponent(TextInput).vm.$emit('update:modelValue', 'Fest')
        await wrapper.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()

        expect(createBlock).toHaveBeenCalledWith({blockFrom: '2030-06-03', blockTo: '2030-06-05', reason: 'Fest'})
        expect(wrapper.emitted('created')).toHaveLength(1)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([false])
    })

    it('holds back a number of one kind from its row', async () => {
        createBlock.mockReset()
        createBlock.mockResolvedValue({})
        const wrapper = shallowMount(CreateBlockModal, {
            props: {modelValue: true, from: '2030-06-03', to: '2030-06-03', inventoryId: 4, artId: 7, kinds: [{id: 7, name: 'Motorola DP1400'}], label: 'Motorola DP1400 (Funk)'},
            global: {plugins: [i18n], renderStubDefaultSlot: true},
        })
        await flushPromises()

        const picker = wrapper.findComponent(BlockCoverPicker)
        expect(picker.props('kindFixed')).toBe(true)
        await picker.vm.$emit('update:modelValue', {mode: 'COUNT', artId: 7, quantity: 3, itemIds: []})
        await wrapper.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()

        expect(createBlock).toHaveBeenCalledWith({
            inventoryId: 4, artId: 7, itemIds: [], quantity: 3, blockFrom: '2030-06-03', blockTo: '2030-06-03', reason: '',
        })
        expect(listItems).not.toHaveBeenCalled()
    })

    it('reads the pieces of a product only once chosen pieces are picked', async () => {
        listItems.mockReset().mockResolvedValue([])
        const wrapper = shallowMount(CreateBlockModal, {
            props: {modelValue: true, from: '2030-06-03', to: '2030-06-03', inventoryId: 4, artId: null, kinds: [], label: 'Spiele'},
            global: {plugins: [i18n], renderStubDefaultSlot: true},
        })
        await flushPromises()
        expect(listItems).not.toHaveBeenCalled()

        await wrapper.findComponent(BlockCoverPicker).vm.$emit('update:modelValue', {mode: 'PIECES', artId: null, quantity: 1, itemIds: []})
        await flushPromises()
        expect(listItems).toHaveBeenCalledWith(4)
    })
})
