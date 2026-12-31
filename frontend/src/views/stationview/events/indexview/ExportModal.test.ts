/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {events} from '@/api'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import ExportModal from './ExportModal.vue'

vi.mock('@/api', () => ({
    events: {listFieldNames: vi.fn(async () => []), exportEventList: vi.fn(async () => ({}))},
    memberGroups: {listGroups: vi.fn(async () => [{id: 2, name: 'Anfänger'}, {id: 3, name: 'Fortgeschritten'}])},
    userTags: {listChoosableTags: vi.fn(async () => [])},
}))
vi.mock('@/util/documentFile', () => ({presentFile: vi.fn(async () => undefined)}))

async function openModal() {
    const wrapper = await mountSuspended(ExportModal, {
        props: {modelValue: false, categories: []},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await wrapper.setProps({modelValue: true})
    await flushPromises()
    return wrapper
}

type Opened = Awaited<ReturnType<typeof openModal>>

async function chooseBeginners(wrapper: Opened) {
    const picker = wrapper.findComponent(RestrictionPicker)
    picker.vm.$emit('update:modelValue', {...picker.props('modelValue'), groupIds: [2]})
    await flushPromises()
}

async function exported(wrapper: Opened) {
    await wrapper.findAllComponents(PrimaryButton).at(-1)!.trigger('click')
    await flushPromises()
    return vi.mocked(events.exportEventList).mock.calls.at(-1)![0]
}

/** The appointment list as a file, for everybody or for the groups it is drawn for. */
describe('ExportModal', () => {
    beforeEach(() => vi.clearAllMocks())

    it('exports every appointment while nobody is chosen', async () => {
        const wrapper = await openModal()

        expect(wrapper.findComponent(ToggleInput).exists()).toBe(false)
        const sent = await exported(wrapper)
        expect(sent).not.toHaveProperty('audience')
        expect(sent).not.toHaveProperty('openToAll')
    })

    it('exports what is meant for the chosen group and for everybody', async () => {
        const wrapper = await openModal()
        expect(wrapper.findComponent(RestrictionPicker).props('groups')).toHaveLength(2)
        await chooseBeginners(wrapper)

        expect(await exported(wrapper)).toMatchObject({audience: {groupIds: [2]}, openToAll: true})
    })

    it('leaves out the appointments for everybody once that is switched off', async () => {
        const wrapper = await openModal()
        await chooseBeginners(wrapper)
        wrapper.findComponent(ToggleInput).vm.$emit('update:modelValue', false)
        await flushPromises()

        expect(await exported(wrapper)).toMatchObject({openToAll: false})
    })
})
